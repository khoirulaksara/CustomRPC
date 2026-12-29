# CustomRPC for Android

[![Latest Release](https://img.shields.io/github/v/release/khoirulaksara/CustomRPC?style=flat-square&color=5865F2)](https://github.com/khoirulaksara/CustomRPC/releases/latest)
[![Android CI](https://img.shields.io/github/actions/workflow/status/khoirulaksara/CustomRPC/android-ci.yml?branch=main&style=flat-square&label=build)](https://github.com/khoirulaksara/CustomRPC/actions/workflows/android-ci.yml)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-10B981?style=flat-square)](https://github.com/khoirulaksara/CustomRPC/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=flat-square)](https://kotlinlang.org/)
[![License: MIT](https://img.shields.io/github/license/khoirulaksara/CustomRPC?style=flat-square)](LICENSE)

CustomRPC is a lightweight Android client for setting and maintaining a custom Discord Rich Presence directly from your phone.

[Download Latest APK](https://github.com/khoirulaksara/CustomRPC/releases/latest) | [Project Page](https://khoirulaksara.github.io/CustomRPC/)

![App Icon](icon.png)

## Features

- **Background Service & Auto-Reconnect**: Runs as a foreground service with automatic reconnection when the network drops, plus optional auto-start on device boot and a Quick Settings tile.
- **Live Ping & Heartbeat**: Displays real-time Discord gateway latency (`ms`) and heartbeat activity so you can tell the connection is still alive.
- **Full Presence Customization**:
  - Activity types: Playing, Streaming, Listening, Watching, Custom, and Competing
  - Details, state, party size/max, and streaming URL
  - Timestamps: Elapsed, Local time, or Custom range
  - Large and small images with tooltips and a built-in Discord asset browser
  - Up to two custom buttons (label and URL)
  - Appearance status: Online, Idle, Do Not Disturb, or Invisible
- **App Overrides**: Automatically switches your Discord status when you open specific Android apps (requires Usage Access permission) and reverts to your default presence once you leave them.
- **Guided Setup & App ID Checker**: Two-step onboarding with an Application ID verifier using Discord's public RPC endpoint and saved recent app labels for quick switching.
- **Bilingual Support**: Available in English and Bahasa Indonesia. Follows the system language by default and can be switched inside Settings at any time.

## Screenshots

<p align="center">
  <img src="image/login.jpeg" width="200" alt="Login step screenshot" />
  <img src="image/dashboard-offline.jpeg" width="200" alt="Dashboard offline screenshot" />
  <img src="image/dashboard-connected.jpeg" width="200" alt="Dashboard connected screenshot" />
  <img src="image/settings.jpeg" width="200" alt="Presence settings screenshot" />
</p>

## Installation

### Download APK
Grab the latest APK from the [Releases](https://github.com/khoirulaksara/CustomRPC/releases) page and install it on your Android device (Android 7.0 Nougat / API 24 or newer).

### Build from Source
1. Clone the repository:
   ```bash
   git clone https://github.com/khoirulaksara/CustomRPC.git
   ```
2. Open the project in Android Studio.
3. Let Gradle sync, then run or build the `app` module.

## Quick Start

1. **Sign in**: Open the app and either tap **Get token from Discord** to sign in via the built-in browser and auto-fill the token field, or paste your Discord token manually, then tap **Sign in**.
2. **Set up your Application ID**: Create an application in the [Discord Developer Portal](https://discord.com/developers/applications), copy its Application ID, paste it into the setup screen, optionally verify it with **Verify**, and continue to the dashboard.
3. **Customize & Connect**: Open **Settings** to configure your activity details, images (tap the search icon to browse uploaded app assets), timestamps, or buttons. Return to the dashboard and tap **Connect**.

## Tech Stack

- Kotlin
- Jetpack Compose & Material 3
- OkHttp (Discord Gateway WebSocket & HTTP)
- Gson

## Disclaimer

CustomRPC has been tested running continuously for nearly 24 hours without disconnecting, though actual background uptime depends on your Android version, phone manufacturer, and battery optimization settings.

Use at your own risk. Because Discord does not provide an official OAuth2 scope for mobile Rich Presence, CustomRPC connects to the Discord Gateway using your Discord user token. Automated use of user tokens is against Discord's Terms of Service. Your token is stored locally with cloud backup disabled and is never sent to third-party servers. Never share your token with anyone; the developer is not responsible for any account restrictions.

## License

Licensed under the [MIT License](LICENSE).

Built by [Khoirul Aksara](https://github.com/khoirulaksara).
