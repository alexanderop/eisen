# /// script
# requires-python = ">=3.12,<3.13"
# dependencies = ["qwen-tts==0.1.1", "soundfile", "torch==2.16.0"]
# ///
"""Generate a single continuous take using the Food Icons VoiceDesign direction."""

import argparse
import os
from pathlib import Path

os.environ["HF_HUB_OFFLINE"] = "1"

MODEL = "Qwen/Qwen3-TTS-12Hz-1.7B-VoiceDesign"
DIRECTION = (
    "A woman in her early thirties with a warm, clear, mid-register voice. "
    "Contemporary American English. A relaxed developer explaining a small detail "
    "she loves in her app to a friend. Playfully amused by the first line. "
    "Conversational, warm, with a gentle smile. Unhurried, natural emphasis, crisp diction. "
    "Brief, distinct pauses between sentences. Clean close mic studio sound."
)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("script", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    text = " ".join(args.script.read_text(encoding="utf-8").split())
    if not text or args.output.suffix.lower() != ".wav" or args.output.exists():
        parser.error("Provide a nonempty script and a new WAV path")

    cache = Path(os.environ.get("HF_HOME", Path.home() / ".cache/huggingface"))
    hub = Path(os.environ.get("HF_HUB_CACHE", cache / "hub"))
    repo = hub / ("models--" + MODEL.replace("/", "--"))
    revision = repo / "refs/main"
    if not revision.is_file():
        parser.error(f"Missing local model cache at {repo}")
    snapshot = repo / "snapshots" / revision.read_text().strip()
    if not (snapshot / "model.safetensors").is_file():
        parser.error(f"Missing model weights at {snapshot}")

    import soundfile as sf
    import torch
    from qwen_tts import Qwen3TTSModel

    model = Qwen3TTSModel.from_pretrained(
        str(snapshot), device_map="mps", dtype=torch.float16, attn_implementation="eager"
    )
    torch.manual_seed(42)
    waves, rate = model.generate_voice_design(
        text=text.replace("Eisen", "Eye-zen"),
        language="English",
        instruct=DIRECTION,
        max_new_tokens=max(680, 10 * len(text.split())),
    )
    sf.write(args.output, waves[0], rate)
    print(f"{args.output}  {len(waves[0]) / rate:.2f} seconds")


if __name__ == "__main__":
    main()
