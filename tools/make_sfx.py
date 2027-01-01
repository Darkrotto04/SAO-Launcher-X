#!/usr/bin/env python3
"""Sound effects, character voices, monster roars and ambience for the 3D world.

- Effects and ambience are synthesised here (noise, sweeps, resonators, reverb).
- Roars and growls are layered from monster sounds of the Freedoom project (BSD licence, see godot/audio/CREDITS.txt).
- Battle shouts are generated with the Kokoro-82M speech model (Apache 2.0) and reshaped with the WORLD vocoder:
  higher, rising-falling pitch, more breath, brighter and compressed. No real person's recording is used.

Needs pip: numpy scipy soundfile pyworld kokoro-onnx, and ffmpeg.
Run: python3 tools/make_sfx.py <out dir> <freedoom/sounds dir> <dir with m.onnx and v.bin> [prefix ...]
"""
import os
import subprocess
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, fftconvolve, resample_poly, sosfilt, sosfiltfilt

SR = 32000
OUT, FD, TTS = sys.argv[1:4]
ONLY = tuple(sys.argv[4:])
rng = np.random.default_rng(5)


def T(sec):
    return np.arange(int(sec * SR)) / SR


def noise(sec):
    return rng.normal(0, 1, int(sec * SR))


def band(x, lo, hi, order=2):
    lo, hi = max(lo, 15), min(hi, SR * 0.49)
    return sosfilt(butter(order, [lo, hi], "bandpass", fs=SR, output="sos"), x)


def low(x, f, order=2):
    return sosfilt(butter(order, min(f, SR * 0.49), "lowpass", fs=SR, output="sos"), x)


def high(x, f, order=2):
    return sosfilt(butter(order, f, "highpass", fs=SR, output="sos"), x)


def sweep(x, f0, f1, width=0.5, n=24, curve=1.0):
    """Band-passed noise whose centre moves from f0 to f1."""
    out = np.zeros(len(x))
    edges = np.linspace(0, len(x), n + 1).astype(int)
    w = np.hanning(2 * (edges[1] + 1))
    h = len(w) // 2
    for i in range(n + 1):
        c = f0 * (f1 / f0) ** ((i / n) ** curve)
        a, b = max(0, edges[min(i, n)] - h), min(len(x), edges[min(i, n)] + h)
        if b - a < 32:
            continue
        seg = band(x[max(0, a - 400):b], c * (1 - width / 2), c * (1 + width / 2), 1)[-(b - a):]
        k = w[:b - a] if a > 0 else w[-(b - a):]
        out[a:b] += seg * k
    return out


def tone(f, sec, phase=0.0):
    """f = number or array of the instantaneous frequency."""
    t = T(sec)
    f = np.full(len(t), f) if np.isscalar(f) else np.asarray(f)[:len(t)]
    return np.sin(2 * np.pi * np.cumsum(f) / SR + phase)


def glide(a, b, sec, k=1.0):
    return a * (b / a) ** (np.linspace(0, 1, int(sec * SR)) ** k)


def env(sec, att, dec, curve=1.0):
    t = T(sec)
    return np.clip(t / max(att, 1e-4), 0, 1) ** curve * np.exp(-np.maximum(t - att, 0) / dec) * np.clip((sec - t) / 0.01, 0, 1)


def verb(x, sec=0.9, mix=0.25, dark=5000, pre=0.0):
    t = T(sec)
    h = low(rng.normal(0, 1, len(t)), dark) * np.exp(-t * 5.5 / sec)
    h /= np.sqrt((h ** 2).sum())
    w = fftconvolve(x, h)
    p = int(pre * SR)
    out = np.zeros(len(w) + p)
    out[:len(x)] += x
    out[p:p + len(w)] += w * mix
    return out


def mixdown(*parts):
    """(signal, start seconds, gain)"""
    n = max(int(p[1] * SR) + len(p[0]) for p in parts)
    o = np.zeros(n)
    for x, t, g in parts:
        a = int(t * SR)
        o[a:a + len(x)] += x * g
    return o


def norm(x, peak=0.9):
    return x / (np.abs(x).max() + 1e-9) * peak


def drive(x, k):
    return np.tanh(norm(x, 1.0) * k) / np.tanh(k)


def save(name, x, peak=0.85, q=3, fade=0.02):
    x = np.asarray(x, float)
    x = high(x, 28)
    # cut the silent tail
    e = np.abs(x) > np.abs(x).max() * 0.004
    x = x[:len(x) - np.argmax(e[::-1])] if e.any() else x
    n = int(fade * SR)
    if len(x) > 2 * n:
        x[-n:] *= np.linspace(1, 0, n)
    x = norm(x, peak)
    wav = "/tmp/mus/_s.wav"
    sf.write(wav, x, SR)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-ac", "1", "-c:a", "libvorbis", "-q:a", str(q), os.path.join(OUT, name + ".ogg")], check=True)


def metal_hit(freqs, sec, dec, det=3.0):
    t = T(sec)
    s = np.zeros(len(t))
    for i, f in enumerate(freqs):
        s += np.exp(-t * (dec * (1 + i * 0.35))) * (np.sin(2 * np.pi * f * t + i) + 0.6 * np.sin(2 * np.pi * (f + det * (i + 1)) * t)) / (1 + i * 0.4)
    return s


# ------------------------------------------------------------------------------------------------ effects

def sfx():
    E = {}
    # ayunan senjata
    for i, (f0, f1, d) in enumerate(((700, 2600, 0.24), (900, 3200, 0.22), (600, 2200, 0.27))):
        w = sweep(noise(d), f0, f1, 0.8) * np.sin(np.pi * np.linspace(0, 1, int(d * SR)) ** 0.8) ** 2
        E["swing_%d" % (i + 1)] = mixdown((w, 0, 1), (high(w, 4200), 0, 0.5))
    for i, (f0, f1) in enumerate(((260, 900), (220, 1100))):
        d = 0.42
        w = sweep(noise(d), f0, f1, 0.9) * np.sin(np.pi * np.linspace(0, 1, int(d * SR)) ** 0.7) ** 2
        E["heavy_%d" % (i + 1)] = mixdown((w, 0, 1), (band(noise(d), 2000, 6000) * np.sin(np.pi * np.linspace(0, 1, int(d * SR))) ** 4, 0, 0.12))
    for i in range(2):
        E["bow_%d" % (i + 1)] = mixdown((tone(glide(190 - i * 20, 90, 0.16), 0.16) * env(0.16, 0.002, 0.04), 0, 0.8), (band(noise(0.05), 1500, 6000) * env(0.05, 0.001, 0.012), 0, 0.5), (sweep(noise(0.30), 3200, 1200, 0.6) * env(0.30, 0.02, 0.09), 0.03, 0.55))
    E["cast_magic"] = verb(mixdown((tone(glide(380, 1150, 0.30), 0.30) * env(0.30, 0.03, 0.10), 0, 0.4), (tone(glide(570, 1720, 0.30), 0.30) * env(0.30, 0.03, 0.08), 0, 0.25), (sweep(noise(0.35), 900, 4200, 0.6) * env(0.35, 0.05, 0.11), 0, 0.6)), 0.7, 0.35)
    E["cast_holy"] = verb(mixdown(*[(tone(f, 0.6) * env(0.6, 0.01, 0.16), i * 0.035, 0.35) for i, f in enumerate((1046, 1318, 1568, 2093))]), 1.0, 0.45)
    # kena
    for i in range(3):
        b = tone(glide(170 - i * 22, 52, 0.18), 0.18) * env(0.18, 0.001, 0.05)
        sl = band(noise(0.16), 1100 + i * 250, 5200) * env(0.16, 0.001, 0.028)
        cr = band(noise(0.10), 350, 1500) * env(0.10, 0.002, 0.03)
        E["hit_%d" % (i + 1)] = drive(mixdown((b, 0, 1.0), (sl, 0, 0.55), (cr, 0.008, 0.7)), 1.6)
    for i, fs in enumerate(((1730, 2890, 4310, 6020), (1480, 2510, 3970, 5480))):
        E["crit_%d" % (i + 1)] = verb(mixdown((metal_hit(fs, 0.5, 11), 0, 0.35), (E["hit_%d" % (i + 1)], 0, 0.9), (sweep(noise(0.25), 5200, 1600, 0.7) * env(0.25, 0.002, 0.07), 0, 0.5)), 0.5, 0.2)
    E["block"] = verb(mixdown((metal_hit((620, 1110, 1790, 2950, 4300), 0.8, 7), 0, 0.5), (band(noise(0.08), 800, 5000) * env(0.08, 0.001, 0.015), 0, 0.6), (tone(glide(150, 60, 0.15), 0.15) * env(0.15, 0.001, 0.04), 0, 0.8)), 0.7, 0.22)
    E["guard_break"] = verb(mixdown((metal_hit((410, 760, 1240, 2170), 0.9, 6), 0, 0.5), (drive(low(noise(0.5), 900) * env(0.5, 0.002, 0.10), 2), 0, 0.9), (band(noise(0.4), 2500, 9000) * env(0.4, 0.002, 0.07), 0.02, 0.35)), 0.9, 0.3)
    E["hurt"] = drive(mixdown((tone(glide(130, 45, 0.2), 0.2) * env(0.2, 0.001, 0.05), 0, 1), (low(noise(0.14), 900) * env(0.14, 0.001, 0.035), 0, 0.8)), 1.5)
    # unsur
    def boom(sec, f, dec, bright):
        return drive(mixdown((tone(glide(f, f * 0.32, sec, 0.5), sec) * env(sec, 0.003, dec), 0, 1.0), (low(noise(sec), bright) * env(sec, 0.002, dec * 0.8), 0, 1.1), (band(noise(sec), 60, 260) * env(sec, 0.01, dec * 1.6), 0, 0.9)), 1.8)
    for i, (f, b) in enumerate(((120, 1900), (95, 1300))):
        cr = high(noise(0.9) * (rng.random(int(0.9 * SR)) > 0.994), 900) * np.linspace(1, 0, int(0.9 * SR)) ** 1.5
        E["fire_%d" % (i + 1)] = verb(mixdown((boom(1.1, f, 0.22, b), 0, 1), (sweep(noise(1.0), 1500, 350, 0.9) * env(1.0, 0.03, 0.28), 0.02, 0.6), (cr, 0.1, 1.2)), 1.2, 0.28, 2500)
    shards = [(metal_hit((f, f * 1.47, f * 2.13), 0.35, 16), 0.015 + k * 0.028 + rng.random() * 0.02, 0.22) for k, f in enumerate(rng.uniform(1900, 5200, 11))]
    E["ice_1"] = verb(mixdown((band(noise(0.25), 2200, 10000) * env(0.25, 0.001, 0.05), 0, 0.8), (tone(glide(240, 90, 0.2), 0.2) * env(0.2, 0.001, 0.05), 0, 0.6), *shards), 0.8, 0.3, 9000)
    E["ice_2"] = verb(mixdown((sweep(noise(0.5), 1800, 7000, 0.5) * env(0.5, 0.12, 0.13), 0, 0.5), *[(s, t + 0.15, g) for s, t, g in shards]), 0.9, 0.35, 9000)
    for i in range(2):
        z = noise(0.35) * (np.abs(low(noise(0.35), 90)) > 0.06)
        cl = drive(high(z, 700) * env(0.35, 0.001, 0.07), 2.5)
        rum = low(noise(1.7), 190) * env(1.7, 0.05, 0.42) * (1 + 0.6 * np.sin(2 * np.pi * (5 + i * 2) * T(1.7)))
        E["thunder_%d" % (i + 1)] = verb(mixdown((cl, 0, 0.8), (cl[::-1] * 0.5, 0.06 + i * 0.03, 0.4), (boom(0.9, 110, 0.16, 2400), 0.03, 0.9), (norm(rum), 0.06, 0.9)), 1.6, 0.32, 2600)
    E["dark"] = verb(mixdown((boom(1.3, 78, 0.34, 700), 0.18, 1), (sweep(noise(0.45), 260, 1500, 0.7)[::-1] * np.linspace(0, 1, int(0.45 * SR)) ** 2, 0, 0.6), (tone(glide(92, 61, 1.4) * (1 + 0.02 * np.sin(2 * np.pi * 6 * T(1.4))), 1.4) * env(1.4, 0.2, 0.4), 0.1, 0.5)), 1.6, 0.45, 1800)
    E["holy"] = verb(mixdown(*[(metal_hit((f, f * 2.01, f * 3.02), 1.3, 3.0, 1.2), i * 0.05, 0.3) for i, f in enumerate((523, 659, 784, 1046, 1318))], (sweep(noise(0.9), 2500, 8000, 0.4) * env(0.9, 0.2, 0.25), 0, 0.15)), 1.6, 0.45, 7000)
    E["wind"] = verb(sweep(noise(0.7), 500, 2400, 0.55) * np.sin(np.pi * np.linspace(0, 1, int(0.7 * SR)) ** 0.6) ** 1.5 * (1 + 0.4 * np.sin(2 * np.pi * 11 * T(0.7))), 0.6, 0.2)
    gr = low(noise(1.3) * (rng.random(int(1.3 * SR)) > 0.90), 1400) * env(1.3, 0.01, 0.35)
    E["earth"] = verb(mixdown((boom(1.3, 70, 0.30, 800), 0, 1), (norm(gr), 0.03, 0.9), (norm(low(noise(1.4), 120) * env(1.4, 0.05, 0.5)), 0, 0.7)), 1.2, 0.25, 1500)
    bub = [(tone(glide(f, f * 2.2, 0.09), 0.09) * env(0.09, 0.008, 0.03), rng.random() * 0.45, 0.35) for f in rng.uniform(240, 700, 16)]
    E["poison"] = verb(mixdown((sweep(noise(0.5), 1400, 420, 0.8) * env(0.5, 0.005, 0.12), 0, 0.7), *bub), 0.5, 0.2, 2500)
    E["water"] = verb(mixdown((sweep(noise(0.9), 3000, 500, 1.0) * env(0.9, 0.01, 0.22), 0, 1), (tone(glide(130, 55, 0.3), 0.3) * env(0.3, 0.002, 0.08), 0, 0.7), *bub), 0.8, 0.25, 3500)
    E["slash_big"] = verb(mixdown((sweep(noise(0.5), 6500, 900, 0.7) * env(0.5, 0.004, 0.11), 0.03, 1), (metal_hit((2300, 3710, 5200), 0.7, 9), 0.02, 0.25), (tone(glide(210, 55, 0.3), 0.3) * env(0.3, 0.002, 0.07), 0.03, 0.8)), 0.9, 0.3, 6000)
    E["arrows"] = mixdown(*[(E["bow_1"], k * 0.055 + rng.random() * 0.02, 0.5) for k in range(7)])
    # pendukung
    E["heal"] = verb(mixdown(*[(tone(f, 0.9) * env(0.9, 0.03, 0.22), i * 0.09, 0.32) for i, f in enumerate((523, 659, 784, 1046, 1318))], (band(noise(0.9), 5000, 11000) * env(0.9, 0.3, 0.2), 0, 0.04)), 1.2, 0.45, 8000)
    E["buff"] = verb(mixdown((sweep(noise(0.7), 400, 3800, 0.5) * env(0.7, 0.25, 0.14), 0, 0.6), *[(tone(f, 0.7) * env(0.7, 0.02, 0.17), 0.10 + i * 0.05, 0.32) for i, f in enumerate((392, 587, 784, 1175))]), 0.9, 0.35)
    E["charge"] = mixdown((tone(glide(90, 420, 0.9) * (1 + 0.015 * np.sin(2 * np.pi * 13 * T(0.9))), 0.9) * np.linspace(0, 1, int(0.9 * SR)) ** 1.6, 0, 0.5), (sweep(noise(0.9), 300, 4200, 0.5) * np.linspace(0, 1, int(0.9 * SR)) ** 2, 0, 0.7))
    E["summon"] = verb(mixdown((E["charge"][:int(0.6 * SR)], 0, 0.5), (metal_hit((196, 392, 523, 987), 1.6, 2.4, 1.5), 0.5, 0.5), (boom(0.8, 90, 0.2, 900), 0.5, 0.6)), 1.6, 0.4, 4000)
    E["portal"] = verb(mixdown((sweep(noise(1.5), 220, 2600, 0.5) * np.sin(np.pi * np.linspace(0, 1, int(1.5 * SR))) ** 1.5, 0, 0.8), (tone(glide(140, 560, 1.5) * (1 + 0.03 * np.sin(2 * np.pi * 7 * T(1.5))), 1.5) * np.sin(np.pi * np.linspace(0, 1, int(1.5 * SR))) ** 2, 0, 0.35), (metal_hit((784, 1175, 1568), 1.0, 4), 0.95, 0.2)), 1.6, 0.4, 5000)
    # gerak
    E["dash"] = sweep(noise(0.30), 420, 1900, 0.9) * np.sin(np.pi * np.linspace(0, 1, int(0.30 * SR)) ** 0.5) ** 2
    E["jump"] = sweep(noise(0.20), 350, 1000, 0.9) * env(0.20, 0.03, 0.05)
    E["land"] = mixdown((tone(glide(120, 48, 0.12), 0.12) * env(0.12, 0.001, 0.035), 0, 1), (low(noise(0.14), 1600) * env(0.14, 0.002, 0.03), 0, 0.6))
    E["flap"] = sweep(noise(0.32), 190, 620, 1.0) * np.sin(np.pi * np.linspace(0, 1, int(0.32 * SR))) ** 2
    for i in range(3):
        E["step_stone_%d" % (i + 1)] = mixdown((tone(glide(210 - i * 25, 90, 0.05), 0.05) * env(0.05, 0.001, 0.012), 0, 0.8), (band(noise(0.06), 900 + i * 200, 4200) * env(0.06, 0.001, 0.010), 0, 0.5), (band(noise(0.08), 1500, 5000) * env(0.08, 0.01, 0.016), 0.03, 0.18))
        g = band(noise(0.16), 900 + i * 150, 5200) * env(0.16, 0.012, 0.03) * (0.5 + 0.5 * np.abs(low(noise(0.16), 120)) / 0.1)
        E["step_grass_%d" % (i + 1)] = mixdown((g, 0, 0.5), (tone(glide(130, 70, 0.05), 0.05) * env(0.05, 0.002, 0.014), 0, 0.5))
    # antarmuka
    E["ui_tap"] = mixdown((tone(glide(1500, 1150, 0.05), 0.05) * env(0.05, 0.001, 0.011), 0, 0.7), (tone(2900, 0.04) * env(0.04, 0.001, 0.007), 0, 0.25))
    E["ui_open"] = verb(mixdown(*[(tone(f, 0.25) * env(0.25, 0.004, 0.06), i * 0.045, 0.4) for i, f in enumerate((880, 1318, 1760))]), 0.5, 0.25)
    E["ui_close"] = verb(mixdown(*[(tone(f, 0.22) * env(0.22, 0.004, 0.05), i * 0.045, 0.4) for i, f in enumerate((1318, 880))]), 0.4, 0.2)
    E["coin"] = verb(mixdown((metal_hit((2350, 3920, 5600), 0.5, 13), 0, 0.5), (metal_hit((2790, 4650, 6400), 0.6, 11), 0.07, 0.5)), 0.3, 0.12, 9000)
    E["item"] = verb(mixdown(*[(tone(f, 0.4) * env(0.4, 0.003, 0.09), i * 0.07, 0.4) for i, f in enumerate((988, 1318, 1976))]), 0.6, 0.3)
    E["quest"] = verb(mixdown(*[(metal_hit((f, f * 2, f * 3), 0.9, 5, 1.0), t, 0.3) for f, t in ((587, 0), (784, 0.13), (988, 0.26), (1175, 0.42), (784, 0.42))]), 1.0, 0.35)
    brass = lambda f, d: low(np.sign(tone(f, d)) * 0.3 + tone(f, d) + 0.5 * tone(2 * f, d) + 0.35 * tone(3 * f, d), 3200) * env(d, 0.03, d * 0.5)
    E["level"] = verb(mixdown(*[(brass(f, d), t, 0.28) for f, d, t in ((392, 0.18, 0), (523, 0.18, 0.15), (659, 0.18, 0.30), (784, 1.1, 0.45), (1046, 1.1, 0.45), (523, 1.1, 0.45))], *[(metal_hit((f, f * 2.01), 1.0, 4), 0.45 + i * 0.07, 0.14) for i, f in enumerate((1568, 2093, 2637, 3136))]), 1.4, 0.35)
    E["victory"] = verb(mixdown(*[(brass(f, d), t, 0.24) for f, d, t in ((392, 0.2, 0), (392, 0.12, 0.24), (392, 0.12, 0.38), (523, 0.5, 0.52), (659, 0.5, 0.52), (466, 0.5, 1.02), (587, 0.5, 1.02), (698, 0.5, 1.02), (523, 1.6, 1.52), (659, 1.6, 1.52), (784, 1.6, 1.52), (1046, 1.6, 1.52))], (boom(1.0, 90, 0.25, 900), 0.52, 0.5), (boom(1.2, 80, 0.3, 900), 1.52, 0.6)), 1.8, 0.35)
    E["down"] = verb(mixdown(*[(low(tone(f, 1.0) + 0.4 * tone(2 * f, 1.0), 1500) * env(1.0, 0.04, 0.3), t, 0.4) for f, t in ((392, 0), (370, 0.28), (311, 0.56), (196, 0.9))], (boom(1.4, 60, 0.4, 400), 0.9, 0.6)), 1.8, 0.45, 2500)
    E["error"] = mixdown((low(np.sign(tone(185, 0.12)), 1400) * env(0.12, 0.004, 0.06), 0, 0.5), (low(np.sign(tone(147, 0.18)), 1200) * env(0.18, 0.004, 0.07), 0.11, 0.5))
    for i in range(2):
        E["anvil_%d" % (i + 1)] = verb(mixdown((metal_hit((880 + i * 70, 2140 + i * 90, 3390, 5120, 7000), 1.1, 5.0), 0, 0.5), (band(noise(0.04), 1500, 9000) * env(0.04, 0.0005, 0.008), 0, 0.8), (tone(glide(240, 90, 0.08), 0.08) * env(0.08, 0.001, 0.02), 0, 0.6)), 0.8, 0.22, 7000)
    E["enh_win"] = verb(mixdown((E["anvil_1"], 0, 0.7), (E["charge"][-int(0.35 * SR):], 0.05, 0.4), *[(metal_hit((f, f * 2.01, f * 3.0), 1.2, 3.5, 1.2), 0.38 + i * 0.06, 0.25) for i, f in enumerate((784, 988, 1175, 1568, 1976))]), 1.4, 0.4, 7000)
    E["enh_fail"] = verb(mixdown((E["anvil_2"], 0, 0.7), (drive(band(noise(0.5), 700, 5000) * env(0.5, 0.002, 0.07), 2), 0.28, 0.7), (tone(glide(220, 95, 0.7), 0.7) * env(0.7, 0.01, 0.2), 0.30, 0.5)), 0.9, 0.3, 3000)
    siz = high(noise(1.6) * (0.5 + 0.5 * (rng.random(int(1.6 * SR)) > 0.97)), 2600) * env(1.6, 0.15, 0.7)
    E["cook"] = mixdown((norm(siz), 0, 0.5), *[(tone(glide(f, f * 1.9, 0.07), 0.07) * env(0.07, 0.006, 0.025), rng.random() * 1.2, 0.25) for f in rng.uniform(260, 620, 14)])
    E["door"] = verb(mixdown((boom(1.2, 62, 0.3, 500), 0.5, 0.9), (band(noise(0.9) * (0.6 + 0.4 * np.sin(2 * np.pi * 17 * T(0.9))), 90, 420) * np.linspace(0.2, 1, int(0.9 * SR)), 0, 0.8)), 1.8, 0.4, 1200)
    E["warn"] = verb(mixdown((tone(740, 0.16) * env(0.16, 0.005, 0.07), 0, 0.5), (tone(1108, 0.26) * env(0.26, 0.005, 0.10), 0.12, 0.5)), 0.5, 0.25)
    for k, v in E.items():
        if want("sfx_" + k):
            save("sfx_" + k, v)


# ------------------------------------------------------------------------------------------------ roars

def fd(name):
    x, sr = sf.read(os.path.join(FD, name + ".wav"))
    x = x if x.ndim == 1 else x.mean(1)
    x = resample_poly(x - x.mean(), SR, sr)
    return norm(x, 1.0)


def rate(x, k):
    """Play at speed k (lower = deeper and longer)."""
    n = int(len(x) / k)
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x)


def follow(x, f=18):
    return np.clip(sosfiltfilt(butter(2, f, "lowpass", fs=SR, output="sos"), np.abs(x)), 0, None)


def roar(layers, sub=70.0, gravel=0.5, rev=1.6, mix=0.35, k=1.7, dark=3200):
    """Layers [(sample, speed, gain, start)] glued together, with a breath of noise and a sub tone that follow the voice."""
    x = mixdown(*[(rate(fd(n), sp), st, g) for n, sp, g, st in layers])
    e = follow(x)
    e = e / e.max()
    t = np.arange(len(x)) / SR
    nz = rng.normal(0, 1, len(x))
    am = 0.6 + 0.4 * np.sign(np.sin(2 * np.pi * (31 + 6 * np.sin(t * 3)) * t))
    y = norm(x, 1) + gravel * band(nz, 250, 3800) * e * am * 0.5 + 0.7 * np.sin(2 * np.pi * np.cumsum(sub * (1 - 0.3 * np.linspace(0, 1, len(x)))) / SR) * e
    return verb(drive(y, k), rev, mix, dark)


FAMILY = {
    # keluarga: (auman, geraman serang, kena, mati, nada dasar)
    "beast": (("dssgtsit", 0.62, "dscybsit", 0.9), ("dssgtatk", 0.8), ("dsdmpain", 0.95), ("dssgtdth", 0.8), 62),
    "demon": (("dscybsit", 0.72, "dsbrssit", 0.62), ("dsbrssit", 1.05), ("dsdmpain", 0.72), ("dsbrsdth", 0.72), 52),
    "ghost": (("dspesit", 0.6, "dsvilsit", 0.62), ("dsvilsit", 1.1), ("dspepain", 0.9), ("dspedth", 0.75), 84),
    "insect": (("dsbspsit", 0.72, "dskntsit", 1.3), ("dsbspact", 1.2), ("dspopain", 1.6), ("dsbspdth", 1.0), 90),
    "golem": (("dsmansit", 0.50, "dsbrssit", 0.5), ("dsmnpain", 0.62), ("dsmnpain", 0.8), ("dsmandth", 0.62), 44),
    "sea": (("dscacsit", 0.58, "dsmansit", 0.8), ("dscacsit", 1.15), ("dsdmpain", 1.25), ("dscacdth", 0.8), 66),
    "bird": (("dsvilsit", 1.25, "dssklatk", 0.75), ("dssklatk", 1.25), ("dsvipain", 1.35), ("dsvildth", 1.2), 110),
    "plant": (("dsbgsit1", 0.55, "dsbgact", 0.6), ("dsbgsit2", 0.8), ("dspopain", 0.75), ("dsbgdth1", 0.65), 70),
}


def roars():
    for fam, (r, a, h, d, sub) in FAMILY.items():
        if want("mob_" + fam):
            save("mob_%s_roar" % fam, roar([(r[0], r[1], 1.0, 0), (r[2], r[3], 0.7, 0.04), (r[0], r[1] * 0.74, 0.55, 0.02)], sub, 0.6), 0.92)
            save("mob_%s_atk" % fam, roar([(a[0], a[1], 1.0, 0)], sub * 1.3, 0.3, 0.5, 0.15, 1.4, 5000)[:int(1.0 * SR)], 0.85, fade=0.15)
            save("mob_%s_hurt" % fam, roar([(h[0], h[1], 1.0, 0)], sub * 1.5, 0.2, 0.4, 0.12, 1.3, 5000)[:int(0.6 * SR)], 0.8, fade=0.12)
            save("mob_%s_die" % fam, roar([(d[0], d[1], 1.0, 0)], sub, 0.35, 0.9, 0.25, 1.5), 0.88)
    if want("mob_final"):
        # boss lantai: tiga suara berlapis dan gema panjang
        save("mob_final_roar", roar([("dscybsit", 0.5, 1.0, 0.05), ("dsbrssit", 0.48, 0.9, 0), ("dsmansit", 0.42, 0.7, 0.15), ("dskntsit", 0.55, 0.6, 0.35)], 40, 0.8, 3.0, 0.55, 2.2, 2600), 0.96)
        save("mob_final_die", roar([("dsbosdth", 0.6, 1.0, 0), ("dscybdth", 0.5, 0.8, 0.2), ("dsbrsdth", 0.5, 0.8, 0.5)], 38, 0.7, 3.2, 0.55, 2.0, 2400), 0.95)


# ------------------------------------------------------------------------------------------------ voices

SPEAK = {"m1": ("am_michael", 1.22, 1.00), "m2": ("am_puck", 1.16, 0.97), "m3": ("jm_kumo", 1.12, 0.96), "f1": ("jf_alpha", 1.16, 1.03), "f2": ("af_heart", 1.20, 1.02), "f3": ("bf_isabella", 1.18, 1.0)}
LINES = {
    "atk": ["hˈɑ!", "hjˈɑː!", "tˈɛɪ!", "sˈɛj!", "hˈʌ!", "jˈɑ!"],
    "skill": ["hˈɑːːː!", "jˈɑːːː!", "ɹˈɑːːː!", "hˈiːː jˈɑːː!"],
    "say": ["tˈeɪk ðˈɪs!", "hˈɪɹ aɪ ɡˈoʊ!", "ɪts ˈoʊvɚ!", "nˈaʊ!"],
    "hurt": ["ˈʌɡ!", "ˈɑ!", "ˈʊh!"],
    "jump": ["hˈʌp!", "hˈɑ!"],
    "die": ["ˈʌːːɡ..."],
}


def shout(x, sr, pitch, formant, force, breath):
    """Reshape plain speech into an effortful shout."""
    import pyworld as pw
    x = np.ascontiguousarray(x, dtype=np.float64)
    f0, t = pw.harvest(x, sr, f0_floor=70, f0_ceil=600)
    sp = pw.cheaptrick(x, f0, t, sr)
    ap = pw.d4c(x, f0, t, sr)
    n = len(f0)
    u = np.linspace(0, 1, n)
    voiced = f0 > 0
    med = np.median(f0[voiced]) if voiced.any() else 150.0
    # rising attack, falling end, less melody than speech, slight roughness
    contour = 1.0 + 0.30 * force * np.sin(np.pi * np.clip(u * 1.15, 0, 1)) - 0.18 * u
    f = np.where(voiced, (med * 0.6 + f0 * 0.4) * pitch * contour * (1 + 0.012 * rng.normal(0, 1, n)), 0)
    k = sp.shape[1]
    w = np.arange(k) / formant
    sp2 = np.array([np.interp(w, np.arange(k), s) for s in sp])
    fr = np.linspace(0, sr / 2, k)
    tilt = 10 ** ((force * 9.0 * np.clip(np.log2(np.maximum(fr, 200) / 700), -1, 2.2)) / 10)
    sp2 = sp2 * tilt
    ap2 = np.clip(ap + breath * (fr / (sr / 2)) ** 0.5, 0, 1)
    y = pw.synthesize(f, sp2, ap2, sr)
    return y


def voices():
    from kokoro_onnx import Kokoro
    k = Kokoro(os.path.join(TTS, "m.onnx"), os.path.join(TTS, "v.bin"))
    for who, (voice, pitch, formant) in SPEAK.items():
        if not want("vo_" + who):
            continue
        for kind, lines in LINES.items():
            for i, p in enumerate(lines):
                x, sr = k.create(p, voice=voice, speed={"atk": 1.35, "hurt": 1.35, "jump": 1.5, "skill": 0.75, "die": 0.8, "say": 1.12}[kind], is_phonemes=True, trim=True)
                force = {"atk": 0.85, "skill": 1.0, "say": 0.7, "hurt": 0.5, "jump": 0.5, "die": 0.3}[kind]
                y = shout(x, sr, pitch * {"die": 0.9, "hurt": 1.05}.get(kind, 1.0), formant, force, 0.18 if kind in ("hurt", "die", "jump") else 0.10)
                y = resample_poly(y, 4, 3) if sr == 24000 else y
                y = high(y, 110)
                # trim the silence and keep the attack immediate
                e = follow(y, 30)
                on = np.argmax(e > e.max() * 0.08)
                off = len(e) - np.argmax(e[::-1] > e.max() * 0.05)
                y = y[max(0, on - int(0.012 * SR)):off]
                if kind in ("atk", "jump", "hurt"):
                    m = int(0.42 * SR)
                    if len(y) > m:
                        y = y[:m] * np.minimum(1, np.linspace(6, 0, m))
                # even loudness, a little grit
                g = follow(y, 9) + 0.12 * follow(y, 9).max()
                y = drive(y / g ** 0.45, 1.5)
                save("vo_%s_%s_%d" % (who, kind, i + 1), verb(y, 0.35, 0.10, 5000), 0.85, 3)


# ------------------------------------------------------------------------------------------------ ambience (seamless loops)

def loop(x, fade=2.0):
    n = int(fade * SR)
    a, b = x[:n], x[-n:]
    r = np.linspace(0, 1, n)
    x = x[n:].copy()
    x[-n:] = b * np.sqrt(1 - r) + a * np.sqrt(r)
    return x


def slow(sec, f, lo, hi):
    """Slow random curve between lo and hi."""
    p = rng.random(int(sec * f) + 4)
    c = np.interp(np.linspace(0, len(p) - 1, int(sec * SR)), np.arange(len(p)), p)
    return lo + (hi - lo) * sosfiltfilt(butter(1, f, "lowpass", fs=SR, output="sos"), c)


def chirp(f, n, gap, bend):
    out = []
    for i in range(n):
        d = 0.05 + rng.random() * 0.05
        out.append((tone(glide(f * (1 + bend * rng.random()), f, d), d) * np.sin(np.pi * np.linspace(0, 1, int(d * SR))) ** 1.5, i * gap, 1.0))
    return mixdown(*out)


def ambience():
    D = 26.0
    wind = lambda lo, hi, a, b: (band(noise(D), lo, hi, 1) * slow(D, 0.5, a, b) + band(noise(D), lo * 2, hi * 2.2, 1) * slow(D, 0.7, 0, b * 0.5))
    A = {}
    birds = [(chirp(rng.uniform(2300, 5200), rng.integers(2, 7), rng.uniform(0.09, 0.17), rng.uniform(0.1, 0.5)), rng.uniform(0.5, D - 2), rng.uniform(0.02, 0.09)) for _ in range(26)]
    A["padang"] = mixdown((norm(wind(250, 900, 0.3, 1.0)), 0, 0.5), *birds)
    A["hutan"] = mixdown((norm(wind(400, 1500, 0.3, 0.8)), 0, 0.28), *birds, *[(chirp(rng.uniform(900, 1500), 3, 0.25, 0.1), rng.uniform(0.5, D - 2), 0.06) for _ in range(6)], (norm(band(noise(D), 4200, 5200) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 9 * T(D)))) * slow(D, 0.3, 0, 1)), 0, 0.05))
    wave = np.zeros(int(D * SR))
    for i in range(5):
        p = (T(D) / (D - 2.0) * 4 + i * 0.27) % 1.0
        wave += low(noise(D), 900 + 400 * i, 1) * np.where(p < 0.35, (p / 0.35) ** 2, np.exp(-(p - 0.35) * 5)) * (0.5 if i % 2 else 1)
    A["laut"] = mixdown((norm(wave), 0, 0.8), (norm(high(wave, 2500)), 0, 0.15), *[(chirp(1500, 3, 0.28, 0.35), t, 0.04) for t in (6.2, 15.5)])
    A["gersang"] = norm(wind(140, 620, 0.25, 1.0)) * 0.8
    crack = high(noise(D) * (rng.random(int(D * SR)) > 0.9994), 500)
    A["bara"] = mixdown((norm(low(noise(D), 130) * slow(D, 0.8, 0.4, 1)), 0, 0.7), (norm(crack), 0, 0.5), (norm(wind(160, 500, 0.2, 0.7)), 0, 0.25))
    drip = [(tone(glide(f, f * 1.5, 0.05), 0.05) * env(0.05, 0.002, 0.016), rng.uniform(0.3, D - 2), rng.uniform(0.08, 0.22)) for f in rng.uniform(900, 2100, 15)]
    A["gua"] = verb(mixdown((norm(low(noise(D), 170) * slow(D, 0.3, 0.3, 1)), 0, 0.5), *drip), 2.6, 0.7, 3000)[:int(D * SR)]
    rain = mixdown((norm(band(noise(D), 1200, 9000, 1)), 0, 0.45), (norm(high(noise(D) * (rng.random(int(D * SR)) > 0.996), 1500)), 0, 0.5), (norm(wind(160, 600, 0.2, 0.9)), 0, 0.3))
    A["hujan"] = rain
    mur = sum(band(noise(D), f, f * 1.25, 1) * np.clip(slow(D, 3.5, -0.5, 1), 0, 1) for f in (260, 420, 600, 900, 1400))
    A["kota"] = mixdown((norm(mur), 0, 0.22), (norm(wind(250, 900, 0.3, 0.7)), 0, 0.2), *[(x, t, g * 0.8) for x, t, g in birds[:14]], *[(metal_hit((1900, 3100, 4600), 0.5, 12), t, 0.02) for t in (4.1, 4.9, 5.7, 17.3, 18.1)])
    for k, v in A.items():
        if want("amb_" + k):
            save("amb_" + k, loop(v), 0.6, 1.5, 0.0005)


def want(name):
    return not ONLY or name.startswith(ONLY)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    os.makedirs("/tmp/mus", exist_ok=True)
    sfx()
    roars()
    ambience()
    voices()
