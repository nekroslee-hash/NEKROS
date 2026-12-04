# NEKROS PRIVATE — Offline Android V1 candidate

Native Android Java application for nearby phone-to-phone messaging. Android 10+ (API 29+).

## Included
- Local conversations, local groups, search, and on-device history.
- Optional PIN gate using PBKDF2-HMAC-SHA256 with a random salt.
- Wi-Fi / hotspot TCP text messaging on port 47821.
- Bluetooth Classic RFCOMM messaging with already-paired Android devices.
- Actual file transfer over Wi-Fi and Bluetooth, streamed in chunks (up to 512 MiB per file).
- Voice-note recording and the ability to send the recorded audio file.
- Received files are saved in the app's private received folder and can be opened through Android's file picker/viewer integration.
- No phone number, account, backend, cloud relay, or Internet server is used.

## Connection procedure
### Wi-Fi / hotspot
1. Connect both phones to the same Wi-Fi network or connect the recipient phone to the sender's hotspot.
2. Open NEKROS PRIVATE on both phones. The receiving TCP service starts automatically.
3. On the receiving phone, find its local IP address in Android Wi-Fi details.
4. On the sending phone, open a conversation, choose a file or send a text, and enter the recipient's local IP.

### Bluetooth
1. Pair the two phones in Android Bluetooth settings.
2. On the receiving phone, open NEKROS PRIVATE and tap **فعال‌سازی دریافت Bluetooth**.
3. On the sending phone, choose Bluetooth and select the paired recipient.

## Important V1 limitations
- This is a local-network messenger; it cannot reach distant/offline devices without a relay server.
- Wi-Fi discovery is manual IP entry. Bluetooth uses Android's paired-device list; automatic discovery/pairing is not included.
- Group records are local only; multi-device group synchronization and delivery/read receipts are not included.
- The Wi-Fi protocol is not end-to-end encrypted. Use only on a trusted Wi-Fi/hotspot network; do not transmit sensitive or confidential information. Bluetooth uses Android's paired RFCOMM connection security, but this does not make the whole app end-to-end encrypted.
- The optional PIN protects the app screen only; it does not encrypt the local database or files.
- No physical two-device compatibility test has been performed by this repository build alone. A successful APK build is not proof of real-world connectivity.

## Build
Java 17, Gradle 8.9, Android SDK 35. Run `gradle assembleDebug`.


## Rebuilt messenger interface
The app now uses a minimal pastel messenger UI with animated boy/girl avatars, editable profile name/photo, local Wi-Fi/Wi-Fi Direct and paired Bluetooth messaging, and local file sending/receiving. The provided pink flower photo is used as the app logo.
