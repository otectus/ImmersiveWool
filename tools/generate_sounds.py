#!/usr/bin/env python3
"""Synthesises the original station sounds (deterministic integer PRNG, no samples) and encodes them to OGG Vorbis.

  python3 tools/generate_sounds.py --write   # needs ffmpeg with libvorbis
  python3 tools/generate_sounds.py --check   # verifies every sound file and sounds.json entry exists

Provenance: every waveform below is generated from first principles in this file (filtered noise, damped sines);
no third-party or vanilla audio is used. See NOTICE.md.
"""
import argparse
import json
import math
import random
import shutil
import struct
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOUNDS = ROOT / 'src/main/resources/assets/immersive_wool/sounds'
SOUNDS_JSON = ROOT / 'src/main/resources/assets/immersive_wool/sounds.json'
RATE = 44100


class Noise:
    """A fixed linear congruential generator: the same noise on every run."""

    def __init__(self, seed):
        self.state = seed & 0xFFFFFFFF

    def next(self):
        self.state = (self.state * 1664525 + 1013904223) & 0xFFFFFFFF
        return (self.state / 0xFFFFFFFF) * 2.0 - 1.0


def lowpass(samples, alpha):
    out, y = [], 0.0
    for s in samples:
        y += alpha * (s - y)
        out.append(y)
    return out


def highpass(samples, alpha):
    out, prev_x, prev_y = [], 0.0, 0.0
    for s in samples:
        y = alpha * (prev_y + s - prev_x)
        out.append(y)
        prev_x, prev_y = s, y
    return out


def envelope(n, attack, release, shape=1.0):
    env = []
    for i in range(n):
        t = i / n
        a = min(1.0, t / attack) if attack > 0 else 1.0
        r = min(1.0, (1.0 - t) / release) if release > 0 else 1.0
        env.append((a * r) ** shape)
    return env


def normalise(samples, peak=0.7):
    m = max(1e-9, max(abs(s) for s in samples))
    return [s / m * peak for s in samples]


def water_slosh():
    n = int(RATE * 0.7)
    noise = Noise(11)
    raw = [noise.next() for _ in range(n)]
    body = lowpass(raw, 0.06)
    wobble = [0.6 + 0.4 * math.sin(2 * math.pi * 3.2 * i / RATE) for i in range(n)]
    env = envelope(n, 0.15, 0.55, 1.4)
    return normalise([b * w * e for b, w, e in zip(body, wobble, env)], 0.55)


def fiber_rustle():
    n = int(RATE * 0.45)
    noise = Noise(23)
    raw = [noise.next() for _ in range(n)]
    hiss = highpass(lowpass(raw, 0.35), 0.92)
    grains = Noise(29)
    crackle = [1.0 if grains.next() > 0.93 else 0.35 for _ in range(n)]
    env = envelope(n, 0.08, 0.6, 1.2)
    return normalise([h * c * e for h, c, e in zip(hiss, crackle, env)], 0.45)


def wood_click():
    n = int(RATE * 0.09)
    out = []
    for i in range(n):
        t = i / RATE
        decay = math.exp(-t * 70)
        out.append((math.sin(2 * math.pi * 820 * t) * 0.7 + math.sin(2 * math.pi * 1730 * t) * 0.3) * decay)
    return normalise(out, 0.6)


def wheel_whir():
    n = int(RATE * 0.9)
    noise = Noise(37)
    out = []
    lp = lowpass([noise.next() for _ in range(n)], 0.02)
    env = envelope(n, 0.2, 0.4, 1.0)
    for i in range(n):
        t = i / RATE
        hum = math.sin(2 * math.pi * 96 * t + 0.6 * math.sin(2 * math.pi * 4.5 * t)) * 0.5
        creak = math.sin(2 * math.pi * 410 * t) * (0.25 if (int(t * 4.5) % 2 == 0) else 0.0) * math.exp(-((t * 4.5) % 1.0) * 8)
        out.append((hum + creak + lp[i] * 1.5) * env[i])
    return normalise(out, 0.45)


def shuttle_pass():
    n = int(RATE * 0.28)
    noise = Noise(41)
    raw = [noise.next() for _ in range(n)]
    swish = highpass(lowpass(raw, 0.25), 0.85)
    env = [math.sin(math.pi * i / n) ** 2 for i in range(n)]
    return normalise([s * e for s, e in zip(swish, env)], 0.5)


def beater_pack():
    n = int(RATE * 0.16)
    noise = Noise(43)
    out = []
    for i in range(n):
        t = i / RATE
        thump = math.sin(2 * math.pi * (150 - 60 * t / 0.16) * t) * math.exp(-t * 30)
        tap = noise.next() * math.exp(-t * 180) * 0.4
        out.append(thump + tap)
    return normalise(out, 0.65)


def finished():
    n = int(RATE * 0.8)
    out = []
    for i in range(n):
        t = i / RATE
        first = math.sin(2 * math.pi * 659.25 * t) * math.exp(-t * 6) if t < 0.8 else 0
        second = math.sin(2 * math.pi * 880.0 * (t - 0.14)) * math.exp(-(t - 0.14) * 5) if t >= 0.14 else 0
        out.append(first * 0.5 + second * 0.5)
    return normalise(out, 0.4)


def carder_rasp():
    """Dry crisp rasp of carder teeth parting aligned fibers."""
    rng = random.Random(501)
    n = int(RATE * 0.28)
    out = []
    lp = 0.0
    prev = 0.0
    for i in range(n):
        t = i / RATE
        env = math.sin(math.pi * i / n) ** 0.75
        raw = rng.uniform(-1.0, 1.0)
        lp = lp * 0.68 + raw * 0.32
        bp = lp - prev * 0.55
        prev = lp
        tooth = 0.18 * math.sin(2 * math.pi * (420 + 180 * (i / n)) * t)
        out.append((bp * 0.85 + tooth * 0.15) * env)
    return normalise(out, 0.36)


def wheel_loop():
    """Seamless loopable warm wooden flywheel whir and air rush."""
    rng = random.Random(502)
    dur = 1.2
    n = int(RATE * dur)
    raw = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    smooth = []
    acc = 0.0
    for r in raw:
        acc = acc * 0.90 + r * 0.10
        smooth.append(acc)
    out = []
    for i in range(n):
        t = i / RATE
        # Crossfade wrap for click-free looping
        wrap = smooth[i] * 0.5 + smooth[(i + n // 2) % n] * 0.5
        # Integer-cycle harmonics of dur (1/dur * k -> exact phase wrap at t = dur)
        base_f = 110.0  # 110 * 1.2 = 132 cycles exact integer!
        hum = 0.42 * math.sin(2 * math.pi * base_f * t) + 0.20 * math.sin(2 * math.pi * (base_f * 2) * t)
        thrum = 0.85 + 0.15 * math.sin(2 * math.pi * (5.0 / 1.2) * t)
        out.append((hum + wrap * 0.55) * thrum)
    # Crossfade boundary samples so loop endpoints match smoothly
    fade = int(RATE * 0.04)
    for k in range(fade):
        a = k / fade
        v = out[k] * a + out[n - fade + k] * (1.0 - a)
        out[k] = v
        out[n - fade + k] = v
    return normalise(out, 0.30)


def cloth_fold():
    """Muted textile thump and fold rustle when rolling woven cloth."""
    rng = random.Random(503)
    n = int(RATE * 0.24)
    out = []
    acc = 0.0
    for i in range(n):
        t = i / RATE
        env = math.exp(-t * 14.0)
        acc = acc * 0.86 + rng.uniform(-1.0, 1.0) * 0.14
        thud = math.sin(2 * math.pi * (120.0 - 45.0 * (i / n)) * t) * math.exp(-t * 18.0)
        out.append((thud * 0.55 + acc * 0.45) * env)
    return normalise(out, 0.42)


def book_page():
    """Light parchment flutter for turning pattern book pages."""
    rng = random.Random(504)
    n = int(RATE * 0.20)
    out = []
    prev = 0.0
    for i in range(n):
        t = i / RATE
        env = math.sin(math.pi * i / n) ** 0.9 * math.exp(-t * 4.0)
        w = rng.uniform(-1.0, 1.0)
        hp = w - prev * 0.72
        prev = w
        out.append(hp * env)
    return normalise(out, 0.32)


def water_drip():
    """Clean upward-chirping water drop plink."""
    n = int(RATE * 0.16)
    out = []
    phase = 0.0
    for i in range(n):
        t = i / RATE
        freq = 760.0 + 580.0 * (1.0 - math.exp(-t * 28.0))
        phase += 2 * math.pi * freq / RATE
        env = math.sin(math.pi * min(1.0, t / 0.015)) * math.exp(-t * 24.0)
        out.append(math.sin(phase) * env)
    return normalise(out, 0.34)


def shear_snip():
    """Quick metallic shears snip paired with falling fleece tuft rustle."""
    rng = random.Random(505)
    n = int(RATE * 0.22)
    out = []
    lp = 0.0
    for i in range(n):
        t = i / RATE
        snip = (math.sin(2 * math.pi * 2350 * t) * 0.5 + math.sin(2 * math.pi * 3720 * t) * 0.4) * math.exp(-t * 58.0)
        lp = lp * 0.78 + rng.uniform(-1.0, 1.0) * 0.22
        tuft = lp * math.exp(-max(0.0, t - 0.03) * 16.0)
        out.append(snip * 0.7 + tuft * 0.35)
    return normalise(out, 0.40)


SOUNDS_DEF = {
    'water_slosh': water_slosh,
    'fiber_rustle': fiber_rustle,
    'wood_click': wood_click,
    'wheel_whir': wheel_whir,
    'shuttle_pass': shuttle_pass,
    'beater_pack': beater_pack,
    'finished': finished,
    'carder_rasp': carder_rasp,
    'wheel_loop': wheel_loop,
    'cloth_fold': cloth_fold,
    'book_page': book_page,
    'water_drip': water_drip,
    'shear_snip': shear_snip,
}


def sounds_json():
    return {f'station.{name}': {'subtitle': f'subtitles.immersive_wool.station.{name}',
                                'sounds': [f'immersive_wool:station/{name}']} for name in SOUNDS_DEF}


def write_wav(path, samples):
    with wave.open(str(path), 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b''.join(struct.pack('<h', int(max(-1.0, min(1.0, s)) * 32767)) for s in samples))


def main():
    parser = argparse.ArgumentParser()
    group = parser.add_mutually_exclusive_group()
    group.add_argument('--write', action='store_true')
    group.add_argument('--check', action='store_true')
    args = parser.parse_args()
    expected_json = json.dumps(sounds_json(), indent=2) + '\n'
    if args.write:
        if not shutil.which('ffmpeg'):
            print('FAIL - ffmpeg is required to encode OGG Vorbis')
            return 1
        out_dir = SOUNDS / 'station'
        out_dir.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory() as tmp:
            for name, fn in SOUNDS_DEF.items():
                wav = Path(tmp) / f'{name}.wav'
                write_wav(wav, fn())
                subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', str(wav), '-c:a', 'libvorbis', '-q:a', '4',
                                '-map_metadata', '-1', '-fflags', '+bitexact', str(out_dir / f'{name}.ogg')], check=True)
        SOUNDS_JSON.write_text(expected_json, encoding='utf-8')
        print(f'wrote {len(SOUNDS_DEF)} sounds and sounds.json')
        return 0
    problems = [f'missing station/{n}.ogg' for n in SOUNDS_DEF if not (SOUNDS / 'station' / f'{n}.ogg').exists()]
    if not SOUNDS_JSON.exists() or SOUNDS_JSON.read_text(encoding='utf-8') != expected_json:
        problems.append('sounds.json differs from the generator')
    if problems:
        print('FAIL - ' + '; '.join(problems))
        return 1
    print(f'PASS - {len(SOUNDS_DEF)} sounds and sounds.json present')
    return 0


if __name__ == '__main__':
    sys.exit(main())
