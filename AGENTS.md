# AGENTS.md: working on ntfy watch

A Wear OS app for a Galaxy Watch 5 Pro (Wear OS 6). README.md says what it does.
Same setup as ~/repos/move-reminder; its AGENTS.md has how to connect to the watch.

- Build and test: `./gradlew :app:testDebugUnitTest :app:assembleDebug` (Gradle 9.6: this machine has Java 25).
- `Ntfy.kt` is pure Kotlin with unit tests (parsing, merging, topic rules). Change it with a test.
- `Checker.kt` does the network check, storage and notifications; `MainActivity.kt` is the screen.
- The topic is private. Never write it into the repo, a log or a commit.

See what the app saved: `adb exec-out run-as com.patrickreynolds.ntfywatch cat shared_prefs/ntfy.xml`
