# Tulsi — Android starter project

A free-first Android starter application built with Kotlin and Jetpack Compose.

## Included in this first version

- Premium dark navy interface
- Home dashboard
- Offline task list (stored locally)
- Complete / delete tasks
- One-minute test reminder using Android AlarmManager and notifications
- Offline companion conversation starter
- Settings screen
- GitHub Actions workflow to build a debug APK

## Important limitations

This is a first working foundation, not the complete advanced AI assistant described in the product vision.
The companion replies are rule-based and work offline. No paid API, backend, account, or subscription is used.
Reminder scheduling in this starter schedules a test reminder for approximately one minute later; it is not yet a full date/time recurrence editor. Android notification permission and device battery settings can affect delivery.

## Build APK on GitHub

1. Create a new public repository named `tulsi-android` (or use another repository).
2. Upload the contents of this ZIP to the repository root. Do not upload the ZIP itself.
3. Commit the files to the `main` branch.
4. Open the repository's **Actions** tab.
5. Select **Build Tulsi APK** and run it, or wait for the push-triggered build.
6. Open the successful workflow run and download the `Tulsi-debug-apk` artifact.
7. Extract the artifact ZIP and install `app-debug.apk` on your Android phone.

## Build requirements

- JDK 17
- Android SDK platform 35
- Android build tools
- Gradle 8.9 or compatible Gradle 8.x

## Package

`com.tulsi.assistant`

## Next development steps

1. Verify build and install on device.
2. Replace local JSON preferences with Room database.
3. Add full reminder date/time and recurrence management.
4. Add memory controls and chat persistence.
5. Evaluate genuinely free local AI model options.
6. Add voice input and text-to-speech.
7. Add calendar, habits, goals and analytics.
