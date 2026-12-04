# Zepp OS Mini YouTube Music Controller (Community Edition)

A lightweight, **zero-API-key, zero-quota** YouTube Music controller for **Amazfit Bip 5** (Zepp OS 2.1 / API 201) + Android companion bridge (`Zepp YT Bridge`).

- **No Google Cloud setup required** — each user signs into their own YouTube Music account directly inside the Android companion app (cookie stored locally on your phone only).
- **No Termux / no root / no Shizuku required.**
- **Watch features:** Expandable native-style Music Player (title, artist, live progress bar, Play/Pause, Next/Prev, Volume -/+), Playlists & Liked Music, Personalized Home Mix, On-Screen A–Z Search, and Voice Search.

## Setup (2 minutes)

### 1. Install the Android Companion (`Zepp-YT-Bridge-Community.apk`)
1. Download the APK from Releases / Actions Artifacts and install it on your Android phone.
2. Open **Zepp YT Bridge** and follow the checklist buttons:
   - **1. Sign in to YouTube Music** (your own account, local only)
   - **2. Allow Microphone & Notifications**
   - **3a / 3b. Enable Notification Access** (for background Play/Pause/Next/Prev & Now Playing info)
   - **4. Allow Display Over Other Apps** (allows opening selected tracks while in background on Android 14/15)
   - **5. Disable Battery Optimization** (keeps the local `127.0.0.1:8080` bridge alive)

### 2. Install the Watch Mini-App (`watch-app/`)
```bash
cd watch-app
npm install
zeus preview
```
Scan the QR code in the **Zepp App → Developer Mode → Scan**.
