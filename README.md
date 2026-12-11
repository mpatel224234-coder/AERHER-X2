# AETHER-X2 — Offline Hand Gesture Control for Android

Native Kotlin Android app using CameraX and MediaPipe Tasks Vision. Minimum Android version: Android 9 (API 28).

## Build an APK with GitHub Actions
- Every push to `main` starts the **Build AETHER-X Android APK** workflow.
- The workflow downloads the MediaPipe Hand Landmarker task model into the app assets, then builds the debug APK.
- Download the APK from the workflow's **Artifacts** section. Push and manual workflow runs also publish a GitHub Release.

## Build locally
Open this repository in Android Studio with JDK 17 and Android SDK 35, then run **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## App permissions
The app requires camera access for hand tracking. The optional accessibility service must be enabled by the device owner in Android Accessibility settings before system-wide gesture actions can work.

## Notes
The included hand-tracking model is downloaded during CI rather than committed to this repository. The app source is organized under `app/src/main`.


## Air Control update
The accessibility service now displays a floating cursor overlay. Open the app, tap **Enable Air Control**, enable AETHER-X in Android Accessibility settings, then return to the app. Use the index finger to move the cursor, pinch to tap, and horizontal swipe gestures to navigate. Test all controls on the target phone before presenting.
