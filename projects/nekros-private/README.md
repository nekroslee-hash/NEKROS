# NEKROS PRIVATE

A private Android-first hybrid messenger prototype.

## Product decisions
- Android application; dark interface with neon-red accents.
- No phone number required.
- NEKROS username/password account, optional Google Sign-In via official OAuth, and guest/local mode.
- Nearby offline transport: Bluetooth and Wi-Fi-based peer connections.
- Online transport: authenticated server relay with queued delivery for temporarily offline recipients.
- Text, image, video, audio, files, voice notes, private chats and groups are planned.
- Per-chat appearance customization and optional calculator/radio-inspired entry screen are planned. This does not hide the app from Android system settings, app lists, or usage records.

## Privacy and security requirements
- Never request or store a Google account password. Use official OAuth.
- Do not invent cryptographic algorithms.
- Use a reviewed end-to-end encryption protocol/library before claiming E2EE.
- Keep credentials and server secrets out of the Android client and Git.
- Encrypt local message/media storage and protect app access with device-supported authentication where feasible.
- Minimize metadata and provide clear notification privacy controls.

## Delivery model
1. Prefer internet relay when the recipient can be reached online.
2. Use a nearby direct connection when both devices are discoverable on a supported local transport.
3. Queue outgoing messages locally when neither route is available.
4. The server may queue online messages for an offline recipient; delivery requires the recipient to reconnect.
5. Local-only guest chats do not magically synchronize to another device without a transfer or account-backed sync.

## Current milestone
This repository contains the Android application shell and architecture plan only. Messaging, account registration, peer discovery, media transfer, and end-to-end encryption are not yet implemented.

## Planned milestones
- M1: Android shell, navigation, local data model and build verification.
- M2: Local chat persistence, drafts, outbox and attachment metadata.
- M3: Nearby device discovery and direct text transfer.
- M4: Backend identity, online delivery and server-side queue.
- M5: Reviewed end-to-end encryption and key verification.
- M6: Encrypted media transfer, groups, notifications and customization.
- M7: security review, Android-version testing and release signing.

## Build
Open this directory as an Android Gradle project in Android Studio, or build with a compatible Gradle installation and Android SDK:
```bash
gradle assembleDebug
```
