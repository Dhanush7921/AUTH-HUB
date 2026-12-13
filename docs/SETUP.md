# Setup & deployment

## Requirements
- Docker 24+ (Compose v2), or any container host with persistent PostgreSQL 14+
- About 1 GB RAM for Keycloak, plus about 256 MB for Postgres
- A domain or platform hostname with TLS (HTTPS is mandatory outside localhost)

## Environment variables
| Variable | Purpose |
|---|---|
| `KC_DB_URL`, `KC_DB_USERNAME`, `KC_DB_PASSWORD` | Postgres connection (JDBC URL, e.g. `jdbc:postgresql://host:5432/keycloak`) |
| `KC_HOSTNAME` | Public base URL, e.g. `https://auth.example.com` |
| `KC_HTTP_ENABLED=true` + `KC_PROXY_HEADERS=xforwarded` | TLS terminated by the platform proxy |
| `KC_BOOTSTRAP_ADMIN_USERNAME/PASSWORD` | **Temporary** master admin; delete it after creating a permanent admin |

Keep these in the platform's secret store. Never commit them. `.env` is git-ignored.

## Deploy (any Docker host / Railway / Render)
1. Create a PostgreSQL database with persistent storage and daily backups.
2. Build `backend/Dockerfile` (multi-stage: builds the email-OTP extension, runs `kc.sh build` for Postgres with health and metrics, then imports `realm/authhub-realm.json` on first start).
3. Set the variables above, expose port 8080 behind HTTPS, and use health check `/realms/authhub/.well-known/openid-configuration` (the management port 9000 serves `/health/ready`).
4. First login: open `https://HOST/admin/`, sign in with the bootstrap admin, then:
   - create a permanent master-realm admin with a strong password and OTP, and delete the bootstrap user;
   - in realm **authhub**, create your own user and give them the `authhub-admin` role. From then on, use `https://HOST/admin/authhub/console/`.
5. **Email** (needed for email OTP, verification and password reset): Realm settings → Email → configure SMTP (any provider: SES, Postmark, Brevo, Mailgun, Gmail SMTP). Send a test email.
6. Android client: no change needed. The app uses the custom-scheme redirect `com.authhub.app:/oauth2redirect`, which is already in the `authhub-android` client's allowlist. Build the APK with `-Pauthhub.issuer=https://HOST/realms/authhub`.

## Building the Android release
```bash
cd android
export AUTHHUB_KEYSTORE_PATH=/secure/path/release.jks AUTHHUB_KEY_ALIAS=authhub \
       AUTHHUB_KEYSTORE_PASSWORD=... AUTHHUB_KEY_PASSWORD=...
./gradlew :app:lintRelease :app:assembleRelease -Pauthhub.issuer=https://HOST/realms/authhub
```
CI does the same in `.github/workflows/release.yml` when a `v*` tag is pushed. Secrets: `AUTHHUB_KEYSTORE_B64`, `AUTHHUB_KEYSTORE_PASSWORD`, `AUTHHUB_KEY_ALIAS`. Variable: `AUTHHUB_ISSUER`.

**Back up the signing keystore offline.** If it is lost, existing installs cannot be updated.

## Operations
- Audit log: Admin console → Events (user events kept 90 days; admin events with full details).
- Brute-force lockouts: Users → user → "Temporarily locked" toggle, or `DELETE /admin/realms/authhub/attack-detection/brute-force/users/{id}`.
- Upgrades: bump the image tag in `backend/Dockerfile` and `email-otp/pom.xml` together, rebuild, and run `tests/test_integration.py` against staging before production.
