"""Cut Android recordings into a captioned Eisen Reel. See SKILL.md for the shot format."""

import json
import subprocess as sp
import sys
import tempfile
from functools import lru_cache
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

FPS = 30
W, H = 1080, 1920
LIME = "#C8F031"
FONT = "/System/Library/Fonts/Avenir Next.ttc"


def probe(path):
    data = sp.check_output(
        ["ffprobe", "-v", "error", "-show_streams", "-show_format", "-of", "json", str(path)]
    )
    return json.loads(data)


def frames(folder, shot, count):
    if "clip" in shot:
        yield from video_frames(folder / shot["clip"], *shot["cut"], count)
        return
    # Native screen tests can supply a series of frames and pauses between actions.
    changes = {}
    for when, pattern in shot["screens"]:
        paths = sorted(folder.glob(pattern))
        if not paths:
            raise FileNotFoundError(pattern)
        for offset, path in enumerate(paths):
            changes[round(when * FPS) + offset] = path
    if 0 not in changes or max(changes) >= count:
        raise ValueError("Screen sequence must start at zero and fit the shot")
    for i in range(count):
        if i in changes:
            with Image.open(changes[i]) as image:
                screen = image.convert("RGB")
        yield screen


def video_frames(path, start, end, count):
    info = probe(path)
    stream = next(s for s in info["streams"] if s["codec_type"] == "video")
    w, h = stream["width"], stream["height"]
    if not 0 <= start < end <= float(info["format"]["duration"]) + 0.05:
        raise ValueError(f"{path}: invalid cut {start}..{end}")
    # Decode variable-rate Android recordings by timestamp. Pad a quiet tail if needed.
    filters = f"trim=start={start}:end={end},setpts=(PTS-STARTPTS)*{count / FPS / (end - start)},tpad=stop_mode=clone:stop_duration=2,fps={FPS}"
    cmd = [
        "ffmpeg",
        "-v",
        "error",
        "-i",
        str(path),
        "-an",
        "-vf",
        filters,
        "-frames:v",
        str(count),
        "-f",
        "rawvideo",
        "-pix_fmt",
        "rgb24",
        "pipe:1",
    ]
    with sp.Popen(cmd, stdout=sp.PIPE) as proc:
        for _ in range(count):
            rgb = proc.stdout.read(w * h * 3)
            if len(rgb) != w * h * 3:
                raise ValueError(f"No frame at cut in {path}. Check the source timestamps.")
            yield Image.frombytes("RGB", (w, h), rgb)
        if proc.wait():
            raise ValueError(f"Decode failed for {path}")


@lru_cache(None)
def font(size, face=0):
    return ImageFont.truetype(FONT, size, index=face)


def ease(x):
    x = max(0, min(1, x))
    return x * x * (3 - 2 * x)


def timecode(t):
    seconds, ms = divmod(round(t * 1000), 1000)
    minutes, seconds = divmod(seconds, 60)
    hours, minutes = divmod(minutes, 60)
    return f"{hours:02}:{minutes:02}:{seconds:02},{ms:03}"


@lru_cache(None)
def overlay(tx, hi):
    lines = tx.split("|")
    sz = 76
    while max(font(sz, 8).getlength(x) for x in lines) > 817:
        sz -= 1
        if sz < 52:
            raise ValueError(f"Shorten caption: {tx}")
    f = font(sz, 8)
    block = Image.new("RGBA", (W, 240))
    d = ImageDraw.Draw(block)
    for k, line in enumerate(lines):
        x = round(509 - f.getlength(line) / 2)
        y = round(116 + (k - (len(lines) - 1) / 2) * sz * 1.11)
        d.text(
            (x, y), line, font=f, anchor="lm", fill="white", stroke_width=3, stroke_fill="#090a0d"
        )
        if hi and hi in line:
            d.text(
                (round(x + f.getlength(line.split(hi)[0])), y),
                hi,
                font=f,
                anchor="lm",
                fill=LIME,
                stroke_width=2,
                stroke_fill="#090a0d",
            )
    shadow = Image.new("RGBA", block.size)
    shadow.putalpha(block.getchannel("A").filter(ImageFilter.GaussianBlur(8)))
    shadow.alpha_composite(block, (0, -5))
    return shadow


@lru_cache(None)
def falloff(height, core, edge, power):
    m = Image.new("L", (1, height))
    m.putdata(
        [round(power * (1 - ease((abs(j - height / 2) - core) / edge))) for j in range(height)]
    )
    return m.resize((W, height))


def subtitle(img, t, captions):
    for a, b, y, tx, hi in captions:
        if not a <= t < b:
            continue
        tile = overlay(tx, hi)
        grow = 1 if a == 0 else ease((t - a + 0.067) / 0.205)
        end = ease((b - t + 0.012) / 0.10)
        offset = round(14 * (1 - grow))
        # Diffuse shadow across the detailed UI, never a hard caption panel.
        h = 460
        rect = (0, y - h // 2, W, y + h // 2)
        under = img.crop(rect)
        soft = (
            under.resize((112, 47), Image.Resampling.BILINEAR)
            .filter(ImageFilter.GaussianBlur(0.9))
            .resize(under.size, Image.Resampling.BILINEAR)
        )
        soft = Image.blend(soft, Image.new("RGB", under.size, "#050608"), 0.70)
        alpha = falloff(h, 64 if "|" in tx else 38, 147, 244)
        near = any((abs(a - ub) < 0.13 and uy == y) for ua, ub, uy, *_ in captions)
        following = any((abs(b - ua) < 0.13 and uy == y) for ua, ub, uy, *_ in captions)
        opacity = (1 if near else grow) * (1 if following else end)
        if opacity < 1:
            alpha = alpha.point(lambda x, factor=opacity: int(x * factor))
        img.paste(soft, rect, alpha)
        img.paste(
            tile,
            (0, y - 120 + offset),
            tile.getchannel("A").point(lambda i, factor=grow * end: round(i * factor)),
        )
        break


def tap(img, x, y, p):
    d = ImageDraw.Draw(img, "RGBA")
    r = 21 + 49 * ease(p)
    d.ellipse(
        (x - r, y - r, x + r, y + r),
        (205, 254, 70, round(75 * (1 - p))),
        (244, 255, 190, round(255 * (1 - p))),
        5,
    )


def endcard(img, t):
    k = ease(t / 0.66)
    if not k:
        return
    bg = img.resize((72, 128)).filter(ImageFilter.GaussianBlur(1.5)).resize(img.size)
    bg = Image.blend(bg, Image.new("RGB", img.size, "#080b0f"), 0.72)
    img.paste(Image.blend(img, bg, k))
    plate = Image.new("RGBA", img.size)
    d = ImageDraw.Draw(plate)
    # Eisen launcher vector, centered on its original 512-unit grid.
    p = ease((t - 0.07) / 0.48)
    y = 631 + round((1 - p) * 42)
    lime = (200, 240, 49, round(255 * p))
    d.rounded_rectangle((400, y - 13, 662, y + 13), 6, lime)
    for x, w, h in [(410, 32, 115), (457, 37, 177), (605, 37, 177), (652, 32, 115)]:
        d.rounded_rectangle((x - w // 2, y - h // 2, x + w // 2, y + h // 2), 10, lime)
    d.text(
        (531, y + 193),
        "EISEN",
        font=font(131, 8),
        fill=(250, 251, 248, round(p * 255)),
        anchor="mm",
    )
    a = round(ease((t - 0.98) / 0.45) * 255)
    d.text(
        (530, 1161),
        "alexanderop.github.io/eisen/android/",
        font=font(43),
        fill=(200, 240, 49, a),
        anchor="mm",
    )
    d.text(
        (530, 1234),
        "Tap “Download for Android”",
        font=font(43, 2),
        fill=(235, 239, 239, a),
        anchor="mm",
    )
    img.paste(plate, (0, 0), plate)


def compose(screen, shot, i, count):
    w, h = screen.size
    start = shot.get("focus", [w / 2, h / 2, 1])
    end = shot.get("to", start)
    progress = ease(i / (count - 1))
    cx, cy, zoom = [a + (b - a) * progress for a, b in zip(start, end)]
    if zoom < 1:
        raise ValueError("Zoom must be at least one")
    scale = max(W / w, H / h) * zoom
    left = min(max(cx - W / scale / 2, 0), w - W / scale)
    top = min(max(cy - H / scale / 2, 0), h - H / scale)
    frame = screen.resize(
        (W, H),
        Image.Resampling.BICUBIC,
        box=(left, top, min(w, left + W / scale), min(h, top + H / scale)),
    )
    for when, x, y in shot.get("taps", []):
        age = (i / FPS - when + 0.09) / 0.47
        if 0 <= age < 1:
            tap(frame, (x - left) * scale, (y - top) * scale, age)
    return frame


def render(edit, output):
    spec = json.loads(edit.read_text(encoding="utf-8"))
    srt = output.with_suffix(".srt")
    if output.suffix != ".mp4" or output.exists() or srt.exists():
        raise ValueError("Choose a fresh MP4 and SRT basename")
    counts = [round(shot["seconds"] * FPS) for shot in spec["shots"]]
    if not counts or min(counts) < 2:
        raise ValueError("Each shot needs at least two frames")
    duration = sum(counts) / FPS
    card = spec.get("end_card", 0)
    if card and not 2 <= card <= duration:
        raise ValueError("Reserve at least two seconds for the end card")
    captions = spec["captions"]
    if not captions:
        raise ValueError("Add timed captions")
    blocks = []
    previous = 0
    for n, (a, b, y, tx, hi) in enumerate(captions, 1):
        if not (previous <= a < b <= duration + 0.001 and 320 <= y <= 1330):
            raise ValueError(f"Check timing or placement of caption {n}")
        lines = tx.split("|")
        if len(lines) > 2 or not all(lines) or (hi and not any(hi in line for line in lines)):
            raise ValueError(f"Check lines and emphasis of caption {n}")
        overlay(tx, hi)
        blocks.append(f"{n}\n{timecode(a)} --> {timecode(b)}\n" + "\n".join(lines) + "\n\n")
        previous = b

    audio = ["-an"]
    if spec.get("audio"):
        track = edit.parent / spec["audio"]
        if float(probe(track)["format"]["duration"]) > duration + 0.005:
            raise ValueError("Extend the edit to include the full audio")
        audio = [
            "-i",
            str(track),
            "-map",
            "0:v",
            "-map",
            "1:a:0",
            "-af",
            "apad",
            "-t",
            f"{duration:.6f}",
            "-c:a",
            "aac",
            "-b:a",
            "192k",
        ]

    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        movie = Path(tmp) / "video.mp4"
        cmd = [
            "ffmpeg",
            "-v",
            "error",
            "-f",
            "rawvideo",
            "-pix_fmt",
            "rgb24",
            "-s",
            f"{W}x{H}",
            "-r",
            str(FPS),
            "-i",
            "pipe:0",
            *audio,
            "-c:v",
            "libx264",
            "-crf",
            "16",
            "-preset",
            "veryfast",
            "-pix_fmt",
            "yuv420p",
            "-movflags",
            "+faststart",
            str(movie),
        ]
        total = 0
        with sp.Popen(cmd, stdin=sp.PIPE) as encoder:
            with encoder.stdin:
                for shot, count in zip(spec["shots"], counts):
                    for i, screen in enumerate(frames(edit.parent, shot, count)):
                        frame = compose(screen, shot, i, count)
                        t = total / FPS
                        if card and t >= duration - card:
                            endcard(frame, t - (duration - card))
                        subtitle(frame, t, captions)
                        encoder.stdin.write(frame.tobytes())
                        total += 1
            if encoder.wait():
                raise RuntimeError("Encoding failed")
        sp.run(
            ["ffmpeg", "-v", "error", "-xerror", "-i", str(movie), "-f", "null", "-"], check=True
        )
        streams = probe(movie)["streams"]
        video = next(s for s in streams if s["codec_type"] == "video")
        if int(video["nb_frames"]) != sum(counts) or (
            spec.get("audio") and not any(s["codec_type"] == "audio" for s in streams)
        ):
            raise RuntimeError("Unexpected frame count or missing audio")
        srt.write_text("".join(blocks), encoding="utf-8")
        movie.replace(output)
    print(f"{output} and {srt}  {duration:.2f}s  {total} frames")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit("Usage: render.py edit.json output.mp4")
    render(Path(sys.argv[1]), Path(sys.argv[2]))
