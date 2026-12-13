## AUTH HUB 1.0.0

First release.

### Android app
- Offline TOTP codes (RFC 6238; SHA-1/256/512, 6–8 digits, custom periods) with animated countdown rings
- Add accounts by QR scan (on-device ML Kit) or setup key; edit, reorder, search, remove
- Copy codes with one tap; the clipboard is marked sensitive and cleared after 30 s
- Vault encrypted with a hardware-backed Android Keystore key
- App lock: 6-digit PIN with brute-force back-off, plus optional Class-3 biometric unlock; auto-lock timer
- Password-encrypted backup export and import (merge)
- Sign in to AUTH HUB (OpenID Connect + PKCE): add passkeys, set up TOTP, recovery codes and password
- Devices & sessions: view and revoke sessions, or sign out everywhere else
- New-sign-in notifications
- OLED-black cybersecurity theme, onboarding, adaptive layouts, screen-reader labels

### Identity backend
- Keycloak 26.8.2 + PostgreSQL 17, hardened `authhub` realm (PKCE, exact redirect allowlists, refresh-token rotation with reuse detection, brute-force protection, audit events, RBAC admin roles)
- MFA: TOTP, passkeys/WebAuthn, recovery codes, email OTP (bundled extension)

### Server
This build signs in to `https://authhub-keycloak.onrender.com/realms/authhub` (Render free tier: the server sleeps when idle, so the first sign-in after a quiet period can take about a minute).

### Verify your download
Compare the SHA-256 of the APK with the `.sha256` file attached to this release.
Signing certificate SHA-256: `5e60d4633dbcdd0b93566f9d32e6de18bd8d49ddee9a2c7649487d9d03029182`
Requires Android 9 (API 28) or later.
