# Privacy Policy — TunePulse

**Last updated:** December 2026

TunePulse ("the Watch App") and TunePulse Bridge ("the Android Companion App") are open-source, independent utilities designed to let you control music playback from your smartwatch.

## 1. Data Collection & Storage
- **No external servers:** TunePulse does **not** operate any backend server and does **not** collect, transmit, sell, or share any personal data, analytics, or telemetry.
- **100% local credentials:** When you sign in to your music account inside TunePulse Bridge on your own Android phone, your session cookie is stored strictly locally on your device (`SharedPreferences` in private app storage) and is sent **only** directly from your phone to the official music service to fetch your playlists, mix, and search results.
- **Local-only communication:** Communication between your smartwatch and TunePulse Bridge occurs strictly over Bluetooth (via the official Zepp App) and localhost (`127.0.0.1:8080`) on your own phone.

## 2. Permissions Used (Android Companion App)
- **Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`):** Used solely to read the active media session (song title, artist, album art colors, playback queue) and dispatch play/pause/skip/like/shuffle/repeat commands. TunePulse does not read or store personal messages or non-media notifications.
- **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`):** Used solely to launch a selected track/playlist in your music app when triggered from your smartwatch while the phone screen is off or in the background.
- **Microphone (`RECORD_AUDIO`):** Used solely when you explicitly tap "Voice Search" on your smartwatch to transcribe a song search query via Android's built-in speech recognizer. No audio is recorded or stored.
- **Run at Startup (`RECEIVE_BOOT_COMPLETED`):** Keeps the local bridge ready after a phone reboot.

## 3. Deleting Your Data
You can clear your stored session at any time by tapping **"Account Connected (Tap to Sign Out)"** inside TunePulse Bridge, or by uninstalling the app.

## 4. Disclaimer
TunePulse is an independent open-source project and is **not** affiliated with, endorsed by, or sponsored by Google LLC, YouTube, or Zepp Health.

## 5. Contact
For questions or security reports, please open an issue in the public GitHub repository.
