#!/usr/bin/env python3
"""Check the bundled voice clips actually say the whole sound (S-022).

A single kana must be heard in full. 九州そら (the "sora" voice) renders い/う and vowels
after a nasal more quietly than the men's voices, so before the compressor in make_voice_clips.py
a lone み sounded like "i" and む like "mu-" (the vowel faded out). This guards against that coming
back, for every voice and on every kana, so a bad regeneration fails the build instead of shipping.

For each clip it measures the *voiced length*: how long the sound stays within 18 dB of the clip's
own peak (its loud core, the vowel). Every clip must clear an absolute floor. The cross-voice ratio
check (a voice far shorter than its peers has swallowed the vowel) only runs with RATIO_MIN_VOICES
or more voices — it needs a peer group to find an outlier, and two voices that simply pace an
isolated kana differently (Azure's Nanami and Masaru do, S-035) are not an outlier.

S-035 moved the clips to Azure's native ja-JP voices, which say each sound in full, so the floors
are the main guard here (against gross truncation from the ffmpeg trim) and the KANA floor sits at
the same 80 ms as any clip — a native short vowel is complete at ~90 ms. The real "does it say the
RIGHT sound" check for a native engine is the ASR tool, tools/listen_check.py, not energy.

Needs ffmpeg (to decode Opus). Run it over app/src/main/assets/voice; exits non-zero on any failure.
Used by VoiceClipsTest/CI and after make_voice_clips.py.
"""
import argparse
import json
import math
import statistics
import struct
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
VOICE_DIR = ROOT / "app" / "src" / "main" / "assets" / "voice"

WINDOW_MS = 10          # resolution of the loudness envelope
PEAK_DROP_DB = 18.0     # "voiced" = within this of the clip's peak
FLOOR_MS = 80           # every clip must have at least this much voiced sound
KANA_FLOOR_MS = 80      # a single kana (one mora) should have at least this much vowel
MIN_RATIO = 0.5         # a kana's voiced length, per voice, vs the typical voice's for that kana
RATIO_MIN_VOICES = 3    # the cross-voice ratio only means something with a peer group to compare to


def voiced_ms(path: Path) -> int:
    """Milliseconds the clip stays within PEAK_DROP_DB of its peak (its loud, voiced core)."""
    pcm = subprocess.run(
        ["ffmpeg", "-v", "error", "-i", str(path), "-ac", "1", "-ar", "24000", "-f", "s16le", "-"],
        capture_output=True, check=True).stdout
    n = len(pcm) // 2
    samples = struct.unpack(f"<{n}h", pcm[: n * 2])
    win = 24000 * WINDOW_MS // 1000
    env = []
    for i in range(0, len(samples), win):
        chunk = samples[i : i + win]
        if not chunk:
            break
        rms = math.sqrt(sum(x * x for x in chunk) / len(chunk))
        env.append(20 * math.log10(rms / 32768) if rms > 0 else -99.0)
    if not env:
        return 0
    peak = max(env)
    return sum(1 for db in env if db >= peak - PEAK_DROP_DB) * WINDOW_MS


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--voice-dir", type=Path, default=VOICE_DIR)
    ap.add_argument("--quiet", action="store_true", help="only print failures")
    args = ap.parse_args()

    voices = sorted(p.name for p in args.voice_dir.iterdir() if (p / "index.json").exists())
    if not voices:
        sys.exit(f"no voice folders with an index.json under {args.voice_dir}")
    index = {v: json.loads((args.voice_dir / v / "index.json").read_text()) for v in voices}
    texts = sorted(set.union(*(set(index[v]) for v in voices)))

    failures = []
    # measure every clip once
    length = {v: {} for v in voices}
    for v in voices:
        for text, name in index[v].items():
            length[v][text] = voiced_ms(args.voice_dir / v / name)

    for text in texts:
        here = {v: length[v][text] for v in voices if text in index[v]}
        floor = KANA_FLOOR_MS if len(text) == 1 else FLOOR_MS
        for v, ms in here.items():
            if ms < floor:
                failures.append(f"{v}/{text!r}: {ms} ms voiced, below the {floor} ms floor")
        if len(text) == 1 and len(here) >= RATIO_MIN_VOICES:   # need a peer group to spot an outlier
            typical = statistics.median(here.values())
            for v, ms in here.items():
                if typical and ms < MIN_RATIO * typical:
                    failures.append(
                        f"{v}/{text!r}: {ms} ms voiced, under {MIN_RATIO:.0%} of the typical voice "
                        f"({typical:.0f} ms) — the vowel is being swallowed")

    if not args.quiet:
        for v in voices:
            kana = [length[v][t] for t in index[v] if len(t) == 1]
            print(f"{v}: {len(index[v])} clips; single-kana voiced length "
                  f"min {min(kana)} ms, median {sorted(kana)[len(kana)//2]} ms", file=sys.stderr)
    if failures:
        print(f"\n{len(failures)} clip(s) failed:", file=sys.stderr)
        for f in failures:
            print("  -", f, file=sys.stderr)
        sys.exit(1)
    print(f"OK: {sum(len(index[v]) for v in voices)} clips across {len(voices)} voices sound full.", file=sys.stderr)


if __name__ == "__main__":
    main()
