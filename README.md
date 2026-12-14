# Horizon YT Music for Android

Native Kotlin + Jetpack Compose Android companion to [Horizon YT Music](https://github.com/darkside281/HorizonYTMusic) (Linux & Windows).

## Features

1. **Fullscreen YouTube Music WebView**
   - Loads `https://music.youtube.com` with a Mobile Chrome User-Agent and persistent cookies so Google Sign-In works seamlessly.
   - No ad-blocking, DRM circumvention, or Premium bypass.
2. **Background Audio & Hardware Media Controls**
   - Runs a `mediaPlayback` Foreground Service (`HorizonPlaybackService`) with `MediaSessionCompat`.
   - Keeps audio active when the screen turns off, with lock-screen artwork, notification controls, and Bluetooth play/pause/next/previous/seek support.
   - Automatically pauses when headphones or Bluetooth audio disconnect (`ACTION_AUDIO_BECOMING_NOISY`).
3. **Horizon Aurora Theme & Presets**
   - Signature **Horizon Aurora** (`#1E1B4B → #0F172A → #042F2E` with `#2DD4BF → #38BDF8 → #A855F7` accents).
   - Switchable presets: **Horizon Aurora**, **Dynamic Album-Art**, **OLED Black**, **Catppuccin Mocha**, **Emerald Dark**, and **Default**.
   - Customizable progress bar colors (Aurora, Emerald, Violet, Rose, Amber, Theme Accent, or custom `#RRGGBB` hex).
4. **Horizon Studio Bottom Sheet**
   - **Live Synced Lyrics (LRCLIB)**: Auto-scrolling synced lyrics with tap-to-seek and `-0.5s` / `+0.5s` sync offset controls, paired with stylized **Band/Artist Logos** via TheAudioDB (free key `123`).
   - **Horizon Connect (Wi-Fi LAN)**: Zero-cloud UDP auto-discovery (`45871`) + local PIN-authenticated HTTP server (`45872`) for pairing with Horizon YT Music on Linux & Windows — includes a floating main-view remote bar with live play time, seekable slider, **⏮ ⏯ ⏭** controls, two-way **Play Here / Play on PC** handoff, and idempotent per-device **Sync Stats**.
   - **Native Android Equalizer**: 5-band system equalizer with presets matching Horizon Desktop (`Flat`, `Bass Boost`, `Vocal Clarity`, `Rock`, `Electronic`, `Acoustic`, `Custom`).
   - **Private Wrapped (100% Local)**: Tracks plays and listening time using the **exact same JSON schema** as Horizon YT Music on Linux & Windows — supports **Export (.json)**, **Merge (.json)**, **Replace (.json)**, and automatic LAN bucket sync (`local + peers[deviceId]`).
5. **Automated GitHub Releases**
   - `.github/workflows/android-release.yml` automatically builds and attaches `Horizon-YT-Music-Android.apk` on `v*` release tags.

## Building Locally

Requires **JDK 17** and **Android SDK 36** (Android Studio or Gradle 8.11+):

```bash
gradle assembleRelease
```

The APK is output to `app/build/outputs/apk/release/app-release.apk`.

### Optional Release Signing in GitHub Actions

Add these repository secrets if you want CI releases signed with your own keystore (otherwise CI signs with the debug keystore so the APK remains directly sideloadable):

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`
