# AGENTS.md: working on ntfy watch

A Wear OS app for a Galaxy Watch 5 Pro (Wear OS 6). README.md says what it does.
Same setup as ~/repos/move-reminder; its AGENTS.md has how to connect to the watch.

- Build and test: `./gradlew :app:testDebugUnitTest :app:assembleDebug` (Gradle 9.6: this machine has Java 25).
- `Ntfy.kt` is pure Kotlin with unit tests: parsing, topic rules, and `Inbox` (topics, messages,
  newest id per topic, which topics had their first check). Change it with a test.
- `Choices.kt` is pure too: the setting choices and caffeine timing.
- `CaffeineService.kt` is a foreground service with a wake lock that checks every 1–5 min until a set time.
- `Checker.kt` does the network check, storage and notifications; `MainActivity.kt` is the screen.
- The topic is private. Never write it into the repo, a log or a commit.

See what the app saved: `adb exec-out run-as com.patrickreynolds.ntfywatch cat shared_prefs/ntfy.xml`

## Buzzing

- A notification alone makes a sound on the Galaxy Watch but no vibration (tested 18 Dec 2026), so
  `Buzz.kt` vibrates directly with `USAGE_ALARM`. That gets through Do Not Disturb, so it checks that first.
- No notifications at all? `dumpsys package com.patrickreynolds.ntfywatch | grep POST_NOTIFICATIONS`
  must say `granted=true`. A fresh install resets it.
- Did it buzz? `dumpsys vibrator_manager | grep ntfywatch` lists each vibration.
- Signing: the copy on the watch (installed 14 Dec 2026) was signed on another computer, and Drive sync
  is tied to that key. If `adb install -r` says the signatures don't match, don't uninstall (that loses
  the topics and Drive sign-in); build on the computer that has the key. To test from here, add a
  temporary `applicationIdSuffix` and install a copy next to it.

## adb safety

The watch drops off wireless debugging often, and this machine also runs a shared phone emulator.
`adb -s ""` (an empty serial) falls back to the emulator. Check the serial is not empty before every
adb step, and stop if the watch is gone.
