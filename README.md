# ntfy watch

A small Wear OS app that subscribes to one [ntfy](https://ntfy.sh) topic on its own, so messages
reach your watch even when your phone is away. Unofficial; not made by the ntfy project.

- Tap **Topics**, then **Add topic**, and type or say a topic. Add as many as you like; tap a
  topic twice to remove it. Topics stay on the watch unless you turn on Drive sync (below).
- The watch checks ntfy.sh every 15 minutes (change it in **Settings**: 15 min up to 12 h;
  Wear OS may stretch it to save battery), and every time you open the app. **Refresh** checks now.
- **Caffeine mode** (in Settings) checks much more often for a while: every 1 to 10 minutes,
  for 15 min up to 12 h. Each check wakes the watch, so it uses more battery.
  The main screen shows when it ends; switch it off in Settings.
- New messages show as notifications and buzz your wrist, with no sound. They stay quiet in Do Not
  Disturb. The app keeps the last 30 messages.
- If the app's notifications are switched off, the main screen says so; tap it to open the setting.
- The first check of a new topic fills the list from the last 12 hours without buzzing.

## Install

Download `ntfy-watch.apk` from the latest release, then with the watch on wireless debugging:

```
adb install -r ntfy-watch.apk
sleep 10   # on a first install, the Galaxy Wearable phone app switches notifications off after a second
adb shell pm grant com.patrickreynolds.ntfywatch android.permission.POST_NOTIFICATIONS
```

## Build

Needs the Android SDK (API 35) and Java 17 or newer.

```
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`, signed with your debug key.

## Drive sync (shares topics with the better-nfty phone app)

**Settings > Google Drive > Sync topics** signs in with Google, then merges this watch's topics with the list that the
[better-nfty](https://github.com/PatrickReynoldsCoding/better-nfty) phone app keeps in the hidden app folder of the same
Google Drive. After the first sign-in the watch syncs by itself before each check and after you add or remove a topic.
Only topics on ntfy.sh are used here; topics on other servers stay in the file for the phone. The rules are in the
better-nfty README ("Drive sync"). `TopicSyncPlanner.kt` here is a copy of the phone app's file; keep them in step.
Needs Google Play services and a Google Cloud OAuth Android client for this package and the signing key's SHA-1.
