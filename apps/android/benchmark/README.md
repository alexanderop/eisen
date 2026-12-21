# Measuring startup and browsing

This optional runner uses a separate, release-optimized installation with the suffix `.performance`. It never installs over the regular app. Use a dedicated API 36 or newer ARM64 device. Keep it cool, unplugged and out of battery saver for timings. An emulator can check the journey and collect a profile, but its timings are not representative.

Run from apps/android with just the intended device connected. The test runner needs UI Automator to interact across processes and AndroidX Macrobenchmark to collect frame times and profiles. These dependencies stay outside the normal app.

```sh
./gradlew -Pperformance :app:installRelease
./gradlew -Pperformance :benchmark:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.alexanderop.eisen.benchmark.EisenProfile
```

Look for the generated baseline text under benchmark/build/outputs/connected_android_test_additional_output. To test that profile, copy the baseline text to app/src/main/baseline-prof.txt in a disposable checkout, rebuild and reinstall with the first command, then run the comparison.

```sh
./gradlew -Pperformance :benchmark:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.alexanderop.eisen.benchmark.EisenBenchmark
```

Compare cold and profiled timeToInitialDisplayMs medians on the same device, OS and data. The profiled test requires a packaged profile. Inspect frameOverrunMs percentiles and traces for the Food and Progress journey. Use a representative fictional diary and training history for scrolling. Record the fixture and device with the results. Only ship a generated profile after measuring its impact and reviewing its content.
