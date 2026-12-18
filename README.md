# FocusFlow Android

A personal productivity app starter built with native Kotlin Android. It is designed to work without API keys or paid services for its core features.

## Included features

- Create, edit, duplicate, complete and delete tasks
- Task category, priority, due date and notes
- Local notifications and task reminders (Android may ask for notification/exact-alarm permission)
- Add a task to the phone's calendar using Android's calendar insert screen; the user confirms the save
- Voice task capture using Android's speech recognition service (availability and network/offline behavior depend on the device's speech service)
- Pomodoro focus timer
- Habit checklist with daily completion
- Basic productivity insights
- Weather lookup by city using Open-Meteo Geocoding + Forecast APIs; no API key, internet required, attribution shown in app
- Local task/habit storage on the device

## Not included

- Google Drive cloud backup/sync: requires Google OAuth setup and user authorization
- Google Calendar background sync: requires Google OAuth setup and user authorization. The app only offers a user-confirmed local calendar insert action.
- Puter.js AI: requires a WebView/JavaScript integration and Puter user authorization/usage conditions, so it is intentionally not included in this no-credentials build.

## Build APK with GitHub Actions

1. Create a GitHub repository and upload the contents of this folder to its root.
2. Open the **Actions** tab and enable workflows if GitHub asks.
3. Run **Build FocusFlow APK** using **Run workflow**, or push a commit to `main`/`master`.
4. Open the completed workflow run and download the `FocusFlow-debug-apk` artifact.
5. Extract the artifact ZIP to get `app-debug.apk`.

The workflow uses JDK 17 and Gradle 8.9. No API keys or GitHub secrets are required.

## App identity

- Package: `com.zyndx.focusflow`
- App name: FocusFlow
- Min Android: Android 8.0 (API 26)

## Notes

This is a starter project, not a Play Store release build. Test reminders, speech input and calendar insertion on your own device. Weather requires an internet connection. Speech recognition depends on a recognition service installed/enabled on the phone. The app does not upload task or habit data to a server.
