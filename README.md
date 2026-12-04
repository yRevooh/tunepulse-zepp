# TunePulse — Smartwatch Music Controller (Zepp OS + Android Bridge)

**TunePulse** is an independent, open-source remote music controller built and tested for the **Amazfit Bip 5** (Zepp OS 2.1 / API 201), paired with a lightweight, zero-API-key Android companion bridge (**TunePulse Bridge**).

> **Disclaimer:** TunePulse is an independent community project and is **not** affiliated with, endorsed by, or sponsored by Google LLC, YouTube, or Zepp Health.

---

## Features

- **Full Player UI on Your Wrist:** Dynamic accent colors extracted from album artwork, Play/Pause, Next/Previous, `-15s` / `+15s` seek, Volume `-` / `+`, Like, Dislike (`Skip-`), Shuffle, and Repeat.
- **Playback Queue:** View and jump directly to upcoming tracks in your active queue.
- **Library & Search:** Browse your **Playlists** (including Liked Music), personalized **Mix**, and **Search** via **Voice** or on-watch **A–Z keyboard**.
- **Playlist Queue Preservation:** Selecting a song inside a playlist keeps you inside that playlist when pressing Next (`>|`).
- **Auto-Language Support:** Automatically adapts to your watch & phone language (**English**, **Portuguese**, **Spanish**).
- **100% Local & Credential-Free:** No shared developer API keys, no external servers, no telemetry. You sign in with your own account directly on your phone.

---

## Tested Hardware

- **Watch:** Amazfit Bip 5 (`320x380`, Zepp OS 2.1 / API 201)
- **Phone:** Android 10–15 (tested on Xiaomi HyperOS / Android 15)

*(Contributions and PRs for additional Zepp OS models are welcome!)*

---

## Quick Setup

### 1. Install TunePulse Bridge on Android
1. Download the latest signed `TunePulse-Bridge-v*.apk` from **Releases** (or build from `android-bridge/`).
2. Open **TunePulse Bridge** and follow the numbered buttons:
   - **1.** Sign in to your music account (stays 100% local on your phone).
   - **2.** Allow Microphone & Notifications.
   - **3a / 3b.** Enable Media Control (on Android 14+, tap **3a** → three dots `⋮` → *Allow restricted settings*, then tap **3b**).
   - **4.** Allow Display Over Other Apps (so selecting a track on your watch starts playback even in the background).
   - **5.** *(Optional)* Disable battery optimization so the bridge stays alive.

> **⚠️ Google Play Protect Notice (Important):**
> Because **TunePulse Bridge** is currently distributed outside the Google Play Store and requests **Notification Access** (`BIND_NOTIFICATION_LISTENER_SERVICE`, required by Android to read the current song/queue and send Play/Pause/Next/Like commands), Google Play Protect's *Enhanced Fraud Protection* (active in countries such as Brazil, India, Singapore, etc.) may automatically block the APK installation.
>
> **Why it is safe:** The entire source code is 100% open-source right here in `android-bridge/`, contains zero trackers/servers, and can be audited or built from source yourself.
>
> **How to install if Play Protect blocks it:**
> 1. Open the **Google Play Store** app → tap your **profile icon** (top right) → **Play Protect** → gear icon **⚙️** (top right).
> 2. Temporarily turn off **Scan apps with Play Protect**.
> 3. Install `TunePulse-Bridge-v*.apk`.
> 4. Go back to **Play Protect → ⚙️** and turn **Scan apps with Play Protect** back **ON**.
>
> *(Publishing TunePulse Bridge directly on the Google Play Store to eliminate this warning is our #1 Ko-fi goal!)*

### 2. Install TunePulse on Your Watch
- Install via the **Zepp App Store** *(coming soon)*, or install locally using Zepp Zeus CLI:
  ```bash
  cd watch-app
  zeus preview
  ```
  Scan the QR code in the **Zepp App** (Developer Mode).

---

## Privacy & Security

Read our full [Privacy Policy](PRIVACY.md). Everything runs locally on your own devices with zero cloud servers or tracking.

---

## Support the Project

If **TunePulse** makes your workouts or daily commute better, consider supporting future development (including Google Play Store publishing and support for more Amazfit watch models):

[![Support on Ko-fi](https://img.shields.io/badge/Support%20on-Ko--fi-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white)](https://ko-fi.com/revooh)

👉 **https://ko-fi.com/revooh**
