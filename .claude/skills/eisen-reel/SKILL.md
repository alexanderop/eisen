---
name: eisen-reel
description: Make a video about an Eisen feature for social media. Use for “make a video about X”, a feature Reel, a short Android demo or a follow-up edit. Produce a shareable vertical MP4 with real Android interactions, readable captions and optional local Qwen3 VoiceDesign narration. Skip for ordinary app development, QA recordings or video advice alone.
---

# Make an Eisen Reel

Deliver the finished video. Use the latest [Android Reel](../../../apps/landing/site/eisen.mp4) and its [caption timing](../../../apps/landing/site/eisen.vtt) as the style reference. Reuse the pacing, typography and visual language. Choose the story and opening to fit the requested feature.

## Find the moment worth sharing

- Read the current Android screen test and any relevant [feature recipe](../verify-eisen/features/). Use the requested build, including local changes when the request is about work in progress. Verify what actually happens and whether it's in the published APK before inviting people to try it.
- Show a result, a recognizable frustration or an unusual interaction in the first two seconds. Follow one short path from action to visible payoff. Let a viewer see the change before cutting. For example, open on a familiar meal with the wrong time, correct it in the diary and show the saved time after reopening. Skip the logo intro and unrelated features.
- Write like the builder showing a friend a small detail they love. Aim for roughly 20–30 seconds including the ending, shorter for a simple interaction. Let the recording and speech set the length. Leave time to read each phrase and see each tap. No rushing to fit a time limit.
- For a released feature, close on one action, “Try Eisen on Android.” The standard ending shows [the download page](https://alexanderop.github.io/eisen/android/). Verify the URL and button before using it. For unreleased work, finish on the result with a clear preview label instead. Only mention a link in bio if confirmed.

## Capture real footage

Run from the checkout containing the feature. Set a fresh episode slug and keep sources, script, timings, edit and checks together. These directories are ignored.

```sh
SKILL="$PWD/.claude/skills/eisen-reel"
DIR="$PWD/verify/showcase/$(date +%Y%m%d-%H%M%S)-food-time"
mkdir -p "$DIR"
```

Record the Kotlin app on a real Android device or emulator in portrait. Use representative fictional records and an isolated session. Protect existing data and keep private notifications, keyboard suggestions, credentials and personal information out of frame. Keep the device muted. Don't change app code to stage a shot.

In T3, follow the active device instructions. Select the device, open the app with its bound command and check recording help. Rehearse the controls before filming. Follow the host's fallback rules if capture fails. Capture clean movement and short holds before and after each action. Save the final state as a still for a longer hold. Reuse matching real footage when available. If essential footage is unavailable, identify the missing shot. Never invent UI or pass a mockup off as a recording.

Check the time base and actual event frames. Android screen recordings may have sparse timestamps during holds. If a quiet interval has no frame to cut on, normalize the whole source before cutting, e.g. `ffmpeg -n -i "$DIR/raw.mp4" -vf "tpad=stop_mode=clone:stop_duration=1.5,fps=30" -an -c:v libx264 -crf 12 "$DIR/clip.mp4"`. Review any tap marks against that file.

## Voice and captions

Default to the warm, conversational female Qwen3 VoiceDesign direction used in the Eisen videos. No music by default. Honor requests for captions only. Use the user's language. The bundled [narrator](scripts/narrate.py) is configured for English on Apple Silicon with uv, MPS and a cached Qwen3-TTS-12Hz-1.7B-VoiceDesign model. For other languages adapt the language, pronunciation and direction in an episode copy. Keep narration local.

Write the spoken copy to `lines.txt`, one sentence per line. Generate one continuous take for consistency. Listen for changes in timbre, lost words, hurried delivery and pronunciation of Eisen. Make another take with a new filename if needed. If local narration is unavailable, retain a captioned cut and disclose the limitation before substituting a voice.

```sh
uv run --offline "$SKILL/scripts/narrate.py" "$DIR/lines.txt" "$DIR/take.wav"
```

Time the captions to the actual voice. Preserve the take and put a final mix starting at video time zero in `mix.wav`. Allow quiet beats for the UI. When demonstrating a sound, mix in the exact recording from `apps/web/src/assets/voice/` at the matching event and leave a gap in speech. Caption the cue too. For a silent edit omit audio and make the captions tell the whole story.

Use short one- or two-line phrases in white with one meaningful word in lime. Keep them visually separate from app labels. Place them over quiet space opposite the action, typically near y=1150 or y=440 on a 1920-high frame. Keep the right rail and bottom clear. Move only when the focus changes. If a caption hides the gesture or result, reframe or move the caption.

## Render and deliver

Use [render.py](scripts/render.py) with Python 3, Pillow, macOS Avenir Next, ffmpeg and ffprobe. Save `edit.json` in the episode directory. This abbreviated example illustrates the format. Replace the timings, media and coordinates for each story.

```json
{
  "audio": "mix.wav",
  "shots": [
    {"seconds": 3, "clip": "clip.mp4", "cut": [1, 4],
     "focus": [540, 1060, 1], "taps": [[0.56, 774, 192]]},
    {"seconds": 6, "screens": [[0, "saved.png"]],
     "focus": [540, 1060, 1], "to": [495, 910, 1.12]}
  ],
  "captions": [
    [0, 2.8, 1160, "I put my food diary|first.", "first"],
    [3, 5.4, 1150, "Now I see my protein|at a glance.", "protein"],
    [6, 8.9, 1000, "Try Eisen on Android.", "Android"]
  ],
  "end_card": 3.5
}
```

- Paths are relative to the edit. Clip cuts use source seconds and stretch to the shot duration. Favor real speed. Screen cues use shot-relative seconds and a still or frame glob. Keep holds for the result, use actual footage for interactions.
- Focus and optional destination are source pixel center X, Y and zoom. Tap rings take shot-relative seconds and source X, Y. Crop out phone chrome without hiding important controls. Use subtle movement.
- Captions take absolute start, end, vertical center, text with an optional line break `|`, and exact emphasis text or an empty string. The renderer burns them in and writes an SRT. The optional end card occupies the final specified seconds of the edit, including its reveal. Allow about four seconds and keep speech and captions in sync. Omit it for a preview.

```sh
OUT="$DIR/Eisen-Food-Time.mp4"
python3 "$SKILL/scripts/render.py" "$DIR/edit.json" "$OUT"
ffprobe -v error -show_entries stream=codec_name,width,height,r_frame_rate,duration -of compact "$OUT"
ffmpeg -v error -i "$OUT" -vf "fps=1,scale=216:-2,tile=5x6:padding=4" "$DIR/review-%02d.png"
```

Use a descriptive fresh basename. The renderer checks the full decode, frame count and audio length. Review the contact sheets and motion around every tap, the first frame, final hold and captions at phone size. Check the mix with sound and comprehension muted. Confirm 1080×1920, 30 fps, H.264 and AAC when narrated. Correct problems and rerender to fresh files.

Deliver the MP4 and SRT with absolute links, duration, footage source and any limitations. Include a short suggested social caption. Preserve prior exports. If copying to Downloads, use a unique name and compare with `cmp`. Publishing to social media, changing the landing page or replacing a release requires a separate request.
