#!/usr/bin/env python3
"""Listen to the bundled voice clips with speech AI, to catch a clip that says the WRONG sound.

check_voice_clips.py only measures energy/length, so it can't tell つ from す: both can be "full"
yet sound alike. This tool actually transcribes the audio, so a wrong or missing sound shows up.

It found the つ/す bug (S-022, 2026-12-18): our ffmpeg trim removed the quiet plosive/affricate
burst, so つ (ts) lost its onset and sounded like す (s). The fix was the -70 dB leading trim in
make_voice_clips.py; this tool verifies onsets survive.

Models (run locally, nothing leaves the machine) live in a venv on /data (the main drive is small):

    uv venv --python 3.12 /data/android-dev/asr-venv
    UV_CACHE_DIR=/data/android-dev/uv-cache \
      uv pip install --python /data/android-dev/asr-venv/bin/python \
      faster-whisper torch transformers soundfile --index-url https://download.pytorch.org/whl/cpu \
      --extra-index-url https://pypi.org/simple
    export HF_HOME=/data/android-dev/hf-cache          # model cache on /data

Run it with that venv's python, from the repo root:

    /data/android-dev/asr-venv/bin/python tools/listen_check.py --voice ryusei --kana た ち つ す か
    /data/android-dev/asr-venv/bin/python tools/listen_check.py --voice ryusei --onset   # flag stop/affricate kana that lost their onset
    /data/android-dev/asr-venv/bin/python tools/listen_check.py --voice ryusei --whisper --kana すし つき   # words, second opinion

Two models, by design:
- PHONEME (wav2vec2 IPA, facebook/wav2vec2-lv-60-espeak-cv-ft): transcribes to IPA phonemes, so a
  lost consonant onset is visible (た -> [ɑ] not [t ɑ]). Best signal here. It is European-trained,
  so it is shaky on the Japanese /ɯ/ and renders つ's /ts/ before /ɯ/ poorly — so --onset also uses
  a DSP onset metric (a stop/affricate clip should START quieter than its peak: a closure/burst ramp,
  not full energy from sample 0, which is what the broken clips had).
- WHISPER (faster-whisper): a second opinion. Good on whole words, noisy on a single isolated kana.

This is a developer tool, not a CI step (the models are big). The CI guard for this bug class is the
onset metric baked into check_voice_clips.py.
"""
import argparse
import json
import math
import subprocess
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
VOICE_DIR = ROOT / "app" / "src" / "main" / "assets" / "voice"
TABLE = json.loads((ROOT / "tools" / "kana_table.json").read_text(encoding="utf-8"))

# Romaji onsets that are a stop or affricate: a quiet closure/burst the trim can eat.
STOP_AFFRICATE = ("k", "g", "t", "d", "p", "b", "ch", "ts", "j")
# IPA symbols that count as "a stop/affricate was heard" (this model writes k as th/kh/x, ch as tɕ/ts).
ONSET_IPA = ("t", "d", "k", "ɡ", "g", "p", "b", "x", "ts", "tɕ", "dʑ", "c")


def romaji_of(kana: str) -> str | None:
    for item in TABLE:  # kana_table.json is a flat list of {char, romaji, ...}
        if item["char"] == kana:
            return item["romaji"]
    return None


def to_wav(ogg: Path, rate: int = 16000) -> str:
    out = str(ogg) + f".{rate}.wav"
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(ogg), "-ac", "1", "-ar", str(rate), out],
                   check=True)
    return out


def samples(wav_path: str):
    w = wave.open(wav_path)
    n = w.getnframes()
    import struct
    data = w.readframes(n)
    w.close()
    return struct.unpack(f"<{n}h", data[: n * 2])


def onset_gap_db(wav_path: str, head_ms: int = 15) -> float:
    """Peak dB minus the first head_ms's dB. A stop/affricate should be well above 0 (quiet onset);
    a clip whose onset was trimmed starts near its peak, so this is small."""
    s = samples(wav_path)
    if not s:
        return 0.0
    def db(chunk):
        if not chunk:
            return -99.0
        r = math.sqrt(sum(x * x for x in chunk) / len(chunk))
        return 20 * math.log10(r / 32768) if r > 0 else -99.0
    head = int(16000 * head_ms / 1000)
    peak = max(db(s[i:i + 160]) for i in range(0, len(s), 160))
    return round(peak - db(s[:head]), 1)


def main() -> int:
    ap = argparse.ArgumentParser(description="Listen to voice clips with speech AI.")
    ap.add_argument("--voice", default="ryusei", help="voice folder under assets/voice/")
    ap.add_argument("--kana", nargs="*", help="specific texts to check (default: every single kana)")
    ap.add_argument("--onset", action="store_true", help="only stop/affricate kana; flag lost onsets")
    ap.add_argument("--whisper", action="store_true", help="also show faster-whisper's transcription")
    args = ap.parse_args()

    idx = json.loads((VOICE_DIR / args.voice / "index.json").read_text(encoding="utf-8"))
    if args.kana:
        texts = args.kana
    else:
        texts = [k for k in idx if len(k) == 1 and "\u3040" <= k <= "\u30ff"]
        if args.onset:
            texts = [k for k in texts if (romaji_of(k) or "").startswith(STOP_AFFRICATE)]

    import torch
    from transformers import Wav2Vec2ForCTC, Wav2Vec2Processor
    m = "facebook/wav2vec2-lv-60-espeak-cv-ft"
    proc = Wav2Vec2Processor.from_pretrained(m)
    mdl = Wav2Vec2ForCTC.from_pretrained(m)
    mdl.eval()
    import soundfile as sf

    def phonemes(wav_path: str) -> str:
        audio, _ = sf.read(wav_path)
        iv = proc(audio.astype("float32"), sampling_rate=16000, return_tensors="pt").input_values
        with torch.no_grad():
            logits = mdl(iv).logits
        return proc.batch_decode(torch.argmax(logits, dim=-1))[0]

    whisper = None
    if args.whisper:
        from faster_whisper import WhisperModel
        whisper = WhisperModel("small", device="cpu", compute_type="int8",
                               download_root="/data/android-dev/hf-cache")

    import numpy as np
    flagged = []
    for t in texts:
        f = idx.get(t)
        if not f:
            print(f"  {t}: NO CLIP")
            continue
        wav = to_wav(VOICE_DIR / args.voice / f)
        ph = phonemes(wav)
        line = f"  {t}  ({romaji_of(t) or '?'})  phonemes:[{ph}]"
        if args.onset:
            gap = onset_gap_db(wav)
            heard_onset = any(c in ph.split()[:1] for c in ONSET_IPA) if ph else False
            # flag if the onset looks trimmed (starts near peak) AND no stop/affricate phoneme at the start
            bad = gap < 8.0 and not heard_onset
            line += f"  onset_gap={gap}dB{'  <-- LOST ONSET?' if bad else ''}"
            if bad:
                flagged.append(t)
        if whisper:
            audio = np.array(samples(wav), dtype=np.float32) / 32768.0
            segs, _ = whisper.transcribe(audio, language="ja", beam_size=5)
            line += f"  whisper:{''.join(s.text for s in segs).strip()!r}"
        print(line)

    if args.onset:
        print(f"\n{len(flagged)} possible lost onsets: {' '.join(flagged) if flagged else '(none)'}")
        print("(heuristic — confirm by ear; the phoneme model is weak on つ/づ before ɯ)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
