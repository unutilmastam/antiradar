#!/usr/bin/env python3
"""Cut one recording of all phrases (docs/09-voice.md §2) into res/raw/v_{voice}_{key}.ogg.

The recording reads phrases.txt top to bottom with a pause (>= 0.3 s) after each phrase.
A phrase with two sentences ("Lazer. Tezlikni kamaytiring") may come out as two pieces;
they are joined again. Loudness is set once for the whole recording (-16 LUFS), so all
pieces keep the same level. Needs ffmpeg with libopus and numpy.

    python3 tools/voice/split.py recording.mp3 m android/core/audio/src/main/res/raw
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
FRAME = RATE // 100  # 10 ms
SILENCE_DB = -40.0
MIN_GAP_FRAMES = 30  # 0.3 s
LEAD_S, TAIL_S = 0.04, 0.06


def decode(path):
    raw = subprocess.run(
        ["ffmpeg", "-loglevel", "error", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "s16le", "-"],
        capture_output=True, check=True,
    ).stdout
    return np.frombuffer(raw, dtype=np.int16).astype(float) / 32768


def pieces(audio):
    n = len(audio) // FRAME
    rms = np.sqrt((audio[: n * FRAME].reshape(n, FRAME) ** 2).mean(1))
    quiet = 20 * np.log10(rms + 1e-9) < SILENCE_DB
    out, start, i = [], None, 0
    while i < n:
        if quiet[i]:
            j = i
            while j < n and quiet[j]:
                j += 1
            if j - i >= MIN_GAP_FRAMES or j == n:
                if start is not None:
                    out.append((start, i))
                start = None
            i = j
        else:
            if start is None:
                start = i
            i += 1
    if start is not None:
        out.append((start, n))
    return [(s * FRAME / RATE, e * FRAME / RATE) for s, e in out]


def gain_db(path):
    log = subprocess.run(
        ["ffmpeg", "-hide_banner", "-i", path, "-af", "loudnorm=print_format=json", "-f", "null", "-"],
        capture_output=True, text=True,
    ).stderr
    measured = json.loads(log[log.rindex("{"):])
    return -16.0 - float(measured["input_i"])


def main(recording, voice, out_dir):
    phrases = [line.split("|", 1) for line in Path(__file__).with_name("phrases.txt").read_text().splitlines() if line]
    found = pieces(decode(recording))
    spans, k = [], 0
    for key, text in phrases:
        if k >= len(found):
            sys.exit(f"recording ends before '{key}'")
        start, end = found[k]
        k += 1
        two = text.count(". ") > 0
        if two and len(found) - k > len(phrases) - len(spans) - 1:
            end = found[k][1]
            k += 1
        spans.append((key, start, end))
    if k != len(found):
        sys.exit(f"{len(found)} pieces for {len(phrases)} phrases: check the pauses")
    gain = gain_db(recording)
    Path(out_dir).mkdir(parents=True, exist_ok=True)
    for key, start, end in spans:
        s, e = max(0.0, start - LEAD_S), end + TAIL_S
        chain = (
            f"atrim={s:.3f}:{e:.3f},asetpts=N/SR/TB,volume={gain:.2f}dB,alimiter=limit=0.95:level=false,"
            "afade=t=in:d=0.005,areverse,afade=t=in:d=0.005,areverse,adelay=30:all=1,apad=pad_dur=0.03"
        )
        target = Path(out_dir) / f"v_{voice}_{key}.ogg"
        subprocess.run(
            ["ffmpeg", "-loglevel", "error", "-y", "-i", recording, "-af", chain, "-ac", "1", "-ar", "48000",
             "-c:a", "libopus", "-b:a", "32k", "-application", "voip", str(target)],
            check=True,
        )
        print(f"{target.name:28} {e - s:5.2f} s")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    main(*sys.argv[1:])
