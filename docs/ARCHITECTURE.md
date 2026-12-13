# Architecture

```
 ┌──────────────── Android (AUTH HUB app) ───────────────┐        ┌──────────── Identity backend ─────────────┐
 │ Compose UI ─ Lock gate (PIN / Class-3 biometric)      │        │ Keycloak 26.8.2 (realm "authhub")          │
 │   │                                                   │  HTTPS │  • OIDC / OAuth 2.0 (code + PKCE S256)     │
 │   ├─ Vault: TOTP engine (RFC 6238, offline)           │◀──────▶│  • Passkeys / WebAuthn, TOTP, recovery     │
 │   │    └ SecureFileStore ─ AES-256-GCM, Keystore key  │        │    codes, email OTP (extension)            │
 │   ├─ Backup: PBKDF2-SHA256(600k) + AES-256-GCM file   │        │  • Brute-force detection, event audit log  │
 │   └─ Hub account: AppAuth (PKCE) → tokens in vault    │        │  • Account API: sessions / devices         │
 │        ├ kc_action: passkey / TOTP / recovery codes   │        │  • Admin console (RBAC)                    │
 │        ├ Sessions screen: list / revoke               │        │            │                               │
 │        └ WorkManager: new-sign-in alerts (15 min)     │        │        PostgreSQL 17 (persistent)          │
 └───────────────────────────────────────────────────────┘        └───────────────▲────────────────────────────┘
                                                                                  │ OIDC (code + PKCE)
                                                              Your apps (web, mobile, APIs) — one client each
```

## Key decisions
- **Standards, not custom crypto.** TOTP uses HMAC from the platform JCA (RFC 4226/6238). Storage and backups use AES-GCM and PBKDF2 from the JCA. Federation uses OAuth 2.0 / OIDC via Keycloak and AppAuth. The only server-side code we wrote is an email-OTP *authenticator* that uses `SecureRandom` and SHA-256.
- **Offline first.** Codes are generated locally. The hub account is optional; the vault never leaves the device except as an encrypted backup the user exports.
- **One realm, many clients.** Every project is a separate OIDC client in the `authhub` realm, with an exact redirect-URI allowlist, `fullScopeAllowed=false` and PKCE S256 enforced. That isolates clients from each other's roles and tokens.
- **Admin dashboard = Keycloak admin console**, scoped to the realm through RBAC roles (`authhub-admin`, `app-manager`, `auditor`). It covers registered applications, users, permissions, sessions and the security event log.

## Data at rest (Android)
| Item | Where | Protection |
|---|---|---|
| OTP seeds, names | `noBackupFilesDir/secure/vault.bin` | AES-256-GCM, Keystore key (StrongBox when present, `unlockedDeviceRequired`), file name bound as AAD |
| PIN | `secure/pin.bin` | PBKDF2-HMAC-SHA256 210k iterations + 16-byte salt, then sealed as above |
| OIDC tokens | `secure/auth_state.bin` | sealed as above; refresh token rotates on every use |
| Settings (non-secret) | SharedPreferences | none needed |

Android cloud backup and device transfer are disabled. Screenshots and recents thumbnails are blocked with `FLAG_SECURE`.

## Server flows
- Browser flow `authhub browser`: cookie → username/password → *conditional 2FA* (any one configured: TOTP, passkey, recovery code, email OTP).
- Passkeys enabled (`webAuthnPolicyPasswordlessPasskeysEnabled`). Users register them from the app through the Keycloak application-initiated action `webauthn-register-passwordless`.
- Recovery codes are offered right after TOTP setup (`add-recovery-codes`).
