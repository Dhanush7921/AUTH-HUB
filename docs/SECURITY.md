# Security report — AUTH HUB v1.0.0

Reporting a vulnerability: open a private security advisory on this repository. Do not file a public issue.

## Controls implemented and how they are verified
| Requirement | Implementation | Verified by |
|---|---|---|
| Encrypted secret storage | AES-256-GCM with a non-exportable Android Keystore key (StrongBox if present, `setUnlockedDeviceRequired`), file name bound as AAD, atomic writes | `DataLayerTest.storeIsEncryptedAndBoundToName` |
| No custom crypto | HMAC (RFC 4226/6238), PBKDF2-HMAC-SHA256, AES-GCM, SecureRandom: all JCA primitives | `TotpTest` (all RFC 6238 Appendix B and RFC 4226 vectors) |
| HTTPS only | Release `network_security_config` forbids cleartext; the app's OIDC connection builder rejects non-HTTPS issuers in release builds; realm `sslRequired=external`; HSTS header | Manifest and lint check; `test_02_security_headers` |
| PKCE | S256 required on every public client; AppAuth always sends it | `test_04_pkce_required`; wrong verifier rejected in `test_06` |
| Token rotation & replay prevention | `revokeRefreshToken=true`, `refreshTokenMaxReuse=0`; reuse revokes the session; code replay revokes issued tokens; 5-min access tokens; TOTP `codeReusable=false` | `test_06`, `test_08` (reused TOTP rejected) |
| OTP rate limiting / brute force | Keycloak brute-force detection (5 failures → temporary lockout, up to 15 min, quick-login detection); email OTP: max 5 tries, 5-min expiry, 30-s resend cooldown, hashed code; app PIN: 5 tries then 30 s doubling to 1 h, persisted | `test_07`, `OtpCodesTest`, `DataLayerTest.appLockBackoffAndAutoLock` |
| RBAC | Realm roles `authhub-admin`, `app-manager`, `auditor`, `user` composed from `realm-management` roles; clients use `fullScopeAllowed=false` | Realm import review |
| Client isolation & redirect allowlists | One client per app, exact redirect URIs, no wildcards, implicit and password grants disabled | `test_03`, `test_05` |
| Input validation | OTP URIs and manual input validated (scheme, type, Base32, key length 80–1024 bits, digits, period, control chars, length caps); backup parameters range-checked; imported entries re-validated | `OtpAccountTest`, UI test (invalid secret shows an error) |
| Audit logs | User events (90 days) and admin events with representation details | Realm config; viewable in admin console → Events |
| App lock | PIN (PBKDF2 210k) + Class-3 biometric bound to a Keystore key that requires auth per use and is invalidated on new enrolment; auto-lock timeout | `UiFlowTest`, `DataLayerTest` |
| Screen & clipboard | `FLAG_SECURE`, recents screenshots disabled, clipboard marked sensitive and cleared after 30 s | Code review |
| Backup safety | `allowBackup=false`, data-extraction rules exclude everything; exports are password-encrypted (PBKDF2 600k + AES-GCM, authenticated header) | `PasswordCryptoTest` (wrong password, tampering, out-of-range parameters) |
| Release hardening | R8 minify + resource shrink, not debuggable, v3 signing, debug/verbose logs stripped, signing key only from env/secret store | `apksigner verify`, lint `abortOnError` |
| Secrets never committed | `.gitignore` for `.env`, keystores and signing properties; CI secrets only | Local scan before the first commit (no secret values or key material found); Gitleaks in CI |
| Dependency scanning | Dependabot (Gradle, Maven, Docker, Actions); Trivy filesystem + image scan (HIGH/CRITICAL fail the build) | `.github/workflows/ci.yml` (see CI results) |

## Known limitations and residual risks
- **Login approval** is implemented as **new-sign-in alerts with one-tap remote revocation**, not as approve-before-login push. True push approval needs Firebase Cloud Messaging credentials and a CIBA backchannel provider; neither is configured.
- **SMS OTP is not implemented.** It needs a paid SMS provider account (e.g. Twilio). Email OTP is implemented.
- **Passkeys** are created and used through Keycloak's WebAuthn pages in the system browser (Custom Tabs), which use the platform passkey provider. A native in-app Credential Manager flow would need Digital Asset Links served from the identity domain.
- Sign-in alerts poll every 15 minutes (WorkManager minimum), so alerts can be up to about 15 minutes late.
- The vault is protected by the app lock and Keystore, but on a **rooted or compromised device** an attacker with code execution in the app's process can read codes while it is unlocked.
- Email OTP is only as strong as the user's mailbox. Prefer passkeys or TOTP for administrators.
- The Keycloak SPI is an *internal* SPI (warning `KC-SERVICES0047`); re-run the integration tests on every Keycloak upgrade.
