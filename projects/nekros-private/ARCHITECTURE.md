# NEKROS PRIVATE — Architecture

## 1. Android client
- Native Android application, Java 17, minSdk 23.
- UI/navigation layer separated from messaging, storage, identity and transport layers as implementation grows.
- Room/SQLite is the planned local source of truth.
- Outbox records message state: queued, sending, sent-to-server/peer, delivered, read, failed.
- Attachments are stored as encrypted local files; database rows contain metadata and encrypted file references.

## 2. Identity and accounts
- Every installation receives a random internal device identity.
- A NEKROS account uses a username and a securely hashed password on the server; no phone number is required.
- Google sign-in, if enabled, uses official OAuth/OpenID Connect. The app must never collect a Google password.
- Guest mode creates a local identity and local-only conversation space. Moving a guest identity to another device requires an explicit secure migration flow.

## 3. Online delivery
- Android client authenticates to an HTTPS backend.
- Backend stores account/device registration, public key bundles, conversation routing metadata and encrypted message envelopes.
- Realtime delivery uses a persistent connection where practical; offline recipients receive queued encrypted envelopes after reconnecting.
- Server cannot read message plaintext when end-to-end encryption is correctly implemented.
- Push notifications should contain no message plaintext by default.

## 4. Nearby delivery
- Initial proof-of-concept: discover and connect nearby Android devices using a supported peer-to-peer transport.
- Evaluate Google Nearby Connections availability and its device/Play-services requirements; retain a Wi-Fi Direct/local-network fallback where feasible.
- Bluetooth is useful for discovery and small transfers; Wi-Fi-based links are preferred for large media.
- Nearby discovery and connection require explicit Android runtime permissions and clear user consent.
- A direct local transfer is possible only while both devices are reachable and participating.

## 5. Cryptographic requirements
- Do not implement custom cryptography.
- Select a maintained, reviewed protocol/library and verify Android compatibility before implementation.
- Use authenticated key establishment, forward secrecy, per-device identity keys, signed/prekey bundles, replay protection and key-change warnings as supported by the selected protocol.
- Encrypt local database/media with keys protected by Android Keystore where supported.
- TLS protects transport to the server but is not a substitute for end-to-end encryption.
- Group encryption requires a protocol designed for groups; do not improvise group key distribution.

## 6. Threat model and limitations
- Protect message content from network observers and the relay service once E2EE is implemented.
- Protect local data against casual access using encrypted storage and device authentication.
- No application can guarantee invisibility from Android settings, installed-app lists, usage records, backups, screenshots, a compromised device, or a person with unlocked physical access.
- Metadata such as timing, approximate traffic volume, and network endpoints may remain visible.

## 7. Implementation order
1. Buildable Android shell.
2. Local data model and encrypted outbox.
3. Nearby text-only proof-of-concept.
4. Backend identity and online queue.
5. Audited E2EE integration and key verification.
6. Media transfer, groups, customization, notifications.
7. Security review and release process.

No feature should be described as secure or complete until it has been implemented and tested.
