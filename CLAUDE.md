# Lumina TV

Android IPTV player for phone, tablet and Android TV. Hebrew (RTL) UI. Personal app, installed by sideloading the APK that CI builds.

## Project files
- Read `PROJECT.md` (goal, settings, merge mode), `DECISIONS.md` (do not undo a decision without asking; add new ones at the top) and `OPERATIONS.md` (services, secrets' locations, release) before changing anything. `.night-shift/config.yml` holds night-shift defaults.

## Stack
- Kotlin, Jetpack Compose + Material 3, Media3 (ExoPlayer: HLS, DASH, OkHttp data source)
- Room (local DB), DataStore (preferences), Retrofit + Moshi + OkHttp
- Firebase: Auth (Google sign-in through Credential Manager), Firestore (named database, see `firebase.json`), Crashlytics
- Versions live in `gradle/libs.versions.toml`. AGP 9, JDK 21 in CI.

## Layout
- `app/src/main/java/com/example/`
  - `MainActivity.kt`
  - `viewmodel/LuminaViewModel.kt`: single large ViewModel (~2.2k lines), most app state lives here
  - `data/`: `iptv/` (Xtream client, M3U, XMLTV EPG parser, catalog), `cloud/` (Firestore sync), `local/` (Room, DataStore), `football/` (ESPN data), `update/` (in-app updates from GitHub Releases)
  - `ui/`: `screens/`, `player/`, `providers/`, `components/`, `auth/`, `LuminaAppShell.kt`
- `firestore.rules` + `firestore.test.js`: Firestore security rules and their tests
- `.github/workflows/build-apk.yml`: builds the `optimized` APK (R8 + resource shrinking, not debuggable, same key as debug) on every PR and on push to main, then launches it on an emulator as a startup smoke test; publishes a GitHub Release only on push to main (versionCode = 100 + run number; the app offers each Release as an update)
- `.github/workflows/setup-signing-key.yml`: one-off, creates the permanent signing key

## Do not change
- `applicationId = "com.aistudio.luminatv.xqpkzm"` and `namespace = "com.example"`: changing them breaks updates in place and Firebase.
- The `signingConfigs` blocks in `app/build.gradle.kts`.
- Firebase project and Firestore database name.
- `app/google-services.json` is not committed. CI restores it from the secret `GOOGLE_SERVICES_JSON`; the signing key comes from `DEBUG_KEYSTORE_BASE64`.

## Building and testing
- R8 is on for `optimized` and `release`. Code that Firestore or anything else reads by reflection needs `@Keep` or a rule in `app/proguard-rules.pro`.
- Android backup and device transfer are off (`allowBackup=false`, rules exclude everything): app files hold the provider password inside stream links and the sign-in session.
- The cloud sandbox usually cannot reach Google's Maven repository, so Gradle builds run in GitHub Actions. Open a PR and read the "Build Lumina TV APK" check.
- Unit tests: `./gradlew :app:testDebugUnitTest` (JUnit + Robolectric, in `app/src/test`). CI runs them on every PR.
- The APK from a PR's CI run (artifact on the run page) is the test build. The user installs it on the TV or phone before merge.

## Working rules
- The owner writes Hebrew and is not a full-time developer. Reply in short, plain Hebrew.
- Never push to `main`. One branch and one PR per feature or fix, with tests where it makes sense.
- Merge only after the owner's explicit OK. After merge, check that the main build passed and a Release was published.
- Several threads open PRs in parallel. Two PRs can merge without a git conflict and still break `main` together (PR 17 changed a function signature, PR 18 called the old one; PR 19 fixed it). So right before merging:
  1. Bring the PR branch up to date with the latest `main` (`gh api -X PUT repos/bogoch/Lumina-IPTV/pulls/<n>/update-branch`, or merge `origin/main` into the branch and push).
  2. Wait for the "Build Lumina TV APK" check on that new head commit to pass. A green check from before the update does not count.
  3. Merge one PR at a time. After each merge, the next PR goes back to step 1.
  If `main` has branch protection with "require branches to be up to date", GitHub enforces this; follow it anyway if it is off.
- Run code review and security review on every PR, and list findings and fixes in the PR body.
- Bugs: find the root cause first (Crashlytics, reproduce, failing test), then fix.
- Free tools only. Say the cost before suggesting anything paid.
- Features the owner chose not to have: PIN or parental lock, night audio boost. Do not add them.
- Model: Sonnet for most work (UI, text, simple bugs, tests); Opus for heavy or risky work (core playback, sync, security, big refactors). Say which one in the first line of each task.
