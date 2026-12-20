# Unvoice

**Your Voice. A New Connection.**

Worldwide anonymous 1:1 voice chat platform built for **all ages** with a premium **Glassmorphism** UI/UX:

- **User Android App (`:app`)** — Jetpack Compose, Material 3 Glassmorphism, custom branding & adaptive logo, bundled local fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`), Android Keystore AES-256-GCM session vault, real WebRTC DTLS-SRTP audio engine with relay-only TURN mode, Android 14+ microphone foreground service, all-ages safety onboarding, report/block flows.
- **Admin Android App (`:admin`)** — Independent standalone Android APK (`com.aistudio.unvoiceadmin.x9r4vt`) with its own glass shield-wave logo, server-side admin login, live Neon DB metrics dashboard, report moderation queue, session suspension/unban, emergency shutdown, and audit log viewer.
- **Backend (`unvoice-backend/`)** — Node.js + Express + TypeScript + Socket.IO configured for **Render** deployment (`render.yaml`).
- **Database (`database/neon/`)** — Complete **Neon PostgreSQL** schema migration (10 tables) and retention cleanup script.

See `SETUP_GUIDE.md`, `SECURITY.md`, and `PROJECT_STATUS.md` for deployment and verification steps.
