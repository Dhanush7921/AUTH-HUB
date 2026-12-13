## AUTH HUB V1.0.0

Official initial release of our centralized authentication platform for existing and future applications.

### Key features
- Automatic 30-second offline TOTP generation.
- QR scanning and manual secret entry.
- Passkey and biometric authentication.
- Encrypted credential storage.
- PIN protection and automatic app lock.
- Encrypted backup and recovery.
- Device and session management.
- Centralized OAuth 2.0 and OpenID Connect authentication.
- Premium OLED dark interface.

### Technical details
- Android 9 and above.
- Kotlin and Jetpack Compose.
- Keycloak and PostgreSQL backend.
- Signed Android release package.
- SHA-256 checksum included.

### Release status
Initial testing release. Production authentication validation and real-device testing are pending.

### Server
This build signs in to `https://authhub-keycloak.onrender.com/realms/authhub` (Render free tier: the server sleeps when idle, so the first sign-in after a quiet period can take about a minute).

### Verify your download
- APK SHA-256: `21735f844f504f69d087a61acac158a6ab9061c70e484c5c1604407bb47533c6`
- Signing certificate SHA-256: `5e60d4633dbcdd0b93566f9d32e6de18bd8d49ddee9a2c7649487d9d03029182`
