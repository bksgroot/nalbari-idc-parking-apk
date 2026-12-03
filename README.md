# Nalbari IDC Parking Check — Android APK Project

This Android project wraps your live Google Apps Script web app:
`https://script.google.com/macros/s/AKfycbwHa2rawm69P-rZGoYAg5aH4OPgs6Wyoheo8j0whtrjc8c9kPbzIFEFlxwVyK_hjhVN/exec`

## Features Included
- Native Android **Camera** permission + WebView `onPermissionRequest` auto-grant for live **Scan QR**
- Native **File & Camera Chooser** for **Owner Photo**, **Bulk Excel Upload**, and **Scan QR via Camera Photo**
- **Download support** (`data:` PNG passes & `blob:` Excel templates saved directly to Android `Downloads`)
- DC's Office, Nalbari launcher icon (`ic_launcher.webp`)

## How to Get the `.apk` (No Android Studio Required)
1. Create a new repository on [GitHub](https://github.com/new) (e.g., `nalbari-idc-parking-apk`).
2. Upload all files from this folder (`nalbari-idc-parking-check-android`) to that GitHub repository (or `git init` / `git push`).
3. Go to the **Actions** tab in your GitHub repository.
4. Click **Build Android APK** → wait ~2 minutes → download **`Nalbari-IDC-Parking-Check-APK`** (`app-debug.apk`).
5. Transfer `app-debug.apk` to your Android phone and install it.

## Local Build (If You Have Android Studio)
Open this folder in **Android Studio** and click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
