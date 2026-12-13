# ntfy watch

A small Wear OS app that subscribes to one [ntfy](https://ntfy.sh) topic on its own, so messages
reach your watch even when your phone is away. Unofficial; not made by the ntfy project.

- Tap **Topics**, then **Add topic**, and type or say a topic. Add as many as you like; tap a
  topic twice to remove it. Topics stay on the watch only.
- The watch checks ntfy.sh every 15 minutes (change it in **Settings**: 15 min up to 12 h;
  Wear OS may stretch it to save battery), and every time you open the app. **Refresh** checks now.
- **Caffeine mode** (in Settings) checks much more often for a while: every 1 to 10 minutes,
  for 15 min up to 12 h. It keeps the watch awake to do so, so it uses more battery.
  A notification with a **Stop** button shows while it runs.
- Each new message buzzes as a notification. The app keeps the last 30.
- The first check of a new topic fills the list from the last 12 hours without buzzing.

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
