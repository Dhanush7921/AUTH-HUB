# AUTH HUB

An Android authenticator plus a central identity provider for all of your projects.

| Part | What it is |
|---|---|
| `android/` | **AUTH HUB app** (Kotlin, Jetpack Compose). Offline TOTP codes, QR scan, Keystore-encrypted vault, PIN + biometric lock, encrypted backup, hub account sign-in (OIDC + PKCE), passkey/recovery-code enrolment, device & session management, new-sign-in alerts. |
| `backend/` | **Identity provider**: Keycloak 26.8.2 + PostgreSQL 17, hardened `authhub` realm, and a small email-OTP authenticator extension. Includes the admin console, OAuth 2.0 / OpenID Connect endpoints and an integration test suite. |
| `samples/web-spa/` | Dependency-free browser app showing how any project signs in with AUTH HUB. |
| `docs/` | Architecture, setup, integration/API, recovery, security and the docs website (`docs/site`). |

## Quick start (local)

```bash
cd backend
cp .env.example .env            # then replace every change-me value
docker compose --profile dev up -d --build
python3 scripts/configure_flows.py   # optional: re-applies the MFA browser flow (already in the realm import)
```

- OIDC issuer: `http://localhost:8080/realms/authhub`
- Admin console (realm-scoped): `http://localhost:8080/admin/authhub/console/` (needs a user with the `authhub-admin` role)
- Master admin console: `http://localhost:8080/admin/` (bootstrap admin from `.env`; replace it, see `docs/SETUP.md`)
- Mail catcher for dev: `http://localhost:8025`

Android: open `android/` in Android Studio, or `./gradlew :app:assembleDebug`. The debug build talks to `http://10.0.2.2:8080` (the host machine from the emulator).

## Tests

```bash
cd android && ./gradlew :app:testDebugUnitTest :app:lintRelease           # 22 tests incl. Compose UI flow
cd backend/email-otp && mvn verify                                        # extension unit tests
cd backend && python3 tests/test_integration.py                           # 9 live end-to-end checks (env vars in the file header)
python3 samples/web-spa/tests/sample_e2e.py                               # real-browser sign-in with email OTP
```

## Documentation
- [Architecture](docs/ARCHITECTURE.md)
- [Setup & deployment](docs/SETUP.md)
- [Integrating your apps (API & SDK guide)](docs/INTEGRATION.md)
- [Recovery](docs/RECOVERY.md)
- [Security report](docs/SECURITY.md)
- [Release notes](docs/RELEASE_NOTES.md)
