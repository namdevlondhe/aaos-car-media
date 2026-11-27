#!/usr/bin/env python3
"""Synthesises the demo audio and draws the artwork, so the repo ships no recordings and no licensed images.

    python3 scripts/make_media.py        # needs ffmpeg and Pillow

Writes app/src/main/assets/audio/*.m4a and app/src/main/assets/artwork/**.png. The track list and durations
must match media-core's SampleCatalog; AssetsTest checks that they do.
"""
import math
import random
import struct
import subprocess
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
RATE = 22050

# id: (seconds, root Hz, minor?, chord degrees, bpm)
SONGS = {
    "harbour-lights": (30, 220.00, False, [0, 5, 3, 4], 100),
    "sea-wall": (34, 196.00, True, [0, 5, 2, 6], 92),
    "last-ferry": (28, 174.61, False, [0, 3, 5, 4], 76),
    "overpass": (32, 233.08, True, [0, 6, 5, 6], 118),
    "amber-signals": (30, 207.65, False, [0, 4, 5, 3], 108),
    "tunnel-echo": (36, 164.81, True, [0, 3, 0, 4], 84),
    "first-light": (28, 261.63, False, [0, 4, 5, 3], 88),
    "green-wave": (30, 246.94, False, [0, 3, 4, 4], 112),
    "switchbacks": (32, 185.00, True, [0, 2, 5, 4], 104),
    "ridge-line": (30, 196.00, False, [0, 5, 3, 4], 96),
}
SOUNDSCAPES = ["rain-on-the-roof", "ocean-swell", "night-wind", "highway-hum"]
SOUNDSCAPE_SECONDS = 45

MAJOR = [0, 2, 4, 5, 7, 9, 11]
MINOR = [0, 2, 3, 5, 7, 8, 10]


def semitone(hz, steps):
    return hz * 2 ** (steps / 12)


def chord(root, minor, degree):
    scale = MINOR if minor else MAJOR
    return [semitone(root, scale[(degree + i) % 7] + 12 * ((degree + i) // 7)) for i in (0, 2, 4)]


def song(seconds, root, minor, degrees, bpm):
    beat = 60 / bpm
    bar = beat * 4
    out = []
    for n in range(seconds * RATE):
        t = n / RATE
        notes = chord(root, minor, degrees[int(t / bar) % len(degrees)])
        in_bar = t % bar
        # Pad: the chord, soft and slowly swelling within each bar.
        pad = sum(math.sin(2 * math.pi * f * t) for f in notes) / 3 * (0.55 + 0.45 * math.sin(math.pi * in_bar / bar))
        # Bass: the root an octave down, plucked on every beat.
        in_beat = t % beat
        bass = math.sin(2 * math.pi * notes[0] / 2 * t) * math.exp(-3 * in_beat)
        # Arpeggio: eighth notes up and down the chord, two octaves up.
        step = int(t / (beat / 2))
        f = notes[[0, 1, 2, 1][step % 4]] * 2
        in_step = t % (beat / 2)
        arp = (math.sin(2 * math.pi * f * t) + math.sin(6 * math.pi * f * t) / 9) * math.exp(-7 * in_step)
        out.append(0.30 * pad + 0.35 * bass + 0.25 * arp)
    return out


def soundscape(name):
    rnd = random.Random(name)
    seconds = SOUNDSCAPE_SECONDS
    out = []
    low = brown = 0.0
    drop = 0.0
    for n in range(seconds * RATE):
        t = n / RATE
        white = rnd.uniform(-1, 1)
        brown = max(-1.0, min(1.0, brown + white * 0.02)) * 0.999
        if name == "rain-on-the-roof":
            low += 0.35 * (white - low)
            if rnd.random() < 0.0012:
                drop = rnd.uniform(0.3, 0.8)
            drop *= 0.993
            out.append(0.5 * low + drop * math.sin(2 * math.pi * 1800 * t))
        elif name == "ocean-swell":
            swell = 0.25 + 0.75 * (0.5 + 0.5 * math.sin(2 * math.pi * t / 7.5)) ** 2
            low += 0.08 * (white - low)
            out.append(swell * (0.9 * brown + 0.6 * low))
        elif name == "night-wind":
            cutoff = 0.01 + 0.03 * (0.5 + 0.5 * math.sin(2 * math.pi * t / 11))
            low += cutoff * (white - low)
            out.append(3.0 * low)
        else:  # highway-hum
            wobble = 1 + 0.01 * math.sin(2 * math.pi * t / 3)
            hum = math.sin(2 * math.pi * 55 * wobble * t) + 0.5 * math.sin(2 * math.pi * 110 * wobble * t)
            out.append(0.35 * hum + 0.9 * brown)
    return out


def write_m4a(samples, path):
    fade = int(1.5 * RATE)
    count = len(samples)
    for i in range(min(fade, count)):
        samples[i] *= i / fade
        samples[count - 1 - i] *= i / fade
    peak = max(abs(s) for s in samples) or 1.0
    pcm = struct.pack(f"<{count}h", *(int(s / peak * 0.8 * 32767) for s in samples))
    path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-",
         "-c:a", "aac", "-b:a", "48k", "-movflags", "+faststart", str(path)],
        input=pcm, check=True,
    )


# Artwork: abstract shapes on a gradient, no text (the media center prints titles itself).
ART = {
    "album/coastal-drive": ("sun", (255, 120, 90), (60, 30, 110)),
    "album/night-lanes": ("lanes", (40, 220, 255), (10, 12, 40)),
    "album/morning-commute": ("sun", (255, 200, 90), (70, 140, 200)),
    "album/altitude": ("peaks", (230, 240, 255), (40, 90, 80)),
    "playlist/road-trip": ("stripes", (255, 170, 40), (190, 40, 80)),
    "playlist/calm-focus": ("rings", (140, 200, 255), (30, 50, 90)),
    "soundscape/rain-on-the-roof": ("rain", (150, 180, 220), (30, 40, 60)),
    "soundscape/ocean-swell": ("waves", (120, 230, 220), (10, 60, 100)),
    "soundscape/night-wind": ("waves", (190, 170, 255), (20, 15, 50)),
    "soundscape/highway-hum": ("lanes", (255, 210, 120), (40, 35, 45)),
}
SIZE = 384


def gradient(top, bottom):
    img = Image.new("RGB", (SIZE, SIZE))
    draw = ImageDraw.Draw(img)
    for y in range(SIZE):
        k = y / (SIZE - 1)
        draw.line([(0, y), (SIZE, y)], fill=tuple(int(a + (b - a) * k) for a, b in zip(bottom, top)))
    return img.transpose(Image.Transpose.FLIP_TOP_BOTTOM)


def art(motif, accent, base):
    img = gradient(tuple(min(255, c + 70) for c in base), base)
    layer = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    s = SIZE
    if motif == "sun":
        d.ellipse([s * 0.22, s * 0.18, s * 0.78, s * 0.74], fill=accent + (255,))
        for i in range(6):
            y = s * (0.62 + i * 0.065)
            d.rectangle([0, y, s, y + 4 + i * 2], fill=base + (255,))
        d.rectangle([0, s * 0.72, s, s], fill=tuple(c // 2 for c in base) + (255,))
    elif motif == "lanes":
        for i in range(-4, 5):
            d.line([(s / 2 + i * 12, s * 0.35), (s / 2 + i * 90, s)], fill=accent + (200,), width=5)
        d.rectangle([0, 0, s, s * 0.35], fill=base + (255,))
        d.ellipse([s * 0.44, s * 0.29, s * 0.56, s * 0.41], fill=accent + (255,))
    elif motif == "peaks":
        d.polygon([(0, s), (s * 0.35, s * 0.3), (s * 0.6, s * 0.65), (s * 0.78, s * 0.42), (s, s)], fill=accent + (235,))
        d.polygon([(0, s), (s * 0.3, s * 0.62), (s * 0.55, s * 0.8), (s * 0.85, s * 0.6), (s, s)], fill=base + (255,))
    elif motif == "stripes":
        for i in range(-6, 8):
            x = i * 60
            d.polygon([(x, s), (x + 30, s), (x + 30 + s, 0), (x + s, 0)], fill=accent + (150,))
    elif motif == "rings":
        for i in range(7, 0, -1):
            r = i * s * 0.07
            d.ellipse([s / 2 - r, s / 2 - r, s / 2 + r, s / 2 + r], outline=accent + (90 + i * 20,), width=6)
    elif motif == "rain":
        rnd = random.Random(motif)
        for _ in range(70):
            x, y = rnd.uniform(0, s), rnd.uniform(0, s)
            d.line([(x, y), (x - 10, y + 34)], fill=accent + (rnd.randint(90, 220),), width=3)
    elif motif == "waves":
        for row in range(8):
            y0 = s * (0.3 + row * 0.09)
            points = [(x, y0 + 14 * math.sin(x / s * 4 * math.pi + row)) for x in range(0, s + 8, 8)]
            d.line(points, fill=accent + (110 + row * 18,), width=5)
    layer = layer.filter(ImageFilter.GaussianBlur(0.6))
    img.paste(layer, (0, 0), layer)
    return img


def main():
    for name, args in SONGS.items():
        write_m4a(song(*args), ASSETS / "audio" / f"{name}.m4a")
        print("audio", name)
    for name in SOUNDSCAPES:
        write_m4a(soundscape(name), ASSETS / "audio" / f"{name}.m4a")
        print("audio", name)
    for key, (motif, accent, base) in ART.items():
        path = ASSETS / "artwork" / f"{key}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        art(motif, accent, base).quantize(colors=128, dither=Image.Dither.NONE).save(path, optimize=True)
        print("artwork", key)


if __name__ == "__main__":
    main()
