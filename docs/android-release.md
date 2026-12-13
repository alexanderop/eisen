# Signed APK verification

The [Android workflow](../.github/workflows/android.yml) runs the test suite.
On `main`, it signs once and records the APK's SHA-256 after checking its certificate, package,
version code, SDK, ABI, debug flag, food pictures and bundled exercise, motion and voice assets.
The pinned certificate in [bin/verify-apk](../bin/verify-apk) comes from Eisen's published signing key.
Investigate a mismatch before changing the pin. A different key can prevent existing users from updating.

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
Look in `verify/android/*-release-eisen-smoke/` and `verify/android/emulator/` or download the
`release-verification-*` artifact within seven days. A failed build or journey blocks publication.

The publish job verifies the original digest again, uploads `eisen.apk` and `eisen.apk.sha256`, then
downloads the published APK and checks it against the build digest. A failure at this last step
needs investigation because the rolling release has already changed.
