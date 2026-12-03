# NEKROS PRIVATE — Offline Alpha

Android 10+ native Java application. No phone number, email, account, cloud backend or internet relay is used.

## Included in this alpha
- Local SQLite conversations and local groups.
- Search and local history.
- Local profile name.
- Optional PIN gate (PBKDF2-HMAC-SHA256 with random salt).
- Open-document picker for local attachments.
- Local voice-note recording.
- A local TCP text-message receiver on port 47821 and manual-IP sender for phones on the same Wi-Fi/hotspot.
- Black/red interface.

## Limitations — do not treat this alpha as secure or complete
- The LAN text transport is not encrypted and is not end-to-end encrypted. Use only on a trusted network; do not send sensitive information.
- The current sender flow is a basic connectivity scaffold and needs device-to-device validation.
- Attachments and voice notes are stored locally; file/audio transfer between phones is not implemented.
- Group chats are local records only; group synchronization is not implemented.
- PIN protects the app screen only; it does not encrypt the SQLite database or files.
- No calculator disguise, biometric unlock, automatic nearby discovery, delivery/read receipts, or message queue synchronization yet.
- Messages cannot reach a phone that is away/offline without a server relay.

## Build
Java 17, Gradle 8.9, Android SDK 35. Run `gradle assembleDebug`.
