# AGENTS.md: working on ntfy watch

A Wear OS app for a Galaxy Watch 5 Pro (Wear OS 6). README.md says what it does.
Same setup as ~/repos/move-reminder; its AGENTS.md has how to connect to the watch.

- Build and test: `./gradlew :app:testDebugUnitTest :app:assembleRelease` (Gradle 9.6: this machine has Java 25).
- **Put the release build on the watch, not debug.** Android won't precompile a debug build, so scrolling is
  slow. Release is signed with the debug key, so either build installs over the other and keeps the data.
  Precompile it: `adb shell cmd package compile -m speed -f com.patrickreynolds.ntfywatch`.
- `Ntfy.kt` is pure Kotlin with unit tests: parsing, topic rules, and `Inbox` (topics, messages,
  newest id per topic, which topics had their first check). Change it with a test.
- `Choices.kt` is pure too: the setting choices and caffeine timing.
- `Caffeine.kt` checks every 1–10 min until a set time, with an exact alarm for each check. No foreground service,
  on purpose: Android makes those show a notification all the time, and the user doesn't want one.
- `Checker.kt` does the network check, storage and notifications; `MainActivity.kt` is the screen.
- The topic is private. Never write it into the repo, a log or a commit.

See what the app saved (debug build only: install it over the release, then put the release back): `adb exec-out run-as com.patrickreynolds.ntfywatch cat shared_prefs/ntfy.xml`

## Buzzing

- A notification alone makes a sound on the Galaxy Watch but no vibration (tested 18 Dec 2026), so
  `Buzz.kt` vibrates directly with `USAGE_ALARM`. That gets through Do Not Disturb, so it checks that first.
- No notifications at all? `dumpsys package com.patrickreynolds.ntfywatch | grep POST_NOTIFICATIONS`
  must say `granted=true`. About a second after a fresh install, the phone's Galaxy Wearable app switches
  it off. So wait a few seconds, run `pm grant`, and check it again a few seconds later.
- Did it buzz? `dumpsys vibrator_manager | grep ntfywatch` lists each vibration.
- Signing: since 18 Dec 2026 the copy on the watch is signed with the Linux machine's debug key. Drive sync
  needs that key's SHA-1 in the Google Cloud OAuth client. A build from another computer won't install
  over it: don't uninstall without backing up `shared_prefs/ntfy.xml` first.

## adb safety

The watch drops off wireless debugging often, and this machine also runs a shared phone emulator.
`adb -s ""` (an empty serial) falls back to the emulator. Check the serial is not empty before every
adb step, and stop if the watch is gone.
