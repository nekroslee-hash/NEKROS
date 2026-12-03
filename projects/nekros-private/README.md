# NEKROS PRIVATE — Offline Edition

A standalone Android-first, offline-only messenger prototype. This app does not connect to an internet server and does not require a phone number, email, or Google account.

## Offline edition scope
- Local profile stored on this device.
- Local private and group conversation records.
- Text message history stored in a local SQLite database.
- Search conversations.
- Dark/black and neon-red interface.
- Planned in this same APK: photo/video/audio/file attachments, voice notes, per-chat themes and backgrounds, PIN/biometric lock, calculator/radio-inspired optional entry screen, nearby device discovery and direct transfers.

## Important distinction
The current code provides local conversation creation and on-device text history. It does **not** yet send messages to another phone. Nearby Wi-Fi/Bluetooth transport, attachments, audio recording, group membership synchronization, cryptographic protection and biometric locking must be implemented and tested before those capabilities can be called complete.

## Offline delivery
Messages can reach another phone only while both phones are reachable over a supported local connection (for example, the same Wi-Fi/hotspot network or a direct Bluetooth connection). If the recipient is away or powered off, the sender can retain a local pending message, but no remote delivery is possible without an online relay.

## Privacy
No custom cryptography will be used. Before sensitive conversations are enabled for release, local data encryption and a reviewed end-to-end protocol must be integrated and independently tested. A calculator-like entry screen cannot hide the installed app from Android settings or system records.

## Build
Use Java 17, Android SDK 35 and Gradle 8.9:
```bash
gradle assembleDebug
```
