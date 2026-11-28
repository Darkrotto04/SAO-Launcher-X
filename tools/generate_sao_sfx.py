#!/usr/bin/env python3
"""
generate_sao_sfx.py
===================
Synthesizer efek suara bergaya "Aincrad Cardinal System" untuk SAO Launcher.

Hanya memakai library standar Python 3: wave, math, struct, random, argparse, os.

Output (44.1 kHz, 16-bit PCM, stereo secara default, --mono untuk mono):
  - sao_menu_open.wav    : arpeggio kristal naik (swipe down buka menu)
  - sao_click.wav        : denting kaca bernada tinggi (tekan tombol lingkaran)
  - sao_panel_slide.wav  : whoosh halus frekuensi tinggi (panel sub-menu terbuka)
  - sao_alert.wav        : dua nada peringatan (pop-up dialog)

Pemakaian:
  python3 tools/generate_sao_sfx.py                 # tulis ke app/src/main/res/raw/
  python3 tools/generate_sao_sfx.py --out ./sfx     # folder lain
  python3 tools/generate_sao_sfx.py --mono          # file mono
"""

import argparse
import math
import os
import random
import struct
import wave

SAMPLE_RATE = 44100
TWO_PI = 2.0 * math.pi
PEAK_TARGET = 0.89  # kira-kira -1 dBFS

# Rasio partial inharmonik khas lonceng/kaca (dibulatkan dari mode getar pelat/bell).
BELL_PARTIALS = (
    # (rasio frekuensi, amplitudo relatif, pengali decay)
    (1.000, 1.00, 1.00),
    (2.000, 0.45, 0.70),
    (2.756, 0.38, 0.55),
    (5.404, 0.20, 0.35),
    (8.933, 0.09, 0.22),
)

GLASS_PARTIALS = (
    (1.000, 1.00, 1.00),
    (2.320, 0.55, 0.60),
    (4.250, 0.30, 0.40),
    (6.630, 0.16, 0.25),
    (9.380, 0.07, 0.15),
)


# ---------------------------------------------------------------------------
# Utilitas buffer
# ---------------------------------------------------------------------------

def seconds_to_samples(seconds):
    return int(round(seconds * SAMPLE_RATE))


def new_stereo(duration_s):
    n = seconds_to_samples(duration_s)
    return [0.0] * n, [0.0] * n


def pan_gains(pan):
    """Constant-power panning. pan -1 = kiri penuh, 0 = tengah, +1 = kanan penuh."""
    pan = max(-1.0, min(1.0, pan))
    angle = (pan + 1.0) * math.pi / 4.0
    return math.cos(angle), math.sin(angle)


def mix_mono_into(left, right, signal, start_s, pan=0.0, gain=1.0):
    gl, gr = pan_gains(pan)
    start = seconds_to_samples(start_s)
    limit = len(left)
    for i, value in enumerate(signal):
        idx = start + i
        if idx >= limit:
            break
        if idx < 0:
            continue
        left[idx] += value * gain * gl
        right[idx] += value * gain * gr


def mix_pan_sweep_into(left, right, signal, start_s, pan_from, pan_to, gain=1.0):
    start = seconds_to_samples(start_s)
    limit = len(left)
    total = max(1, len(signal) - 1)
    for i, value in enumerate(signal):
        idx = start + i
        if idx >= limit:
            break
        pan = pan_from + (pan_to - pan_from) * (i / total)
        gl, gr = pan_gains(pan)
        left[idx] += value * gain * gl
        right[idx] += value * gain * gr


# ---------------------------------------------------------------------------
# Generator dasar
# ---------------------------------------------------------------------------

def bell_tone(freq, duration_s, decay_s, partials=BELL_PARTIALS, attack_s=0.002,
              detune=0.0025, brightness=1.0):
    """Nada lonceng/kaca: jumlah partial inharmonik dengan decay eksponensial.
    Voice kedua sedikit di-detune untuk efek shimmer kristal."""
    n = seconds_to_samples(duration_s)
    attack_n = max(1, seconds_to_samples(attack_s))
    out = [0.0] * n
    nyquist = SAMPLE_RATE / 2.0
    for ratio, amp, decay_mul in partials:
        f = freq * ratio
        if f >= nyquist * 0.92:
            continue
        # Partial tinggi diredam sesuai brightness.
        a = amp * (brightness ** (ratio - 1.0)) if ratio > 1.0 else amp
        tau = max(0.005, decay_s * decay_mul)
        w1 = TWO_PI * f / SAMPLE_RATE
        w2 = TWO_PI * f * (1.0 + detune) / SAMPLE_RATE
        phase_offset = random.random() * TWO_PI
        for i in range(n):
            t = i / SAMPLE_RATE
            env = math.exp(-t / tau)
            if env < 1e-5:
                break
            s = math.sin(w1 * i + phase_offset) * 0.62 + math.sin(w2 * i) * 0.38
            out[i] += s * a * env
    for i in range(min(attack_n, n)):
        out[i] *= i / attack_n
    return out


def sine_glide(f_start, f_end, duration_s, amp=1.0, exponential=True):
    """Sine dengan pitch glide dan envelope sin (naik-turun halus)."""
    n = seconds_to_samples(duration_s)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        x = i / max(1, n - 1)
        if exponential:
            f = f_start * (f_end / f_start) ** x
        else:
            f = f_start + (f_end - f_start) * x
        phase += TWO_PI * f / SAMPLE_RATE
        env = math.sin(math.pi * x) ** 2
        out[i] = math.sin(phase) * env * amp
    return out


def noise_burst(duration_s, amp=1.0, decay_s=0.002):
    n = seconds_to_samples(duration_s)
    out = [0.0] * n
    prev = 0.0
    for i in range(n):
        white = random.uniform(-1.0, 1.0)
        hp = white - prev  # high-pass sederhana (first difference)
        prev = white
        out[i] = hp * amp * math.exp(-(i / SAMPLE_RATE) / decay_s)
    return out


def swept_bandpass_noise(duration_s, fc_start, fc_end, q=2.2, amp=1.0):
    """White noise melalui state-variable filter (Chamberlin) dengan center
    frequency yang di-sweep eksponensial. Menghasilkan 'whoosh'."""
    n = seconds_to_samples(duration_s)
    out = [0.0] * n
    low = 0.0
    band = 0.0
    damp = 1.0 / q
    max_fc = SAMPLE_RATE / 6.2  # batas stabil SVF Chamberlin
    for i in range(n):
        x = i / max(1, n - 1)
        fc = min(max_fc, fc_start * (fc_end / fc_start) ** x)
        f = 2.0 * math.sin(math.pi * fc / SAMPLE_RATE)
        inp = random.uniform(-1.0, 1.0)
        low += f * band
        high = inp - low - damp * band
        band += f * high
        # Envelope: naik cepat (30%), turun halus.
        if x < 0.3:
            env = math.sin((x / 0.3) * math.pi / 2.0) ** 2
        else:
            env = math.cos(((x - 0.3) / 0.7) * math.pi / 2.0) ** 2
        out[i] = band * env * amp
    return out


# ---------------------------------------------------------------------------
# Reverb Schroeder (comb paralel + allpass seri) untuk ruang "kristal"
# ---------------------------------------------------------------------------

def _comb(signal, delay_n, feedback, damping):
    buf = [0.0] * delay_n
    out = [0.0] * len(signal)
    idx = 0
    filt = 0.0
    for i, x in enumerate(signal):
        y = buf[idx]
        filt = y * (1.0 - damping) + filt * damping
        buf[idx] = x + filt * feedback
        out[i] = y
        idx += 1
        if idx >= delay_n:
            idx = 0
    return out


def _allpass(signal, delay_n, gain):
    buf = [0.0] * delay_n
    out = [0.0] * len(signal)
    idx = 0
    for i, x in enumerate(signal):
        b = buf[idx]
        y = -x * gain + b
        buf[idx] = x + b * gain
        out[i] = y
        idx += 1
        if idx >= delay_n:
            idx = 0
    return out


def schroeder_reverb(signal, room=1.0, feedback=0.74, damping=0.25, spread=1.0):
    comb_ms = (29.7, 37.1, 41.1, 43.7)
    allpass_ms = (5.0, 1.7)
    acc = [0.0] * len(signal)
    for ms in comb_ms:
        d = max(1, int(ms * room * spread * SAMPLE_RATE / 1000.0))
        c = _comb(signal, d, feedback, damping)
        for i in range(len(acc)):
            acc[i] += c[i] * 0.25
    for ms in allpass_ms:
        d = max(1, int(ms * spread * SAMPLE_RATE / 1000.0))
        acc = _allpass(acc, d, 0.7)
    return acc


def apply_stereo_reverb(left, right, wet=0.25, room=1.0, feedback=0.74):
    wl = schroeder_reverb(left, room=room, feedback=feedback, spread=1.0)
    wr = schroeder_reverb(right, room=room, feedback=feedback, spread=1.071)
    dry = 1.0 - wet * 0.5
    out_l = [left[i] * dry + wl[i] * wet for i in range(len(left))]
    out_r = [right[i] * dry + wr[i] * wet for i in range(len(right))]
    return out_l, out_r


# ---------------------------------------------------------------------------
# Finishing & penulisan WAV
# ---------------------------------------------------------------------------

def remove_dc(signal):
    if not signal:
        return signal
    mean = sum(signal) / len(signal)
    return [s - mean for s in signal]


def finalize(left, right, fade_out_s=0.015):
    left = remove_dc(left)
    right = remove_dc(right)
    peak = max(max(abs(s) for s in left), max(abs(s) for s in right), 1e-9)
    gain = PEAK_TARGET / peak
    n = len(left)
    fade_n = min(n, seconds_to_samples(fade_out_s))
    fade_in_n = min(n, 32)  # cegah klik di sampel pertama
    for i in range(n):
        g = gain
        if i < fade_in_n:
            g *= i / fade_in_n
        if i >= n - fade_n:
            g *= (n - 1 - i) / max(1, fade_n)
        left[i] *= g
        right[i] *= g
    return left, right


def write_wav(path, left, right, mono=False):
    channels = 1 if mono else 2
    frames = bytearray()
    for l, r in zip(left, right):
        if mono:
            v = max(-1.0, min(1.0, (l + r) * 0.5 * 1.25))
            frames += struct.pack('<h', int(round(v * 32767)))
        else:
            vl = max(-1.0, min(1.0, l))
            vr = max(-1.0, min(1.0, r))
            frames += struct.pack('<hh', int(round(vl * 32767)), int(round(vr * 32767)))
    with wave.open(path, 'wb') as wf:
        wf.setnchannels(channels)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        wf.writeframes(bytes(frames))


# ---------------------------------------------------------------------------
# Desain tiap efek suara
# ---------------------------------------------------------------------------

def note(name):
    """Konversi nama nada (mis. 'E6', 'G#6') ke frekuensi Hz (A4 = 440)."""
    names = {'C': -9, 'C#': -8, 'D': -7, 'D#': -6, 'E': -5, 'F': -4,
             'F#': -3, 'G': -2, 'G#': -1, 'A': 0, 'A#': 1, 'B': 2}
    pitch = name[:-1]
    octave = int(name[-1])
    semis = names[pitch] + (octave - 4) * 12
    return 440.0 * (2.0 ** (semis / 12.0))


def make_menu_open():
    """Arpeggio kristal naik E-mayor + sweep sine + percikan sparkle."""
    left, right = new_stereo(1.15)
    arpeggio = ('E6', 'G#6', 'B6', 'E7', 'G#7')
    step = 0.048
    for i, name in enumerate(arpeggio):
        f = note(name)
        tone = bell_tone(f, 0.75, decay_s=0.32 + 0.04 * i, brightness=0.85)
        pan = -0.55 + 1.1 * (i / (len(arpeggio) - 1))
        mix_mono_into(left, right, tone, 0.012 + i * step, pan=pan, gain=0.9 - i * 0.07)

    # Sapuan naik di bawah arpeggio.
    sweep = sine_glide(900.0, 3400.0, 0.28, amp=0.22)
    mix_pan_sweep_into(left, right, sweep, 0.0, -0.4, 0.4)

    # Sparkle: ping-ping kecil frekuensi sangat tinggi.
    rng = random.Random(7)
    for k in range(7):
        f = rng.uniform(4800.0, 8200.0)
        ping = bell_tone(f, 0.18, decay_s=0.05, partials=GLASS_PARTIALS[:3], brightness=0.6)
        mix_mono_into(left, right, ping, 0.16 + k * 0.035 + rng.uniform(0.0, 0.015),
                      pan=rng.uniform(-0.8, 0.8), gain=0.12)

    left, right = apply_stereo_reverb(left, right, wet=0.32, room=1.1, feedback=0.76)
    return finalize(left, right, fade_out_s=0.08)


def make_click():
    """Denting kaca bersih bernada tinggi dengan decay cepat."""
    left, right = new_stereo(0.30)
    ping = bell_tone(note('C7'), 0.25, decay_s=0.075, partials=GLASS_PARTIALS,
                     attack_s=0.0008, detune=0.0015, brightness=0.95)
    mix_mono_into(left, right, ping, 0.0, pan=0.0, gain=1.0)
    upper = bell_tone(note('G7'), 0.12, decay_s=0.03, partials=GLASS_PARTIALS[:2],
                      attack_s=0.0005, brightness=0.8)
    mix_mono_into(left, right, upper, 0.0, pan=0.15, gain=0.35)
    transient = noise_burst(0.01, amp=0.35, decay_s=0.0012)
    mix_mono_into(left, right, transient, 0.0, pan=0.0, gain=1.0)
    left, right = apply_stereo_reverb(left, right, wet=0.16, room=0.6, feedback=0.6)
    return finalize(left, right, fade_out_s=0.03)


def make_panel_slide():
    """Whoosh noise band-pass yang naik, bergerak kanan ke kiri, + shimmer tipis."""
    left, right = new_stereo(0.42)
    whoosh = swept_bandpass_noise(0.30, 1600.0, 6800.0, q=2.4, amp=1.0)
    mix_pan_sweep_into(left, right, whoosh, 0.0, 0.6, -0.45, gain=1.0)
    shimmer = sine_glide(5200.0, 6400.0, 0.22, amp=0.06)
    mix_pan_sweep_into(left, right, shimmer, 0.05, 0.4, -0.3)
    tick = bell_tone(note('E7'), 0.12, decay_s=0.03, partials=GLASS_PARTIALS[:3], brightness=0.7)
    mix_mono_into(left, right, tick, 0.2, pan=-0.35, gain=0.18)
    left, right = apply_stereo_reverb(left, right, wet=0.18, room=0.7, feedback=0.62)
    return finalize(left, right, fade_out_s=0.05)


def alert_tone(freq, duration_s):
    """Nada alert: sine + harmonik ganjil lembut + lapisan bell, sustain pendek."""
    n = seconds_to_samples(duration_s)
    out = [0.0] * n
    w = TWO_PI * freq / SAMPLE_RATE
    attack = seconds_to_samples(0.006)
    hold = seconds_to_samples(0.11)
    for i in range(n):
        if i < attack:
            env = i / attack
        elif i < attack + hold:
            env = 1.0
        else:
            env = math.exp(-((i - attack - hold) / SAMPLE_RATE) / 0.09)
        s = (math.sin(w * i)
             + 0.28 * math.sin(3.0 * w * i)
             + 0.10 * math.sin(5.0 * w * i))
        out[i] = s * env * 0.6
    bell = bell_tone(freq * 2.0, duration_s, decay_s=0.18, brightness=0.7)
    for i in range(min(n, len(bell))):
        out[i] += bell[i] * 0.35
    return out


def make_alert():
    """Dua nada naik (B5 lalu F#6) seperti pop-up System Alert."""
    left, right = new_stereo(0.85)
    first = alert_tone(note('B5'), 0.45)
    second = alert_tone(note('F#6'), 0.55)
    mix_mono_into(left, right, first, 0.0, pan=-0.12, gain=0.9)
    mix_mono_into(left, right, second, 0.17, pan=0.12, gain=1.0)
    left, right = apply_stereo_reverb(left, right, wet=0.24, room=0.9, feedback=0.7)
    return finalize(left, right, fade_out_s=0.06)


# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------

def default_out_dir():
    here = os.path.dirname(os.path.abspath(__file__))
    return os.path.normpath(os.path.join(here, '..', 'app', 'src', 'main', 'res', 'raw'))


def main():
    parser = argparse.ArgumentParser(description='Generate SAO-style launcher SFX (.wav).')
    parser.add_argument('--out', default=default_out_dir(), help='Folder output (default: app/src/main/res/raw)')
    parser.add_argument('--mono', action='store_true', help='Tulis file mono, bukan stereo')
    parser.add_argument('--seed', type=int, default=1406, help='Seed acak agar hasil identik tiap run')
    args = parser.parse_args()

    random.seed(args.seed)
    os.makedirs(args.out, exist_ok=True)

    jobs = (
        ('sao_menu_open.wav', make_menu_open),
        ('sao_click.wav', make_click),
        ('sao_panel_slide.wav', make_panel_slide),
        ('sao_alert.wav', make_alert),
    )
    for filename, builder in jobs:
        left, right = builder()
        path = os.path.join(args.out, filename)
        write_wav(path, left, right, mono=args.mono)
        duration = len(left) / SAMPLE_RATE
        print(f'[Cardinal] {filename:<22} {duration:5.2f}s  {"mono" if args.mono else "stereo"}  -> {path}')
    print('[Cardinal] Semua efek suara selesai dibuat.')


if __name__ == '__main__':
    main()
