# Unvoice Security & Privacy Architecture

## Implemented Controls
- **No Public Identity**: No phone number, email, social login, contacts, or GPS location collected.
- **Keystore Token Vault**: Both User and Admin APKs encrypt session tokens locally using Android Keystore AES-256-GCM keys.
- **Server-Side Token Hashing**: Only SHA-256 hashes of anonymous session tokens are persisted in Neon PostgreSQL (`anonymous_sessions`).
- **Privacy-First WebRTC**: DTLS-SRTP media encryption with `IceTransportsType.RELAY` enforced by default to avoid leaking peer IP addresses via direct P2P candidates.
- **No Audio Recording**: Voice audio is never recorded, buffered, or uploaded for moderation.
- **Strict Separation**: Admin app (`:admin`) is built as a completely separate APK with no hardcoded credentials and zero admin screens bundled in the User APK (`:app`).
- **All-Ages Safety Notice**: Because Unvoice is open for all ages, `child_safety` reports are flagged `urgent` and prioritized at the top of the Admin Moderation Queue. Review Google Play Families Policy & local child-safety obligations before public launch.

## Honest Limitations
- Relay-only TURN prevents direct peer IP disclosure, **not** absolute anonymity—TURN providers and hosting infrastructure can still observe connection metadata and bandwidth volume.
- Live Neon DB, Render, and TURN credentials are not pre-provisioned in this workspace; do not hardcode secrets in source code.
