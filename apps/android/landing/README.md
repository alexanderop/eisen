# Landing for Android

Landing is a separate application. The Gradle module shares Eisen's SDK, Kotlin, Compose, Material 3, serialization, OCR, Gemini Nano and JVM test toolchain. It installs as io.github.alexanderop.landing on Android 16 or newer. From apps/android run the following.

```sh
./gradlew :landing:testDebugUnitTest :landing:lintDebug :landing:assembleDebug :landing:assembleRelease
```

The local release build uses R8 and the developer debug key. Choose a dedicated private upload key and Play signing setup before distribution. The release task does not upload anything. The repository's bin/check includes both modules. Existing hosted Eisen release jobs specifically target :app.

## First practice

1. Open Today and choose Hear the difference. Compare the first two synthetic readings for pitch and the last two for timing.
2. Start daily practice. Hear a speaker from a time-linked TED talk or use a local system voice. The latter is a reading aid and may pronounce the ending differently. Speak the two thoughts in one take. Use a comfortable breath, pause and continue. The stop button ends the take.
3. Listen to the detected gap and judge whether the meaning came through. Repeat to compare the first and most recent attempts. Keep audio only if you intend to revisit it.
4. Move to a phrase. Try a shorter explanation. Finish with your own example. Bookmark an exercise to bring it back for recall. Revisit the next day and try a fresh situation without revealing the words.

The focus is controlled practice of a specific delivery, not a universal rule that all sentences should end lower. The app does not score confidence, health, breath capacity, accents or speaker quality. It does not measure learning outcomes.

## Interaction catalogue

- Today → Start daily practice → Start set. Each completed set advances the saved queue. Back from practice saves the unfinished prompt. Decline replacement to leave an earlier set intact. Undo restores the previous exercise and removes its log and saved audio.
- Library → My scripts. Paste text or use the photo picker. A shared text intent and OCR are previews. Review before replacing a draft. An explicit newline takes precedence over punctuation when splitting the two parts. Save commits a script, Back retains its draft and Discard leaves the saved version unchanged.
- Phrasebook → bookmark. Recall intervals start after the first recall or free delivery. Practice on distinct days lengthens the interval. Use Show words to recover. Optional personal examples appear in Progress.
- Record → Stop recording → Replay gap. Unlike an exercise timer, a speech gap needs continuous input between both utterances. Stop and discard stay outside the scrolling script. The mic is foreground only. Backgrounding interrupts recording. An interruption, denial or unavailable model still allows self-review.
- Settings → On-device speech. Select English or German for recognition. The built-in lessons and interface are English. German system speech is used for personal German scripts when selected. The optional model setup may require downloads and device support. On-device transcription supplies word starts, possible fillers and approximate pace. Recognition can omit fillers or words. Nano can suggest two lines, a shorter version or an improvised question. Confirm the meaning yourself.
- Progress → history. Keeping a take saves signed 16-bit mono PCM in internal app storage. Deleting its set removes the file. Scripts, drafts, examples, bookmarks, focus, dates and summaries remain locally across launches. Transcripts are temporary. No account or app Internet permission. External talk links open another app. Cloud backup and device transfer are excluded.

## Feedback and checks

Analysis.kt uses 20 ms RMS frames, noise and clipping checks and normalized autocorrelation over 40 ms windows. It uses a recognized ending when possible, otherwise the longest plausible internal gap. It estimates pitch direction from voiced samples preceding that gap. The range is relative to the speaker. Ambient noise, breath, long scripts, multiple speakers and pitch tracker errors can move the detected boundary. Unclear takes get a listening prompt. The model never infers remaining breath.

PracticeTest covers generated tones, contrasting synthetic speech, timing, empty and noisy takes, daily plans, persistence and recall. PracticeScreenTest drives the actual activity. ReviewScreenTest injects a synthetic take at the capture boundary and renders PNGs in build/screens. This does not test the physical microphone or establish real-world accuracy.

Before public release, validate microphone permission denial, interruption by calls, Bluetooth route changes, duration limit, replay and deletion, offline model availability, external app return, picture-in-picture, widgets, OCR, TalkBack and large fonts on physical devices. Compare feedback to independent listener labels across languages, accents, microphone types and pitch ranges. Check transfer with a new explanation the next day. Verify distribution rights for third-party excerpts and replace local demonstration voices with commissioned recordings for public distribution.
