# What would make a lifter try Eisen?

Reviewed on 20 December 2026 against Android and the existing landing page at `64c6d2a`. The [working page](../../apps/landing/site/index.html) is the implementation. No app or PWA changes. The example day comes from a staged Android recording.

A visitor has seen a clip on Instagram. Can they tell what Eisen replaces, see a reason to try it, check compatibility and get the file without browsing a repository? The main hypothesis is that understanding the app and trusting the download both matter. This review measured neither conversion nor installs.

## What other pages show

- [GymStreak](https://www.gymstreak.com/nutrition) pairs the food and workout pitch with a screen showing remaining calories and macros. Start with the two tasks a visitor can do together.
- [Hevy](https://www.hevyapp.com/) puts devices and store ratings high on the page. Eisen has real Android screens, a playable timer cue and a public repository. Use evidence visitors can check.
- [Strong](https://www.strong.app/) repeats the download invitation after showing the product. Keep a direct path from the video and the end of the feature tour.
- [Obtainium](https://obtainium.imranr.dev/) makes the GitHub origin explicit and publishes signing information. Eisen links the signed release with its file checksum. A checksum can confirm file integrity against the release. It cannot establish that an app is safe.

These are design observations. None establishes that a particular element increases conversion.

## Decisions and checks

| Previously | Likely friction | Change and test |
| --- | --- | --- |
| A generic fitness slogan and a populated Today screen | Visitors miss that one app covers both tasks | Keep Today. Name both tasks, show the set, diary and progress cards and let someone play the actual rest cue. Ask what they could stop using. |
| A video that ended by sending people to Releases | More navigation before download | Use the matching page ending and offer a direct APK link in the player. Check close, Escape, reduced motion and the plain video link with scripts disabled. [Defer video loading](https://web.dev/articles/lazy-loading-video) until requested. |
| Browser help only below the fold | An embedded browser may block the file | Show copy and external-browser help before the button for recognized Instagram and Facebook user agents. Simulate clipboard failure. iPhone visitors can share the page. Real WebViews still need testing. |
| Absolutely positioned compatibility text | Enlarged text can overlap the actions | Keep requirements in document flow. Check [320 CSS pixel reflow](https://www.w3.org/WAI/WCAG22/Understanding/reflow.html) with the root font doubled. |
| A bare APK link | People may be unfamiliar with direct installs | State size, file source, Android version and update procedure. Link the release, explain [Android installation permissions](https://developer.android.com/distribute/marketing-tools/alternative-distribution) and [the risks of unknown sources](https://support.google.com/android/answer/9457058?hl=en). Offer a scannable page link on desktop. |

Checked Android requirements against [Gradle](../../apps/android/app/build.gradle.kts), local persistence and online lookups against the [manifest](../../apps/android/app/src/main/AndroidManifest.xml) and the [food model](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/app/elm/FoodModel.kt). The APK size is approximate. Recheck it and the minimum version when distribution changes.

## Reproduce

With Chrome and Playwright Core on the Node module path, run `node apps/landing/check.cjs` from the repository root. Pass the public page URL to check the deployment. The test intercepts the download click. Separately verify an actual browser download against the digest on the [current release](https://github.com/alexanderop/eisen/releases/tag/android-latest).

Local browser checks covered 320, 390, 550, 831, 1024 and 1440 px, 200% root text at 320 px, playback, keyboard dismissal, copy success and denial, no JavaScript and simulated mobile user agents. The QR image decoded to the public page URL. The Android regression suite passed on the reviewed base. No real Instagram session or human usability study was performed.

## Test with people

1. Show the top of the page for five seconds. Hide it. Ask what the app does, what it costs and which devices it works on.
2. Ask someone on an eligible Android phone to decide whether to try it from an Instagram link. Before they tap, ask what they expect to happen. Record where they hesitate, stop or need help. Respect a decision to stop at a warning.
3. Ask them to find the page again from a laptop, then explain how they would update without losing their log.

Count successful first opens among consenting participants with compatible phones. Keep download attempts, completed downloads and first opens separate. GitHub counts include repeat and verification downloads, can reset on replacement and cannot attribute an install to this page. No tracking was added.
