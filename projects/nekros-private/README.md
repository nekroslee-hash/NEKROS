# NEKROS PRIVATE — Offline Alpha

Android 10+ native Java application. No phone number, email, account, cloud backend or internet relay is used.

## Included in this alpha
- Local SQLite conversations and local groups.
- Search and local history.
- Local profile name.
- Optional PIN gate (PBKDF2-HMAC-SHA256 with random salt).
- Open-document picker for local attachments.
- Local voice-note recording.
- Local TCP text-message receiver and manual-IP sender for phones on the same Wi-Fi/hotspot.
- Bluetooth Classic RFCOMM text transport for Android devices paired in system Bluetooth settings.
- Black/red interface.

## Limitations — do not treat this alpha as secure or complete
- The LAN text transport is not encrypted and is not end-to-end encrypted. Use only on a trusted network; do not send sensitive information.
- Wi-Fi and Bluetooth text transfer are basic transports and still require real two-device validation.
- Attachments and voice notes are stored locally; file/audio transfer between phones is not implemented.
- Group chats are local records only; group synchronization is not implemented.
- PIN protects the app screen only; it does not encrypt the SQLite database or files.
- Bluetooth currently uses already-paired devices; automatic nearby discovery, file/audio transfer, delivery/read receipts, and message queue synchronization are not implemented.
- Messages cannot reach a phone that is away/offline without a server relay.

## Build
Java 17, Gradle 8.9, Android SDK 35. Run `gradle assembleDebug`.
