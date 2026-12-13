# ntfy watch

A small Wear OS app that subscribes to one [ntfy](https://ntfy.sh) topic on its own, so messages
reach your watch even when your phone is away. Unofficial; not made by the ntfy project.

- Tap **Set topic** and type or say your topic. It stays on the watch only.
- The watch checks ntfy.sh every 15 minutes (change it in **Settings**: 15 min, 30 min, 1 h or 2 h;
  Wear OS may stretch it to save battery), and every time you open the app. **Refresh** checks now.
- **Caffeine mode** (in Settings) checks much more often for a while: every 1, 2 or 5 minutes,
  for 30 min, 1 h, 2 h or 4 h. It keeps the watch awake to do so, so it uses more battery.
  A notification with a **Stop** button shows while it runs.
- Each new message buzzes as a notification. The app keeps the last 30.
- The first check after you set a topic fills the list from the last 12 hours without buzzing.

## Install

Download `ntfy-watch.apk` from the latest release, then with the watch on wireless debugging:

```
adb install -r ntfy-watch.apk
adb shell pm grant com.patrickreynolds.ntfywatch android.permission.POST_NOTIFICATIONS
```

## Build

Needs the Android SDK (API 35) and Java 17 or newer.

```
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.
