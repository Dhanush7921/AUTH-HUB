package com.authhub.keycloak.emailotp;

import org.keycloak.Config;
import org.keycloak.authentication.Authenticator;
import org.keycloak.authentication.AuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel.Requirement;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.provider.ProviderConfigurationBuilder;

import java.util.List;

public class EmailOtpAuthenticatorFactory implements AuthenticatorFactory {
    public static final String ID = "authhub-email-otp";
    private static final Authenticator SINGLETON = new EmailOtpAuthenticator();

    @Override public String getId() { return ID; }
    @Override public String getDisplayType() { return "AUTH HUB Email OTP"; }
    @Override public String getReferenceCategory() { return "otp"; }
    @Override public boolean isConfigurable() { return true; }
    @Override public boolean isUserSetupAllowed() { return false; }
    @Override public String getHelpText() { return "Sends a one-time code to the user's verified email address."; }
    @Override public Requirement[] getRequirementChoices() {
        return new Requirement[]{Requirement.REQUIRED, Requirement.ALTERNATIVE, Requirement.DISABLED};
    }
    @Override public List<ProviderConfigProperty> getConfigProperties() {
        return ProviderConfigurationBuilder.create()
                .property().name("length").label("Code length").type(ProviderConfigProperty.STRING_TYPE).defaultValue("6").add()
                .property().name("ttl").label("Validity (seconds)").type(ProviderConfigProperty.STRING_TYPE).defaultValue("300").add()
                .property().name("maxAttempts").label("Max attempts").type(ProviderConfigProperty.STRING_TYPE).defaultValue("5").add()
                .property().name("resendCooldown").label("Resend cooldown (seconds)").type(ProviderConfigProperty.STRING_TYPE).defaultValue("30").add()
                .build();
    }
    @Override public Authenticator create(KeycloakSession session) { return SINGLETON; }
    @Override public void init(Config.Scope config) {}
    @Override public void postInit(KeycloakSessionFactory factory) {}
    @Override public void close() {}
}
