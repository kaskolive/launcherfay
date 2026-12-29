# Launcherfay

A minimalistic Android launcher that helps organize apps into named **spaces** — separate workspaces for work, games, finance, or any other category.

## Features

- **Spaces** — create, edit, reorder, and delete app groups. Each space contains its own set of apps.
- **Quick switch** — select a space from the list to see only its apps. Tap any app to launch it.
- **Floating overlay button** — when a space is active, a semi-transparent "Launcherfay" button appears on screen (left-middle, draggable, 75% transparent). Tap it to instantly return to the active space from any app.
- **Persistent notification** — shows the name of the active space in the notification shade. Tap to open the launcher with that space.
- **Recent stack** — the last opened apps are displayed below the active space for quick relaunch.
- **Settings** — toggle the floating button on/off from the gear icon on the home screen.
- **Home screen search** — filter spaces by name.

## Permissions

| Permission | Why needed |
|------------|------------|
| `POST_NOTIFICATIONS` | Show active space notification (Android 13+) |
| `SYSTEM_ALERT_WINDOW` | Show floating overlay button on top of other apps |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Keep the floating button alive while an app is open |

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material3
- **Architecture:** MVVM (AndroidViewModel + StateFlow)
- **Database:** Room (KSP)
- **Build:** Gradle 9.4.1, AGP 9.2.0
- **Min SDK:** 26 (Android 8.0)
- **Target SDK:** 37

## Build

```bash
./gradlew :app:assembleDebug
```

Install the APK:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## License

Apache 2.0
