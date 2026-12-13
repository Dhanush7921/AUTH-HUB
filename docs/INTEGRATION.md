# Integrating your apps with AUTH HUB

AUTH HUB speaks standard **OpenID Connect 1.0 / OAuth 2.0**, so any certified OIDC library works. There is no proprietary SDK to lock you in; `samples/web-spa/authhub.js` is a ~70-line reference client.

## 1. Register the application (admin console → Clients → Create)
| Setting | Value |
|---|---|
| Client type | OpenID Connect |
| Client ID | `my-app` (unique per app and environment) |
| Client authentication | **Off** for SPAs and mobile apps (public); **On** for server-side apps (confidential) |
| Standard flow | On. Implicit flow: **Off**. Direct access grants: **Off** |
| PKCE method (Advanced) | **S256** |
| Valid redirect URIs | Exact URLs only, e.g. `https://app.example.com/callback`. **No wildcards.** |
| Web origins | Exact origin(s) of the SPA, e.g. `https://app.example.com` |
| Full scope allowed (Client scopes → Dedicated) | **Off**; map only the roles the app needs |

Users with the `app-manager` role can do this without full admin rights.

## 2. Endpoints
Issuer: `https://HOST/realms/authhub`. Read everything from discovery rather than hard-coding:

| Purpose | Endpoint |
|---|---|
| Discovery | `GET {issuer}/.well-known/openid-configuration` |
| Authorize | `GET {issuer}/protocol/openid-connect/auth` |
| Token | `POST {issuer}/protocol/openid-connect/token` |
| UserInfo | `GET {issuer}/protocol/openid-connect/userinfo` |
| JWKS (verify tokens) | `GET {issuer}/protocol/openid-connect/certs` |
| Revoke | `POST {issuer}/protocol/openid-connect/revoke` |
| Introspect (confidential clients) | `POST {issuer}/protocol/openid-connect/token/introspect` |
| Logout | `GET {issuer}/protocol/openid-connect/logout?client_id=…&post_logout_redirect_uri=…&id_token_hint=…` |

### Account (self-service) API, as used by the Android app
Requires an access token with audience `account` and role `account/manage-account`.
| Call | Purpose |
|---|---|
| `GET {issuer}/account/sessions/devices` | Devices and their sessions (IP, browser, OS, apps, last access, `current`) |
| `DELETE {issuer}/account/sessions/{id}` | Revoke one session and its tokens |
| `DELETE {issuer}/account/sessions?current=false` | Sign out all other sessions |
| `GET {issuer}/account/credentials` | List the user's password / OTP / passkey / recovery-code credentials |

### Triggering security set-up from your app (application-initiated actions)
Add `kc_action=<action>` to an authorization request:
`webauthn-register-passwordless` (add passkey) · `CONFIGURE_TOTP` · `CONFIGURE_RECOVERY_AUTHN_CODES` · `UPDATE_PASSWORD`.

## 3. Sign-in (Authorization Code + PKCE)
1. Generate `code_verifier` (43–128 random chars) and `code_challenge = BASE64URL(SHA256(verifier))`, plus random `state` and `nonce`.
2. Redirect to `authorize` with `response_type=code&client_id&redirect_uri&scope=openid profile email&state&nonce&code_challenge&code_challenge_method=S256`.
3. On the callback, check `state`, then `POST token` with `grant_type=authorization_code&code&redirect_uri&client_id&code_verifier` (+ client secret or `private_key_jwt` for confidential clients).
4. **Verify the ID token** (signature via JWKS, `iss`, `aud`, `exp`, `nonce`) before trusting it. APIs must verify access tokens the same way, or introspect them.

## 4. Tokens
- Access tokens last 5 min. Refresh tokens **rotate on every use**, and reusing an old one **revokes the session**. Store only the latest.
- Code replay revokes the tokens issued for that code.
- Roles appear in `realm_access.roles` and `resource_access.<client>.roles` (only those mapped to your client).

## 5. Libraries
- Android: `net.openid:appauth` (see `android/.../auth/AuthRepository.kt`)
- iOS: AppAuth-iOS · Web SPA: `oidc-client-ts` or the sample · Node: `openid-client` · Python: `Authlib` · Spring: `spring-boot-starter-oauth2-client/resource-server` · .NET: `Microsoft.AspNetCore.Authentication.OpenIdConnect`

## 6. Running the sample
```bash
cd samples/web-spa && python3 -m http.server 5173
# open http://localhost:5173 — client "authhub-sample-web" is pre-registered for this URL
```

## Admin REST API
All admin-console operations are available at `https://HOST/admin/realms/authhub/...` with a token from a user or service account that holds `realm-management` roles. Examples: `GET /users`, `POST /clients`, `GET /events`, `GET /admin-events`, `GET /attack-detection/brute-force/users/{id}`. Reference: https://www.keycloak.org/docs-api/latest/rest-api/
