#!/usr/bin/env python3
"""Make the app's bundled voice clips (S-035) with Microsoft Azure's native Japanese neural voices.

Reads tools/voice_texts.json (every kana and word the app says; VoiceClipsTest writes it), asks
Azure's Text-to-Speech for each one, trims the silence, evens the loudness and saves small Opus
files in app/src/main/assets/voice/<voice>/ with an index.json (text -> file) for VoiceClips.kt.

There is one folder per voice the learner can pick (S-030/S-035), listed in VOICES below and in
VoiceChoice (VoiceClips.kt); VoiceClipsTest checks every voice has every text.

Why Azure (S-035): the earlier engines (VOICEVOX, then ElevenLabs) are not built around Japanese,
so an isolated つ (a /ts/ affricate) collapsed to a grunt and り could sound like に. Azure's
ja-JP neural voices are native, so those sounds come out right with no per-sound patching — the
old reading-check, pitch overrides and per-row compressor attack are gone. The clips are clean
studio audio; we only trim the silence and even the loudness so every clip plays at one level.

Credentials (never committed) live on the dev box:
  /data/android-dev/keys/azure-speech.key       the Speech resource KEY
  /data/android-dev/keys/azure-speech.region    e.g. eastus

  tools/make_voice_clips.py --voice nanami        # or masaru; --all for every voice
  tools/make_voice_clips.py --all --only です ます # remake just these texts in every voice

Clips are named by a readable romaji slug of the text (ri.ogg, sukidesu.ogg), not a hash, so the
repo shows what each file is; the app never parses the name (it looks clips up by text in
index.json). Re-running only makes clips that don't exist yet; --force remakes them all.

Azure's free F0 tier is rate-limited, so requests are paced and retried on HTTP 429. Needs ffmpeg
with libopus.
"""
import argparse
import hashlib
import json
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEXTS = ROOT / "tools" / "voice_texts.json"
VOICE_DIR = ROOT / "app" / "src" / "main" / "assets" / "voice"
KEY_FILE = Path("/data/android-dev/keys/azure-speech.key")
REGION_FILE = Path("/data/android-dev/keys/azure-speech.region")

# Voice folder -> Azure ja-JP voice short name (GET .../voices/list). Both are Azure's newest
# "DragonHD" tier. nanami (a clear woman's voice) is the default; masaru is a warm man's voice.
# The owner chose this pair from a taster (S-035, 2026-12-21).
VOICES = {
    "nanami": "ja-JP-Nanami:DragonHDLatestNeural",
    "masaru": "ja-JP-Masaru:DragonHDLatestNeural",
}


def to_hiragana(s: str) -> str:
    return "".join(chr(ord(c) - 0x60) if "ァ" <= c <= "ヶ" else c for c in s)


# Hepburn-ish romaji for every hiragana mora, so a clip is named ri.ogg / sukidesu.ogg rather than a
# hash (easier to see what a file is in the repo). The app never parses the name — it looks clips up
# by text in index.json — so this only has to be readable and unique, not perfect Hepburn.
ROMAJI = {
    "きゃ": "kya", "きゅ": "kyu", "きょ": "kyo", "しゃ": "sha", "しゅ": "shu", "しょ": "sho",
    "ちゃ": "cha", "ちゅ": "chu", "ちょ": "cho", "にゃ": "nya", "にゅ": "nyu", "にょ": "nyo",
    "ひゃ": "hya", "ひゅ": "hyu", "ひょ": "hyo", "みゃ": "mya", "みゅ": "myu", "みょ": "myo",
    "りゃ": "rya", "りゅ": "ryu", "りょ": "ryo", "ぎゃ": "gya", "ぎゅ": "gyu", "ぎょ": "gyo",
    "じゃ": "ja", "じゅ": "ju", "じょ": "jo", "びゃ": "bya", "びゅ": "byu", "びょ": "byo",
    "ぴゃ": "pya", "ぴゅ": "pyu", "ぴょ": "pyo",
    "あ": "a", "い": "i", "う": "u", "え": "e", "お": "o",
    "か": "ka", "き": "ki", "く": "ku", "け": "ke", "こ": "ko",
    "が": "ga", "ぎ": "gi", "ぐ": "gu", "げ": "ge", "ご": "go",
    "さ": "sa", "し": "shi", "す": "su", "せ": "se", "そ": "so",
    "ざ": "za", "じ": "ji", "ず": "zu", "ぜ": "ze", "ぞ": "zo",
    "た": "ta", "ち": "chi", "つ": "tsu", "て": "te", "と": "to",
    "だ": "da", "ぢ": "ji", "づ": "zu", "で": "de", "ど": "do",
    "な": "na", "に": "ni", "ぬ": "nu", "ね": "ne", "の": "no",
    "は": "ha", "ひ": "hi", "ふ": "fu", "へ": "he", "ほ": "ho",
    "ば": "ba", "び": "bi", "ぶ": "bu", "べ": "be", "ぼ": "bo",
    "ぱ": "pa", "ぴ": "pi", "ぷ": "pu", "ぺ": "pe", "ぽ": "po",
    "ま": "ma", "み": "mi", "む": "mu", "め": "me", "も": "mo",
    "や": "ya", "ゆ": "yu", "よ": "yo",
    "ら": "ra", "り": "ri", "る": "ru", "れ": "re", "ろ": "ro",
    "わ": "wa", "ゐ": "wi", "ゑ": "we", "を": "wo", "ん": "n",
    "ぁ": "a", "ぃ": "i", "ぅ": "u", "ぇ": "e", "ぉ": "o",
}


def romaji(text: str) -> str:
    """A filename-safe romaji slug of kana text; '' if a character isn't kana (caller falls back)."""
    s = to_hiragana(text.strip())
    out, i, geminate = [], 0, False
    while i < len(s):
        if s[i] == "っ":  # small tsu doubles the next consonant
            geminate = True
            i += 1
            continue
        if s[i] == "ー":  # long-vowel mark: repeat the last vowel letter
            if out and out[-1][-1] in "aiueo":
                out.append(out[-1][-1])
            i += 1
            continue
        pair = s[i : i + 2]
        if pair in ROMAJI:
            rom, i = ROMAJI[pair], i + 2
        elif s[i] in ROMAJI:
            rom, i = ROMAJI[s[i]], i + 1
        else:
            return ""  # not kana (a stray symbol): let the caller use a hash instead
        if geminate:
            rom = ("t" if rom.startswith("ch") else rom[0]) + rom
            geminate = False
        out.append(rom)
    return "".join(out)


def clip_names(texts: list[str]) -> dict[str, str]:
    """Map each text to a readable, unique '<romaji>.ogg' file name (hash fallback / de-dup suffix)."""
    names: dict[str, str] = {}
    used: set[str] = set()
    for text in texts:
        base = romaji(text) or hashlib.sha1(text.encode()).hexdigest()[:10]
        name = f"{base}.ogg"
        if name in used:  # two texts share a romaji (を/お, ぢ/じ…): keep both, suffix with a short hash
            name = f"{base}-{hashlib.sha1(text.encode()).hexdigest()[:4]}.ogg"
        used.add(name)
        names[text] = name
    return names


def synthesize(region: str, key: str, voice: str, text: str) -> bytes:
    """Azure TTS: return 24 kHz 16-bit mono PCM WAV for `text` in `voice`. Retries on 429."""
    url = f"https://{region}.tts.speech.microsoft.com/cognitiveservices/v1"
    # xml:escape the text (kana never contains <&>, but be safe for any future phrase)
    safe = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    ssml = f"<speak version='1.0' xml:lang='ja-JP'><voice name='{voice}'>{safe}</voice></speak>"
    delay = 1.0
    for _ in range(8):
        req = urllib.request.Request(url, data=ssml.encode("utf-8"), method="POST", headers={
            "Ocp-Apim-Subscription-Key": key,
            "Content-Type": "application/ssml+xml",
            "X-Microsoft-OutputFormat": "riff-24khz-16bit-mono-pcm",
            "User-Agent": "learnjp-clips",
        })
        try:
            with urllib.request.urlopen(req, timeout=60) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            if e.code == 429:  # F0 rate limit: wait as told, then back off
                wait = float(e.headers.get("Retry-After", delay))
                print(f"  429, waiting {wait:.0f}s", file=sys.stderr)
                time.sleep(wait)
                delay = min(delay * 2, 30)
                continue
            raise SystemExit(f"{text}: Azure HTTP {e.code}: {e.read()[:200]!r}")
    raise SystemExit(f"{text}: still rate-limited after retries")


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--voice", choices=sorted(VOICES), default="nanami", help="which voice folder to make")
    ap.add_argument("--all", action="store_true", help="every voice in VOICES, one after another")
    ap.add_argument("--bitrate", default="32k")
    ap.add_argument("--force", action="store_true", help="remake clips that already exist")
    ap.add_argument("--only", nargs="+", default=[], metavar="TEXT", help="remake just these texts")
    ap.add_argument("--pace", type=float, default=0.5, help="seconds to wait between requests (F0 is rate-limited)")
    args = ap.parse_args()

    if not KEY_FILE.exists():
        raise SystemExit(f"no Azure key at {KEY_FILE} (see this script's docstring)")
    key = KEY_FILE.read_text().strip()
    region = REGION_FILE.read_text().strip()

    texts = json.loads(TEXTS.read_text())
    if unknown := [t for t in args.only if t not in texts]:
        raise SystemExit(f"not in {TEXTS.name}: {unknown}")
    for voice in sorted(VOICES) if args.all else [args.voice]:
        print(f"== {voice} ({VOICES[voice]})", file=sys.stderr)
        make_voice(args, texts, region, key, VOICE_DIR / voice, VOICES[voice])


def make_voice(args, texts: list[str], region: str, key: str, out: Path, voice: str) -> None:
    out.mkdir(parents=True, exist_ok=True)
    names = clip_names(texts)
    index = {}
    for text in texts:
        name = names[text]
        index[text] = name
        if (out / name).exists() and not args.force and text not in args.only:
            continue
        wav = synthesize(region, key, voice, text)
        # Azure clips are clean, so the processing is minimal (S-035): trim the silence at both ends,
        # pad a hair at the end, then even the loudness so every clip plays at one level alongside the
        # app's other sounds. No compressor or per-sound patching — the native engine says each sound
        # in full on its own.
        af = ("silenceremove=start_periods=1:start_threshold=-50dB,areverse,"
              "silenceremove=start_periods=1:start_threshold=-50dB,areverse,"
              "apad=pad_dur=0.08,"
              "loudnorm=I=-18:TP=-2:LRA=7")
        with tempfile.NamedTemporaryFile(suffix=".wav") as tmp:
            tmp.write(wav)
            tmp.flush()
            subprocess.run([
                "ffmpeg", "-loglevel", "error", "-y", "-i", tmp.name,
                "-af", af,
                "-ac", "1", "-ar", "24000", "-c:a", "libopus", "-b:a", args.bitrate,
                "-application", "voip", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(out / name),
            ], check=True)
        print(f"{text} -> {name}", file=sys.stderr)
        time.sleep(args.pace)

    # Clips no longer listed are removed so the APK only carries what the app says.
    for old in out.glob("*.ogg"):
        if old.name not in index.values():
            old.unlink()
    (out / "index.json").write_text(json.dumps(index, ensure_ascii=False, indent=0) + "\n")
    total = sum(f.stat().st_size for f in out.glob("*.ogg"))
    print(f"{out.name}: {len(index)} clips, {total / 1024:.0f} KB", file=sys.stderr)


if __name__ == "__main__":
    main()
