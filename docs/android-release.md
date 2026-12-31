# Signed APK verification

The [Android workflow](../.github/workflows/android.yml) calls
[Android verification](../.github/workflows/android-verify.yml) at the same commit.
Four jobs start at once: the release scripts and journey handles (against the push or PR base), the
tests, lint with the debug build, and on `main` the signed build. The signed build skips its own lint
pass, because publication waits for the lint job.
Pull requests run the checks without signing or publishing. Only the main lint job writes the
Gradle cache. Its key is made of the Gradle files, so the first run after one changes starts empty. The signing job can read it and runs without the configuration cache.

On `main`, the build signs once and records the APK's SHA-256 after checking its certificate, package,
version code, SDK, ABI, debug flag, food pictures and bundled exercise, motion and voice assets.
The pinned certificate in [bin/verify-apk](../bin/verify-apk) comes from Eisen's published signing key.
Investigate a mismatch before changing the pin. A different key can prevent existing users from updating.

New pushes supersede verification on the same branch or PR. Manual runs and reruns have separate
groups. Publication waits for all checks, runs under a separate lock and leaves a newer published
build alone. A push can cancel verification without interrupting an upload already in progress.

## Building for Google Play

Add `-Pplay` to `assembleRelease` or `bundleRelease`. It leaves out the original food pictures in `app/src/classic`, which
show real packages, and hides Settings → Food pictures → Food picture style. The APK published on GitHub keeps both styles.
`bin/verify-apk` checks that the APK has all original pictures, or none with `--play`.

## Investigating a failed run

Start with the failed job's summary. Download `android-reports-*` for the test report, `android-lint-*` for lint (both with the
Gradle timing profile), or `release-verification-*` for the emulator logs and screenshots. Both are
retained for seven days. Compare warm runs separately from the first run after Gradle inputs change.

`bin/test-workflow` runs the workflow's shell steps with a fake SDK and release, including a stale
build and corrupted APKs. `bin/check` also runs the shared release journey in Robolectric. A tap,
wait or assertion must find its target in the current viewport. Use `reach` only when the intended
interaction includes scrolling. A control that should already be visible needs a layout fix.

## Checking a signed APK locally

To check an already signed APK locally, set `JAVA_HOME` to JDK 21 and `ANDROID_HOME` to the SDK.
Install Build Tools 37.0.0, platform tools, the emulator, and the Android 36 Google APIs system image
for your host (`arm64-v8a` on Apple Silicon or `x86_64` on Linux). Use the expected version code
from the build, which defaults to 1 locally.

```sh
apk=apps/android/app/build/outputs/apk/release/app-release.apk
bin/verify-apk "$apk" "${EISEN_VERSION_CODE:-1}" && bin/smoke-apk "$apk"
```

[bin/smoke-apk](../bin/smoke-apk) starts a fresh, muted Pixel 8 on port 5558 and removes it on exit.
The Linux job checks for ARM64 translation before installing the unchanged APK. The release journey
checks the installed bytes, exercises real screens including ML Kit label reading, and checks logcat.
The boot and the journey have five minutes in CI, then the step fails. So the phone takes only what the
JVM cannot show; the steps between `jvm begin` and `jvm end` in the journey run in `bin/check` alone.
Look in `verify/android/*-release-eisen-smoke/` and `verify/android/emulator/` or download the
`release-verification-*` artifact within seven days. A failed build or journey blocks publication.

The publish job verifies the original digest again, uploads `eisen.apk` and `eisen.apk.sha256`, then
downloads the published APK and checks it against the build digest. A failure at this last step
needs investigation because the rolling release has already changed.
