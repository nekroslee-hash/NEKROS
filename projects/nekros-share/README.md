# NEKROS SHARE

NEKROS SHARE is an Android sender app for transferring files from an Android phone to a first-generation Amazon Kindle Fire (2011) over a local Wi-Fi hotspot. It does not use Bluetooth or require internet access.

## What is included

- Native Android app written in Java (application ID: `com.nekros.share`)
- Dark black/red interface
- Android Storage Access Framework file picker with multi-select
- Local HTTP server on TCP port `8765`
- Simple HTML download page designed for older Kindle browsers
- Per-session access key on the local download page and every download URL
- Start/stop controls and visible connection addresses
- Standalone Gradle project
- GitHub Actions workflow that builds a release APK

## Transfer steps

1. Enable the phone's Wi-Fi hotspot.
2. Connect the Kindle Fire to that hotspot.
3. Open NEKROS SHARE on the phone and select one or more files.
4. Tap **Start sharing**.
5. Open one of the displayed `http://...` addresses in the Kindle browser.
6. Tap the download link for the required file.
7. Stop sharing on the phone after downloads finish.

Keep the app open while transferring. The server is intentionally stopped when the app is closed. The app does not enable the hotspot automatically; Android hotspot controls remain under the user's control.

## Build

The standalone Android project is in this directory. It uses Android Gradle Plugin 8.7.3, Gradle 8.9, Java 17, compile SDK 35, and minimum Android API 23.

From the repository root:

```bash
gradle -p projects/nekros-share :app:assembleRelease
```

The release APK is generated at:

```
projects/nekros-share/app/build/outputs/apk/release/app-release.apk
```

A GitHub Actions workflow named **Build NEKROS SHARE APK** also runs on pushes to the feature branch when this project changes. It uploads the APK as a workflow artifact.

## Compatibility and testing status

- Sender target: Android 6.0+; the intended phone is Android 10.
- Receiver: Kindle Fire 1st generation (2011), using its built-in browser; no Kindle app is required.
- Actual transfer compatibility has not yet been verified on the physical Kindle. The Kindle's ability to join the phone hotspot, load the local HTTP page, and download large files must be tested on-device.
- The app currently supports one-way transfer from phone to Kindle.

## Network and safety notes

- Both devices must be connected to the same local Wi-Fi network, normally the phone hotspot.
- No internet connection is needed after the hotspot is active.
- The server listens on port 8765 and is intended for a trusted local network only.
- A random session access key is required to open the download page and download files.
- Stop the server when finished. Do not leave file sharing enabled on an untrusted network.
