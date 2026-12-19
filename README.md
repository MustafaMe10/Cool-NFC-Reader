# Cool NFC Reader

A privacy-first Android NFC reader with human-readable scan results.

## Features

- Detect NFC tags and supported smart cards using Android reader mode.
- Identify supported contactless payment networks from the public PPSE application directory when available.
- Show a simple payment-card style summary instead of dumping raw hexadecimal data.
- Display tag UID and friendly NFC technology names.
- Read and decode NDEF text and URI records.
- Works offline and does not request internet access.

## Payment-card privacy

The app only selects the public PPSE directory to identify available payment applications. It does **not** request or display full card numbers, expiry dates, PINs, security codes, authentication data, or transaction cryptograms. A card may decline directory access; in that case it is shown as a generic ISO-DEP smart card. ISO-DEP alone does not prove that a card is a bank card.

## Build

1. Open this repository in Android Studio.
2. Install Android SDK 36 and use JDK 17.
3. Allow Gradle sync to finish.
4. Connect a physical Android phone with NFC enabled and press **Run**.

The Android emulator cannot scan physical NFC cards. Device support and the information exposed by a card vary by phone and card issuer.

## Project

- Language: Kotlin
- UI: Android Views
- Minimum Android version: Android 6.0 (API 23)
- Target SDK: 36


Build workflow is configured to run on pushes to `main` and manual dispatch.
