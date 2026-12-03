# NEKROS SHARE

A separate Android-to-Kindle file transfer utility maintained inside the NEKROS repository.

## Purpose
Send files from an Android phone to a first-generation Amazon Kindle Fire (2011) without internet or Bluetooth.

## Transfer method
1. Connect the Kindle to the phone's Wi-Fi hotspot.
2. Select a file in the Android sender app.
3. Start the local HTTP server.
4. Open the displayed local address in the Kindle browser.
5. Download the selected file.

The Kindle does not need a companion app; it uses its browser.

## Compatibility
The sender targets modern Android (the user's phone runs Android 10). The Kindle receiver uses plain HTML and HTTP for compatibility with its older browser. Actual Kindle hotspot and download behavior must be tested on the device.

## Status
Initial source scaffold. Not yet built or device-tested.

## Security
The server is intended only for a trusted local hotspot. Stop sharing after the transfer.
