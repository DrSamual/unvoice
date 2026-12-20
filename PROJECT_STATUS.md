# Unvoice Project Status

- **Branding & Assets**: Custom User logo, custom Admin shield-wave logo, welcome hero artwork, anonymous partner orb, and locally bundled Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`).
- **User Android App (`:app`)**: Complete glassmorphism UI (Dark Aurora + Frosted Light), Splash, Welcome, All-Ages Safety Onboarding, Home, Preferences, Searching, Voice Call (real `stream-webrtc-android` DTLS-SRTP engine, relay-only ICE default, RTP audio-level reactive waveform, mute/speaker/Bluetooth, Android 14+ microphone foreground service), Safety Center, Settings.
- **Admin Android App (`:admin`)**: Independent Gradle APK module with secure sign-in, live metrics dashboard, filterable reports queue, session moderation, system controls, emergency shutdown, and audit log viewer.
- **Backend (`unvoice-backend/`)**: Node.js + Express + TypeScript + Socket.IO + Zod + Helmet + Rate Limiting + provider-independent TURN service + atomic single-instance matching queue (`render.yaml` & `.env.example` included).
- **Database (`database/neon/`)**: Complete Neon PostgreSQL schema migration (10 tables) and retention cleanup SQL.

## Required Credentials Before Live Voice Calls
- `DATABASE_URL` & `DIRECT_URL` from Neon PostgreSQL
- `TURN_PROVIDER`, `TURN_API_KEY`, `TURN_API_SECRET` (Cloudflare Calls TURN or coturn HMAC)
- `ADMIN_AUTH_SECRET` on Render
- Deployed Render HTTPS URL entered in User & Admin APKs

## Next Steps
1. Provision Neon DB and run `001_initial_schema.sql`.
2. Deploy `unvoice-backend/` to Render and configure env vars.
3. Test WebRTC relay-only voice calls on two physical Android devices across Wi-Fi and mobile data.
