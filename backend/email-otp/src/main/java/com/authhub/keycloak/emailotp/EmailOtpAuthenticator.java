package com.authhub.keycloak.emailotp;

import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.AuthenticationFlowError;
import org.keycloak.authentication.Authenticator;
import org.keycloak.email.EmailException;
import org.keycloak.email.EmailSenderProvider;
import org.keycloak.theme.Theme;
import org.keycloak.events.Errors;
import org.keycloak.models.AuthenticatorConfigModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.sessions.AuthenticationSessionModel;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;
import java.util.Map;

/**
 * Second-factor authenticator that emails a one-time code.
 * Security properties: code hashed in the auth session, expiry, max attempts,
 * resend cooldown, single use (notes cleared on success), constant-time compare.
 */
public class EmailOtpAuthenticator implements Authenticator {
    private static final Logger LOG = Logger.getLogger(EmailOtpAuthenticator.class);
    static final String N_HASH = "emailotp.hash";
    static final String N_SALT = "emailotp.salt";
    static final String N_EXP = "emailotp.exp";
    static final String N_TRIES = "emailotp.tries";
    static final String N_SENT = "emailotp.sent";
    static final String TEMPLATE = "email-otp-form.ftl";

    @Override
    public void authenticate(AuthenticationFlowContext ctx) {
        if (ctx.getUser().getEmail() == null || !ctx.getUser().isEmailVerified()) {
            ctx.failure(AuthenticationFlowError.INVALID_USER,
                    ctx.form().setError("emailOtpNoEmail").createErrorPage(Response.Status.BAD_REQUEST));
            return;
        }
        sendCode(ctx);
    }

    private void sendCode(AuthenticationFlowContext ctx) {
        Cfg cfg = Cfg.of(ctx.getAuthenticatorConfig());
        AuthenticationSessionModel as = ctx.getAuthenticationSession();
        long now = System.currentTimeMillis();
        String sent = as.getAuthNote(N_SENT);
        if (sent != null && now - Long.parseLong(sent) < cfg.resendCooldownSeconds * 1000L) {
            ctx.challenge(form(ctx, "emailOtpWait"));
            return;
        }
        String code = OtpCodes.generate(cfg.length);
        String salt = OtpCodes.newSalt();
        as.setAuthNote(N_SALT, salt);
        as.setAuthNote(N_HASH, OtpCodes.hash(salt, code));
        as.setAuthNote(N_EXP, Long.toString(now + cfg.ttlSeconds * 1000L));
        as.setAuthNote(N_TRIES, "0");
        as.setAuthNote(N_SENT, Long.toString(now));
        try {
            KeycloakSession session = ctx.getSession();
            RealmModel realm = ctx.getRealm();
            UserModel user = ctx.getUser();
            Properties msgs = messages(session, user);
            String realmName = realm.getDisplayName() != null ? realm.getDisplayName() : realm.getName();
            String subject = MessageFormat.format(msgs.getProperty("emailOtpSubject", "{0} sign-in code"), realmName);
            String text = MessageFormat.format(msgs.getProperty("emailOtpBody",
                    "Your sign-in code is {0}. It expires in {1} minutes."), code, Math.max(1, cfg.ttlSeconds / 60));
            String html = "<p>" + text.replace("&", "&amp;").replace("<", "&lt;") + "</p>";
            session.getProvider(EmailSenderProvider.class).send(realm.getSmtpConfig(), user, subject, text, html);
            ctx.challenge(form(ctx, null));
        } catch (EmailException e) {
            LOG.warnf("Email OTP delivery failed for realm %s: %s", ctx.getRealm().getName(), e.getMessage());
            ctx.failureChallenge(AuthenticationFlowError.INTERNAL_ERROR,
                    ctx.form().setError("emailOtpSendFailed").createErrorPage(Response.Status.INTERNAL_SERVER_ERROR));
        }
    }

    private static Properties messages(KeycloakSession session, UserModel user) {
        try {
            Locale locale = session.getContext().resolveLocale(user);
            return session.theme().getTheme(Theme.Type.LOGIN).getMessages(locale);
        } catch (Exception e) {
            return new Properties();
        }
    }

    private Response form(AuthenticationFlowContext ctx, String error) {
        var f = ctx.form();
        if (error != null) f.setError(error);
        return f.createForm(TEMPLATE);
    }

    @Override
    public void action(AuthenticationFlowContext ctx) {
        MultivaluedMap<String, String> params = ctx.getHttpRequest().getDecodedFormParameters();
        if (params.containsKey("resend")) {
            sendCode(ctx);
            return;
        }
        Cfg cfg = Cfg.of(ctx.getAuthenticatorConfig());
        AuthenticationSessionModel as = ctx.getAuthenticationSession();
        String hash = as.getAuthNote(N_HASH);
        String salt = as.getAuthNote(N_SALT);
        String exp = as.getAuthNote(N_EXP);
        if (hash == null || exp == null) {
            sendCode(ctx);
            return;
        }
        int tries = Integer.parseInt(as.getAuthNote(N_TRIES)) + 1;
        as.setAuthNote(N_TRIES, Integer.toString(tries));
        if (System.currentTimeMillis() > Long.parseLong(exp)) {
            clear(as);
            ctx.getEvent().error(Errors.EXPIRED_CODE);
            ctx.failureChallenge(AuthenticationFlowError.EXPIRED_CODE, form(ctx, "emailOtpExpired"));
            return;
        }
        if (tries > cfg.maxAttempts) {
            clear(as);
            ctx.getEvent().user(ctx.getUser()).error(Errors.INVALID_USER_CREDENTIALS);
            ctx.failure(AuthenticationFlowError.INVALID_CREDENTIALS,
                    ctx.form().setError("emailOtpTooMany").createErrorPage(Response.Status.TOO_MANY_REQUESTS));
            return;
        }
        if (OtpCodes.matches(salt, hash, params.getFirst("code"))) {
            clear(as);
            ctx.success();
        } else {
            ctx.getEvent().user(ctx.getUser()).error(Errors.INVALID_USER_CREDENTIALS);
            ctx.failureChallenge(AuthenticationFlowError.INVALID_CREDENTIALS, form(ctx, "emailOtpInvalid"));
        }
    }

    private static void clear(AuthenticationSessionModel as) {
        for (String n : new String[]{N_HASH, N_SALT, N_EXP, N_TRIES}) as.removeAuthNote(n);
    }

    @Override public boolean requiresUser() { return true; }

    @Override
    public boolean configuredFor(KeycloakSession s, RealmModel r, UserModel u) {
        return u.getEmail() != null && u.isEmailVerified();
    }

    @Override public void setRequiredActions(KeycloakSession s, RealmModel r, UserModel u) {}
    @Override public void close() {}

    record Cfg(int length, int ttlSeconds, int maxAttempts, int resendCooldownSeconds) {
        static Cfg of(AuthenticatorConfigModel m) {
            Map<String, String> c = m == null || m.getConfig() == null ? Map.of() : m.getConfig();
            return new Cfg(
                    clamp(c.get("length"), 6, 6, 10),
                    clamp(c.get("ttl"), 300, 60, 900),
                    clamp(c.get("maxAttempts"), 5, 1, 10),
                    clamp(c.get("resendCooldown"), 30, 10, 600));
        }
        static int clamp(String v, int def, int min, int max) {
            try { return Math.max(min, Math.min(max, Integer.parseInt(v))); } catch (Exception e) { return def; }
        }
    }
}
