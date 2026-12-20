#!/usr/bin/env python3
"""Make the app's bundled voice clips (S-022) with a local VOICEVOX engine.

Reads tools/voice_texts.json (every kana and word the app says; VoiceClipsTest writes it), asks
the engine for each one, checks the reading, trims the silence, evens the loudness and saves small
Opus files in app/src/main/assets/voice/<voice>/ with an index.json (text -> file) for VoiceClips.kt.

There is one folder per voice the learner can pick (S-030), listed in VOICES below and in
VoiceChoice (VoiceClips.kt); VoiceClipsTest checks every voice has every text. The reading check,
OVERRIDES and devoiced vowels apply to every voice the same way.

  # start the engine (installed under /data/android-dev/voicevox, see the S-022 notes):
  /data/android-dev/voicevox/linux-cpu-x64/run --host 127.0.0.1 --port 50021 &
  tools/make_voice_clips.py --voice ryusei        # or sora, takehiro; --all for every voice

Clips are named by a hash of the text, so re-running only makes clips for new texts. After
changing how clips are made, remake the ones affected with --only (VOICEVOX's output isn't
byte-for-byte repeatable, so --force changes every file):

  tools/make_voice_clips.py --all --only "おはよう ございます" です

Devoiced vowels: in です, ます, ひと, した… Japanese drops or whispers the u/i. VOICEVOX marks
those (vowel "U"/"I") only when given the text as written; read as katakana it says them in full.
Some phrase clips were made from katakana before the script learned to read them as written, and
ended "-masu" with a full u (S-022, 2026-12-17). --list-devoiced prints every text with one.
Needs ffmpeg with libopus.
"""
import argparse
import hashlib
import json
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEXTS = ROOT / "tools" / "voice_texts.json"
VOICE_DIR = ROOT / "app" / "src" / "main" / "assets" / "voice"

# Voice folder -> (VOICEVOX style id from GET /speakers, speed). Each voice's terms (GET /speaker_info,
# "policy") allow commercial and non-commercial use with the credit "VOICEVOX:<name>" (S-030 has the
# quotes). Speeds are a little slower than normal for learners; 九州そら speaks about a third slower
# than 青山龍星 by herself, so she keeps her own pace and the two come out about as fast.
VOICES = {
    "ryusei": (13, 0.9),    # 青山龍星 ノーマル: a calm man's voice, the default
    "sora": (16, 1.0),      # 九州そら ノーマル: a clear adult woman's voice
    "takehiro": (39, 0.9),  # 玄野武宏 喜び: a lively, upbeat young man's voice
}


def to_katakana(s: str) -> str:
    return "".join(chr(ord(c) + 0x60) if "ぁ" <= c <= "ゖ" else c for c in s)


def post(engine: str, path: str, params: dict, body: bytes | None = None) -> bytes:
    url = f"{engine}{path}?{urllib.parse.urlencode(params)}"
    req = urllib.request.Request(url, data=body if body is not None else b"", method="POST",
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def same_sound(kata: str) -> str:
    """ヂ/ジ, ヅ/ズ and ヲ/オ sound the same, so either reading is right."""
    return kata.replace("ヂ", "ジ").replace("ヅ", "ズ").replace("ヲ", "オ")


O_SOUNDS = set("オコソトノホモヨロヲゴゾドボポョ")
E_SOUNDS = set("エケセテネヘメレゲゼデベペ")


def long_vowels(kata: str) -> str:
    """おう and えい are said as a long お and え (さよう → sayō), so ウ after an o-sound reads as オ
    and イ after an e-sound as エ."""
    out = []
    for c in kata:
        prev = out[-1] if out else ""
        out.append("オ" if c == "ウ" and prev in O_SOUNDS else "エ" if c == "イ" and prev in E_SOUNDS else c)
    return "".join(out)


def particles(kata: str) -> str:
    return kata.replace("ハ", "ワ").replace("ヘ", "エ")


def reading(query: dict) -> str:
    """The katakana the engine is going to say, mora by mora."""
    return "".join(m["text"] for p in query["accent_phrases"] for m in p["moras"])


# Words where VOICEVOX's own timing or pitch sounds wrong, fixed by hand (S-022). "accent": the
# mora the pitch falls after (1-based); "vowel_lengths": seconds per mora, before --speed.
OVERRIDES = {
    # VOICEVOX gave 0.05 s, 0.41 s, 0.33 s: a stretched second い with a dip before え that the
    # owner heard as a robotic pause (2026-12-17). Even lengths and the standard low-high-low pitch.
    "いいえ": {"accent": 2, "vowel_lengths": [0.12, 0.14, 0.22]},
    # えい is a long e in normal speech (S-016 teaches it), but VOICEVOX says "e-i": make the イ an e.
    "えいが": {"vowels": {1: "e"}},
    "せんせい": {"vowels": {3: "e"}},
}


def apply_override(engine: str, speaker: int, text: str, q: dict) -> None:
    fix = OVERRIDES.get(text)
    if not fix:
        return
    if "accent" in fix:
        q["accent_phrases"][0]["accent"] = fix["accent"]
        q["accent_phrases"] = json.loads(post(engine, "/mora_data", {"speaker": speaker}, json.dumps(q["accent_phrases"]).encode()))
    moras = [m for p in q["accent_phrases"] for m in p["moras"]]
    for m, length in zip(moras, fix.get("vowel_lengths", []), strict=False):
        m["vowel_length"] = length
    for i, vowel in fix.get("vowels", {}).items():
        moras[i]["vowel"] = vowel


def query_for(engine: str, speaker: int, text: str) -> tuple[dict, str]:
    """An audio query that says exactly the kana written. Kanji-free text can be read differently
    from how it's written (は as a particle "wa", for one); if so, ask again with the katakana,
    which is read literally."""
    q = json.loads(post(engine, "/audio_query", {"text": text, "speaker": speaker}))
    want = same_sound(to_katakana(text)).replace(" ", "")
    got = same_sound(reading(q))
    if got == want:
        return q, "as written"
    # A long vowel is the same sound written two ways (こう → コオ, せい → セエ), right at any length.
    if long_vowels(got) == long_vowels(want):
        return q, "as written"
    # In a word or phrase, は and へ are often particles said "wa" and "e" (こんにちは), which is right.
    if len(text) > 2 and long_vowels(particles(got)) == long_vowels(particles(want)):
        return q, "as written"
    q = json.loads(post(engine, "/audio_query", {"text": to_katakana(text), "speaker": speaker}))
    got2 = same_sound(reading(q))
    if got2 != want:
        raise SystemExit(f"{text}: engine reads {reading(q)!r}, expected {want!r}")
    return q, f"katakana (as written it read {got})"


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--engine", default="http://127.0.0.1:50021")
    ap.add_argument("--voice", choices=sorted(VOICES), default="ryusei", help="which voice folder to make")
    ap.add_argument("--all", action="store_true", help="every voice in VOICES, one after another")
    ap.add_argument("--speaker", type=int, help="VOICEVOX style id, instead of the voice's own (see GET /speakers)")
    ap.add_argument("--speed", type=float, help="instead of the voice's own speed (1.0 = the engine's normal)")
    ap.add_argument("--bitrate", default="32k")
    ap.add_argument("--force", action="store_true", help="remake clips that already exist")
    ap.add_argument("--only", nargs="+", default=[], metavar="TEXT", help="remake just these texts")
    ap.add_argument("--list-devoiced", action="store_true", help="print the texts with a devoiced vowel and stop")
    args = ap.parse_args()

    texts = json.loads(TEXTS.read_text())
    if unknown := [t for t in args.only if t not in texts]:
        raise SystemExit(f"not in {TEXTS.name}: {unknown}")
    for voice in sorted(VOICES) if args.all else [args.voice]:
        speaker, speed = VOICES[voice]
        if not args.all:
            speaker = args.speaker if args.speaker is not None else speaker
            speed = args.speed if args.speed is not None else speed
        print(f"== {voice} (style {speaker}, speed {speed})", file=sys.stderr)
        make_voice(args, texts, VOICE_DIR / voice, speaker, speed)


def make_voice(args, texts: list[str], out: Path, speaker: int, speed: float) -> None:
    if args.list_devoiced:
        for text in texts:
            q, _ = query_for(args.engine, speaker, text)
            if any(m["vowel"] in "AIUEO" for p in q["accent_phrases"] for m in p["moras"]):
                print(text)
        return
    out.mkdir(parents=True, exist_ok=True)
    index, notes = {}, []
    for text in texts:
        name = hashlib.sha1(text.encode()).hexdigest()[:10] + ".ogg"
        index[text] = name
        if (out / name).exists() and not args.force and text not in args.only:
            continue
        q, how = query_for(args.engine, speaker, text)
        if how != "as written":
            notes.append(f"{text}: {how}")
        apply_override(args.engine, speaker, text, q)
        q["speedScale"] = speed
        q["prePhonemeLength"] = 0.05
        q["postPhonemeLength"] = 0.1
        wav = post(args.engine, "/synthesis", {"speaker": speaker}, json.dumps(q).encode())
        with tempfile.NamedTemporaryFile(suffix=".wav") as tmp:
            tmp.write(wav)
            tmp.flush()
            subprocess.run([
                "ffmpeg", "-loglevel", "error", "-y", "-i", tmp.name,
                # trim silence at both ends, then even the loudness so every clip plays at one level
                # trim the silence; even out the energy within the clip so a breathy or quiet vowel
                # (九州そら reduces い/う and vowels after a nasal, so a lone み sounded like "i" and
                # む like "mu-", S-022) stays as loud as the consonant; then even the loudness across clips.
                # The LEADING trim is -70 dB, not -50 dB: a plosive/affricate onset is a silent stop
                # closure (~-85 dB) then a quiet burst (~-65..-55 dB). At -50 dB the trim ate the burst,
                # so つ (ts) lost its onset and sounded like す (s); -70 keeps the burst (S-022,
                # verified by phoneme recognition, tools/listen_check.py). Trailing stays -50 dB (a word
                # ends on a vowel, so there's no quiet onset to protect).
                "-af", "silenceremove=start_periods=1:start_threshold=-70dB,areverse,"
                       "silenceremove=start_periods=1:start_threshold=-50dB,areverse,"
                       "apad=pad_dur=0.08,"
                       "acompressor=threshold=-24dB:ratio=4:attack=5:release=60:makeup=4,"
                       "loudnorm=I=-18:TP=-2:LRA=7",
                "-ac", "1", "-ar", "24000", "-c:a", "libopus", "-b:a", args.bitrate,
                "-application", "voip", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(out / name),
            ], check=True)
        print(f"{text} -> {name}", file=sys.stderr)

    # Clips no longer listed are removed so the APK only carries what the app says.
    for old in out.glob("*.ogg"):
        if old.name not in index.values():
            old.unlink()
    (out / "index.json").write_text(json.dumps(index, ensure_ascii=False, indent=0) + "\n")
    total = sum(f.stat().st_size for f in out.glob("*.ogg"))
    print(f"{out.name}: {len(index)} clips, {total / 1024:.0f} KB", file=sys.stderr)
    for n in notes:
        print("note:", n, file=sys.stderr)


if __name__ == "__main__":
    main()
