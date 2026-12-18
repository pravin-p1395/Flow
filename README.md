# FocusFlow Premium Android

A native Kotlin + Jetpack Compose productivity app starter with a multi-screen dark UI.

## Included
- Dashboard with daily progress, stats, priorities and Open-Meteo weather lookup (no API key)
- Task create, search, complete and delete; task data persisted locally
- Pomodoro focus timer with 15/25/45/60 minute presets
- Daily habit checklist and add-habit UI
- Basic productivity insights
- Android speech-recognition permission declared for future voice-entry flow
- GitHub Actions debug APK build

## Build APK
1. Upload the contents of this folder to a GitHub repository.
2. Open **Actions** and run **Build FocusFlow APK**.
3. Download the `FocusFlow-debug-apk` artifact.

## Notes
- Weather requires internet and a city name. Open-Meteo is used without an API key.
- Tasks are stored on-device using SharedPreferences.
- This is not a Google Drive sync or Google Calendar sync build. Those require OAuth consent.
- Android speech input UI is not wired in this version; RECORD_AUDIO is declared but not requested at runtime.
- Reminder scheduling and reliable background alarms are not yet implemented in this Compose build.
- The APK is a debug build, not a Play Store release.
