# Recovery

## Lost or new phone (authenticator vault)
OTP seeds are encrypted with a hardware key that **cannot leave the phone**, and Android backup is disabled on purpose. The only ways to move codes:
1. **Encrypted backup (recommended).** Settings → Backup & restore → *Export encrypted backup*. Choose a strong password (12+ characters) and store the `.ahb` file somewhere safe (cloud drive, USB). On the new phone: install AUTH HUB → Settings → *Import backup*.
2. **Re-enrol.** On each service, turn 2-step verification off and on again, and scan the new QR code.

Without the backup password, a backup cannot be opened by anyone, including us.

## Forgotten app PIN
There is no PIN reset: a reset would let a thief bypass the lock. Clear the app's storage (Android Settings → Apps → AUTH HUB → Storage → Clear), then import your encrypted backup.

## Biometrics stopped working
Enrolling a new fingerprint or face invalidates the biometric key on purpose. Unlock with your PIN, then turn biometric unlock on again.

## Hub account (Keycloak) recovery
| Situation | Recovery |
|---|---|
| Lost second factor | Use a **recovery code** on the sign-in page ("Try another way"), then set up a new factor |
| No recovery codes left | Use **email OTP** if your email is verified, or ask an admin to remove the OTP/passkey credential (Users → Credentials) and set a required action |
| Forgot password | "Forgot password?" on the sign-in page (needs SMTP configured) |
| Account locked by brute-force protection | Wait (15 min max) or an admin clears it (Users → *Temporarily locked*) |
| Suspicious sign-in alert | Open the app → Settings → Devices & sessions → sign the session out, then change your password |

## Administrator recovery
- Keep a **break-glass** master admin with OTP and its credentials sealed offline.
- Postgres: enable daily backups and test restoring them. The realm can always be re-imported from `backend/realm/authhub-realm.json` (config only, not users).
- Android signing key: store `release.jks` and its password offline in two places. Losing it means a new package name for future releases.
