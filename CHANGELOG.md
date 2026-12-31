# Changelog

All notable changes to CustomRPC for Android are documented in this file.

## [3.1.0] - 2026-12-31

### Added
- **Background & Permissions** section in Settings with live status indicators for Battery Optimization, Notifications, and one-tap OEM Autostart / Background App settings (Xiaomi/MIUI/HyperOS, Oppo/Realme, Vivo/iQOO, Huawei/Honor, OnePlus, Samsung, with App Info fallback).
- `BackgroundPermissionHelper` utility for unified background access checks and settings shortcuts.

### Changed
- Upgraded `RpcService` foreground service type to `specialUse` with `android:stopWithTask="false"` so the connection stays alive in the background when Recent Apps are cleared and avoids the Android 15 `dataSync` 6-hour limit.
- Updated `onTaskRemoved` revival safeguard to use `AlarmManager.setAndAllowWhileIdle` and added safe background-start handling in `RestartReceiver`.

### Fixed
- Fixed `RpcService.onStartCommand` not reconnecting when restarted by Android with a `null` intent (`START_STICKY`) after clearing Recent Apps.

## [3.0.0] - 2026-12-29

### Added
- Guided two-step onboarding flow: Discord login (Step 1) followed by Application ID setup (Step 2) before accessing the dashboard.
- Public Discord Application ID verifier (`Verify` / `Cek ID`) using Discord's public RPC endpoint with read-only lock and Reset guard while connected.
- Live ping (`ms`) badge and heartbeat activity indicator inside the dashboard status orb, plus continuous connected pulse animation.
- In-app language switcher (Follow system, English, Bahasa Indonesia) with full bilingual localization across all screens, dialogs, notifications, and the Quick Settings tile.
- Named recent Application ID chips for easier switching between saved apps.
- Discord asset browser with thumbnail previews inside the App Overrides editor, plus Activity Type and optional Application ID fields.
- Auto-start on boot toggle in Settings and enabled Appearance Status selector (Online, Idle, Do Not Disturb, Invisible).
- Safe Sign Out flow moved to the Account section in Settings, disabled while connected, with a confirmation dialog and WebView session cleanup.
- GitHub Actions CI/CD workflow for automated unit testing, Debug APK builds, and GitHub Releases, plus a bilingual project page in `docs/`.
- Release build hardening: `allowBackup="false"`, R8 minification, resource shrinking, and ProGuard rules.

### Changed
- Redesigned UI with a Midnight Obsidian dark theme, ambient status glow, gradient action buttons, sectioned Settings cards, and scrollable layouts.
- Updated Login flow so WebView login fills the token field first and requires explicit confirmation via Sign in.
- Replaced hardcoded version text in the About screen with dynamic `PackageManager` version lookup.
- Added in-memory `LruCache` for Discord image previews and shared `OkHttpClient` pooling.

### Fixed
- Fixed Discord Gateway close code `4003` and false `4004` session errors by enforcing `isReady` before sending `OP 3`, resetting `sequence` on reconnect, handling Opcode 9 cleanly, and matching browser `User-Agent` headers.
- Fixed `"Socket is closed"` false error flashes caused by cancelled WebSocket callbacks.
- Fixed notification bar showing active presence before connecting or when offline.
- Fixed App Overrides getting stuck on overridden apps by tracking `ACTIVITY_PAUSED`/`ACTIVITY_STOPPED`, not ignoring CustomRPC itself, filtering transient system overlays, and restoring default presence and notification text.
- Fixed custom RPC buttons payload format (`buttons` + `metadata.button_urls`) and external image URL resolution (`mp:`).
- Stopped idle background animations when offline and properly destroyed WebView instances on dialog dismiss.

## [2.0.0] - 2026-05-12

### Added
- Rebuilt UI with Jetpack Compose and Material 3 (Dashboard, Settings, Login, About, and live Presence Preview).
- Implemented persistent Discord Gateway v10 WebSocket client (`DiscordGateway`) and foreground `RpcService` with WakeLock, WifiLock, and exponential backoff reconnect.
- Added Quick Settings tile (`RpcTileService`), boot auto-restart (`BootReceiver`), and task-removed revival (`RestartReceiver`).
- Added initial App Overrides screen with Usage Access permission check and dynamic variable templates.
- Added deep link token handling (`customrpc://token?value=...`) and WebView Discord login helper.
- Added initial English and Indonesian string resources.

## [1.0.0] - 2025-12-18

### Added
- Initial Android release of CustomRPC for sending custom Discord Rich Presence updates from mobile devices.
- Basic Discord token authentication, custom activity configuration (details, state, images, timestamps, buttons), and MIT License.
