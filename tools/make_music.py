#!/usr/bin/env python3
"""Compose and render the background music of the 3D world.

All themes are original and written below as chords and melodies. They are played with the FluidR3 GM sound font
(MIT licence, package fluid-soundfont-gm) through FluidSynth, plus a synthesised gamelan (saron, bonang, gong).
Every track loops without a gap: it is rendered twice in a row and the second pass, which already carries the
reverb tail of the first, is kept.

Needs: fluidsynth, fluid-soundfont-gm, ffmpeg, pip: numpy scipy mido soundfile.
Run: python3 tools/make_music.py <out dir> [names]
"""
import os
import subprocess
import sys

import mido
import numpy as np
import soundfile as sf

SF2 = "/usr/share/sounds/sf2/FluidR3_GM.sf2"
SR = 44100
N = {"c": 0, "d": 2, "e": 4, "f": 5, "g": 7, "a": 9, "b": 11}
# General MIDI programs
PIANO, CELESTA, GLOCK, VIBES, MARIMBA, TUBULAR, HARP, TIMP = 0, 8, 9, 11, 12, 14, 46, 47
STR, SLOWSTR, TREM, PIZZ, VIOLIN, CELLO, BASS = 48, 49, 44, 45, 40, 42, 43
CHOIR, OOH, TRUMPET, TROMBONE, TUBA, HORN, BRASS = 52, 53, 56, 57, 58, 60, 61
OBOE, CLAR, FLUTE, PANF, SHAKU, KOTO, KALIMBA, TAIKO, TOM, PAD, NYLON = 68, 71, 73, 75, 77, 107, 108, 116, 117, 89, 24


def pitch(s):
    """'f#5' -> MIDI number."""
    k = N[s[0]]
    i = 1
    while s[i] in "#b":
        k += 1 if s[i] == "#" else -1
        i += 1
    return 12 * (int(s[i:]) + 1) + k


KIND = {"": (0, 4, 7), "m": (0, 3, 7), "7": (0, 4, 7, 10), "m7": (0, 3, 7, 10), "M7": (0, 4, 7, 11), "sus": (0, 5, 7), "sus2": (0, 2, 7), "add": (0, 4, 7, 14), "madd": (0, 3, 7, 14), "dim": (0, 3, 6), "5": (0, 7)}


def chord(s):
    """'F#m7/C#' -> (bass pitch class, [pitch classes])."""
    s, _, b = s.partition("/")
    n = 2 if len(s) > 1 and s[1] in "#b" else 1
    pc = lambda x: (N[x[0].lower()] + x.count("#") - x[1:].count("b")) % 12
    r = pc(s[:n])
    return (pc(b) if b else r), [r + i for i in KIND[s[n:]]]


class Song:
    def __init__(self, bpm, beats=4):
        self.bpm, self.beats = bpm, beats
        self.ev = []          # (beat, length, note, velocity, channel)
        self.ch = {}          # name -> (channel, program, pan, volume)
        self.gam = []         # gamelan: (beat, kind, note, level)
        self.len = 0
        self.rng = np.random.default_rng(7)

    def inst(self, name, prog, pan=64, vol=90, rev=60):
        c = len(self.ch)
        self.ch[name] = (c if c < 9 else c + 1, prog, pan, vol, rev)

    def note(self, name, t, d, p, v):
        # tiny human timing and dynamics
        self.ev.append((t + abs(self.rng.normal(0, 0.008)), d, int(p), int(np.clip(v + self.rng.normal(0, 3), 1, 127)), self.ch[name][0]))

    def melody(self, name, bar, text, v=84, up=0, legato=0.97):
        """'f#5/1.5 a5/.5 r/1 | ...': note/length in beats; '|' is only for reading."""
        t = bar * self.beats
        for w in text.replace("|", " ").split():
            p, _, d = w.partition("/")
            d = float(d)
            if p != "r":
                # longer notes and high notes sing a little louder
                self.note(name, t, d * legato, pitch(p) + up, v + min(d, 3) * 3)
            t += d
        return (t / self.beats) - bar

    def pad(self, name, bar, chords, lo=52, v=58, each=1.0):
        for i, c in enumerate(chords):
            _, pcs = chord(c)
            for p in pcs:
                q = lo + (p - lo) % 12
                self.note(name, (bar + i * each) * self.beats, self.beats * each * 1.02, q, v)

    def bass(self, name, bar, chords, pat=((0, 4),), lo=36, v=72, each=1.0):
        for i, c in enumerate(chords):
            b, pcs = chord(c)
            for st in pat:
                t, d = st[0], st[1]
                add = st[2] if len(st) > 2 else 0
                self.note(name, (bar + i * each) * self.beats + t, d * 0.95, lo + (b - lo) % 12 + add, v)

    def arp(self, name, bar, chords, pat, step=0.5, lo=57, v=58, each=1.0, hold=1.6):
        """`pat` = indexes into the chord tones stacked upwards; None = rest."""
        for i, c in enumerate(chords):
            _, pcs = chord(c)
            base = sorted(lo + (p - lo) % 12 for p in pcs)
            tones = base + [x + 12 for x in base] + [x + 24 for x in base]
            n = int(round(self.beats * each / step))
            for k in range(n):
                q = pat[k % len(pat)]
                if q is not None:
                    self.note(name, (bar + i * each) * self.beats + k * step, step * hold, tones[q], v + (8 if k % int(1 / step * 2 if step < 1 else 2) == 0 else 0))

    def hits(self, name, bar, bars, pat, v=80):
        """`pat` = [(beat, note, accent)], repeated every bar."""
        for b in range(bars):
            for t, p, a in pat:
                self.note(name, (bar + b) * self.beats + t, 0.5, p, v * a)

    def gamelan(self, bar, chords, kind="saron", step=1.0, lo=62, level=0.5, pat=(0, 1, 2, 1), each=1.0):
        for i, c in enumerate(chords):
            _, pcs = chord(c)
            base = sorted(lo + (p - lo) % 12 for p in pcs[:3])
            tones = base + [x + 12 for x in base]
            for k in range(int(round(self.beats * each / step))):
                q = pat[k % len(pat)]
                if q is not None:
                    self.gam.append(((bar + i * each) * self.beats + k * step, kind, tones[q], level * (1.15 if k % 4 == 0 else 0.9)))

    def gong(self, bars, note=38, level=0.9):
        for b in bars:
            self.gam.append((b * self.beats, "gong", note, level))

    # ---- rendering
    def render(self, name, out, gain=0.55, lufs=-17.0, quality=2.5):
        L = self.len * self.beats
        mid = mido.MidiFile(ticks_per_beat=480)
        tr = mido.MidiTrack()
        mid.tracks.append(tr)
        tr.append(mido.MetaMessage("set_tempo", tempo=mido.bpm2tempo(self.bpm)))
        for c, prog, pan, vol, rev in self.ch.values():
            if prog >= 0:
                tr.append(mido.Message("program_change", channel=c, program=prog))
            for cc, val in ((7, vol), (10, pan), (91, rev), (93, 20)):
                tr.append(mido.Message("control_change", channel=c, control=cc, value=val))
        msgs = []
        for rep in range(2):
            for t, d, p, v, c in self.ev:
                a = (t + rep * L) * 480
                msgs.append((a, 1, mido.Message("note_on", channel=c, note=p, velocity=v)))
                msgs.append((a + d * 480, 0, mido.Message("note_off", channel=c, note=p)))
        msgs.sort(key=lambda m: (m[0], m[1]))
        now = 0
        for a, _, m in msgs:
            a = int(a)
            m.time = max(0, a - now)
            now = max(now, a)
            tr.append(m)
        mp, wp = "/tmp/mus/%s.mid" % name, "/tmp/mus/%s.wav" % name
        os.makedirs("/tmp/mus", exist_ok=True)
        mid.save(mp)
        subprocess.run(["fluidsynth", "-ni", "-g", str(gain), "-R", "1", "-C", "1", "-r", str(SR), "-o", "synth.reverb.room-size=0.82", "-o", "synth.reverb.level=0.75", "-o", "synth.reverb.damp=0.35", "-o", "synth.reverb.width=0.9",
                        "-o", "synth.polyphony=512", "-F", wp, SF2, mp], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        x, _ = sf.read(wp)
        ln = int(round(L * 60 / self.bpm * SR))
        need = ln * 2 + SR
        if len(x) < need:
            x = np.vstack([x, np.zeros((need - len(x), 2))])
        g = np.zeros((need + SR * 8, 2))
        for rep in range(2):
            for t, kind, p, lv in self.gam:
                s = metal(kind, p) * lv
                a = int((t + rep * L) * 60 / self.bpm * SR)
                pan = 0.5 + 0.18 * np.sin(p * 1.7)
                e = min(a + len(s), len(g))
                g[a:e, 0] += s[:e - a] * (1 - pan)
                g[a:e, 1] += s[:e - a] * pan
        x = x[:need] + room(g)[:need] * 0.34
        x = x[ln:ln * 2]
        # level: RMS of the louder half, soft limit
        rms = np.sqrt(np.mean(np.sort((x ** 2).mean(1))[len(x) // 2:])) + 1e-9
        x = x * (10 ** (lufs / 20) / rms)
        x = np.tanh(x * 0.95) / 0.95
        x *= min(1.0, 0.93 / np.abs(x).max())
        sf.write(wp, x, SR)
        # the encoder must not add silence: Vorbis keeps the exact sample count
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wp, "-ac", "2", "-ar", str(SR), "-c:a", "libvorbis", "-q:a", str(quality), os.path.join(out, "bgm_%s.ogg" % name)], check=True)
        print(name, "%.1f s" % (ln / SR), "peak %.2f" % np.abs(x).max(), "%d KB" % (os.path.getsize(os.path.join(out, "bgm_%s.ogg" % name)) // 1024))


_cache = {}


def metal(kind, p):
    """Gamelan keys and gongs: inharmonic partials with a slow beating pair (ombak)."""
    k = (kind, p)
    if k in _cache:
        return _cache[k]
    f = 440 * 2 ** ((p - 69) / 12)
    sec = {"saron": 2.6, "bonang": 1.7, "gong": 7.5, "slenthem": 4.0}[kind]
    t = np.arange(int(sec * SR)) / SR
    parts = {"saron": [(1, 1, 1.6), (2.76, 0.42, 3.6), (5.40, 0.20, 7), (8.9, 0.07, 14)], "bonang": [(1, 1, 2.6), (1.52, 0.30, 4), (2.9, 0.35, 6), (4.4, 0.16, 9)],
             "gong": [(1, 1, 0.55), (1.51, 0.5, 0.8), (1.99, 0.45, 0.9), (2.48, 0.25, 1.3), (3.2, 0.18, 1.8), (4.1, 0.1, 2.6)], "slenthem": [(1, 1, 0.9), (2.0, 0.16, 1.6), (2.76, 0.10, 3)]}[kind]
    beat = {"saron": 3.2, "bonang": 4.0, "gong": 1.3, "slenthem": 2.4}[kind]
    s = np.zeros_like(t)
    for r, a, dc in parts:
        s += a * np.exp(-dc * t) * (np.sin(2 * np.pi * f * r * t) + 0.5 * np.sin(2 * np.pi * (f * r + beat) * t))
    click = np.random.default_rng(p).normal(0, 1, len(t)) * np.exp(-t * 260) * (0.25 if kind != "gong" else 0.06)
    att = 1 - np.exp(-t * (900 if kind != "gong" else 90))
    s = (s * att + click) * np.clip((sec - t) * 4, 0, 1) * 0.5
    _cache[k] = s
    return s


def room(x):
    from scipy.signal import fftconvolve
    r = np.random.default_rng(3)
    t = np.arange(int(1.9 * SR)) / SR
    h = r.normal(0, 1, (len(t), 2)) * np.exp(-t * 3.4)[:, None]
    h = np.cumsum(h, 0) * 0.06 + h * 0.5
    h -= np.mean(h, 0)
    h /= np.sqrt((h ** 2).sum(0))
    return x + 0.34 * np.column_stack([fftconvolve(x[:, i], h[:, i])[:len(x)] for i in (0, 1)])


# ------------------------------------------------------------------------------------------------ themes

def kota():
    """Kota Sunda Land dan kota lantai bawah: hangat dan lapang."""
    s = Song(84)
    for a in (("harp", HARP, 50, 86), ("str", SLOWSTR, 64, 74), ("fl", FLUTE, 78, 96), ("vn", STR, 44, 78), ("bs", CELLO, 64, 82), ("hn", HORN, 52, 66), ("cel", CELESTA, 84, 62)):
        s.inst(*a)
    A = ["D", "A/C#", "Bm", "G", "D/F#", "G", "Em", "A"]
    B = ["G", "A", "F#m", "Bm", "G", "D/F#", "Em", "A"]
    mA = "f#5/1.5 a5/.5 b5/1 a5/1 | e5/1.5 f#5/.5 e5/1 c#5/1 | d5/1 f#5/1 b5/1.5 a5/.5 | b5/1 a5/.5 g5/.5 f#5/1 d5/1 | f#5/1 a5/1 d6/1.5 c#6/.5 | b5/1.5 a5/.5 g5/1 b5/1 | a5/.5 g5/.5 f#5/1 e5/1 g5/1 | f#5/.5 e5/.5 e5/2 r/1"
    mB = "b5/1.5 d6/.5 d6/2 | c#6/1.5 e6/.5 e6/1 c#6/1 | a5/1.5 c#6/.5 c#6/1 a5/1 | b5/2 f#5/2 | g5/1 b5/1 a5/1 g5/1 | f#5/1.5 g5/.5 a5/2 | g5/1 f#5/.5 e5/.5 f#5/1 g5/1 | a5/3 r/1"
    up = (0, 1, 2, 3, 4, 3, 2, 1)
    for b, ch in ((0, A), (8, A), (16, B), (24, A)):
        s.arp("harp", b, ch, up, 0.5, 50, 56)
        s.pad("str", b, ch, 52, 48)
        s.bass("bs", b, ch, ((0, 2.4), (2.5, 1.4, 7)) if b else ((0, 3.8),), 38, 62)
    s.melody("fl", 0, mA, 74)
    s.melody("vn", 8, mA, 74)
    s.pad("hn", 8, A, 50, 40)
    s.melody("fl", 16, mB, 82)
    s.melody("vn", 16, mB, 64, -12)
    s.melody("fl", 24, mA, 78)
    s.melody("cel", 24, mA, 60, 12)
    s.pad("hn", 24, A, 50, 44)
    s.gamelan(8, A, "bonang", 1.0, 62, 0.20, (0, 2, 1, 2))
    s.gamelan(16, B, "saron", 1.0, 62, 0.26, (0, None, 1, None))
    s.gamelan(24, A, "bonang", 0.5, 62, 0.17, (0, 2, 1, 2, 0, 2, 3, 2))
    s.gong((0, 8, 16, 24), 38, 0.55)
    s.len = 32
    return s


def desa():
    """Desa: kecapi dan suling, tenang."""
    s = Song(70)
    for a in (("kc", KOTO, 54, 92), ("ny", NYLON, 76, 70), ("sl", PANF, 64, 92), ("str", SLOWSTR, 64, 56), ("bs", BASS, 64, 70)):
        s.inst(*a)
    A = ["G", "Em", "C", "D", "G", "Em", "Am", "D"]
    B = ["C", "D", "Bm", "Em", "Am", "D", "G", "G"]
    mA = "d5/1.5 e5/.5 g5/2 | b5/1 a5/.5 g5/.5 e5/2 | g5/1 a5/.5 g5/.5 e5/1 d5/1 | a5/3 r/1 | b5/1.5 a5/.5 g5/1 d5/1 | e5/1 g5/1 b5/1.5 a5/.5 | a5/.5 b5/.5 a5/.5 g5/.5 e5/1 g5/1 | a5/1 d5/2 r/1"
    mB = "e5/1 g5/1 c6/1.5 b5/.5 | a5/2 d6/2 | b5/1 d6/.5 b5/.5 a5/1 g5/1 | e5/3 r/1 | a5/1 b5/1 c6/1 a5/1 | b5/.5 a5/.5 g5/1 a5/1 d5/1 | g5/3 a5/.5 b5/.5 | g5/3 r/1"
    for b, ch in ((0, A), (8, A), (16, B)):
        s.arp("kc", b, ch, (0, 2, 3, 2, 4, 2, 3, 1), 0.5, 50, 62)
        s.arp("ny", b, ch, (None, None, 4, None, None, 3, None, None), 0.5, 55, 48)
        s.bass("bs", b, ch, ((0, 1.9), (2, 1.9, 7)), 36, 56)
        s.pad("str", b, ch, 55, 38)
    s.melody("sl", 2, "r/2 b5/.5 a5/.5 g5/.5 e5/.5 | d5/3 r/1", 62)
    s.melody("sl", 8, mA, 72)
    s.melody("sl", 16, mB, 76)
    s.gamelan(0, A, "slenthem", 2.0, 50, 0.24, (0, 1))
    s.gamelan(8, A, "bonang", 1.0, 67, 0.13, (0, 1, 2, 1))
    s.gamelan(16, B, "slenthem", 2.0, 50, 0.26, (0, 1))
    s.gong((0, 8, 16), 43, 0.4)
    s.len = 24
    return s


def kerajaan():
    """Kota besar (Wilwatikta, Sriwijaya, Daha, Saranjana): agung, gamelan dan orkestra."""
    s = Song(88)
    for a in (("str", STR, 64, 84), ("low", CELLO, 58, 90), ("hn", HORN, 48, 92), ("tp", TRUMPET, 82, 62), ("ch", CHOIR, 64, 66), ("ob", OBOE, 74, 80), ("hp", HARP, 44, 70), ("tk", TAIKO, 64, 74)):
        s.inst(*a)
    A = ["Gm", "Eb", "Bb", "F", "Gm", "Cm", "Eb", "D"]
    B = ["Eb", "F", "Dm", "Gm", "Cm", "F", "Bb", "D"]
    mA = "g4/1.5 a4/.5 bb4/1 d5/1 | g5/2 f5/1 eb5/1 | d5/1.5 c5/.5 bb4/1 d5/1 | c5/3 r/1 | bb4/1 d5/1 g5/1.5 a5/.5 | bb5/1.5 a5/.5 g5/1 eb5/1 | g5/1 f5/.5 eb5/.5 d5/1 eb5/1 | d5/3 r/1"
    mB = "bb5/1.5 a5/.5 g5/1 bb5/1 | a5/2 f5/1 c5/1 | f5/1 a5/1 d6/1.5 c6/.5 | bb5/3 a5/1 | g5/1 eb5/1 c5/1 eb5/1 | f5/1.5 g5/.5 a5/1 c6/1 | bb5/1.5 a5/.5 f5/1 d5/1 | a5/2 f#5/1 d5/1"
    dr = [(0, 41, 1), (1.5, 45, 0.5), (2, 41, 0.75), (3, 45, 0.6), (3.5, 45, 0.45)]
    for b, ch in ((0, A), (8, A), (16, B), (24, A)):
        s.pad("str", b, ch, 55, 54)
        s.bass("low", b, ch, ((0, 1.4), (1.5, 0.5), (2, 1.9, 7)), 36, 70)
        s.arp("hp", b, ch, (0, 1, 2, 3, 2, 1), 0.5, 55, 46)
    s.melody("ob", 0, mA, 74)
    s.melody("hn", 8, mA, 84)
    s.pad("ch", 8, A, 55, 46)
    s.melody("hn", 16, mB, 88, -12)
    s.melody("tp", 16, mB, 66)
    s.pad("ch", 16, B, 55, 52)
    s.melody("tp", 24, mA, 70)
    s.melody("hn", 24, mA, 84)
    s.hits("tk", 8, 24, dr, 62)
    s.gamelan(0, A, "saron", 1.0, 62, 0.34, (0, 2, 1, 2))
    s.gamelan(8, A, "bonang", 0.5, 67, 0.22, (0, 1, 2, 1, 3, 2, 1, 2))
    s.gamelan(16, B, "saron", 1.0, 62, 0.36, (0, 2, 1, 2))
    s.gamelan(24, A, "bonang", 0.5, 67, 0.24, (0, 1, 2, 1, 3, 2, 1, 2))
    s.gong((0, 4, 8, 12, 16, 20, 24, 28), 31, 0.75)
    s.len = 32
    return s


def padang():
    """Padang dan dataran: petualangan."""
    s = Song(112)
    for a in (("st", STR, 50, 78), ("pz", PIZZ, 78, 74), ("hn", HORN, 54, 96), ("fl", FLUTE, 80, 84), ("vn", STR, 40, 80), ("bs", CELLO, 64, 88), ("tk", TAIKO, 64, 66), ("hp", HARP, 90, 62)):
        s.inst(*a)
    A = ["D", "C", "G/B", "D", "D", "C", "G", "A"]
    B = ["Bm", "G", "D", "A", "Bm", "G", "Em", "A"]
    mA = "d5/1.5 a4/.5 d5/1 e5/1 | e5/1 g5/1 e5/2 | d5/1.5 b4/.5 g4/1 b4/1 | a4/3 r/1 | d5/1.5 a4/.5 d5/1 f#5/1 | g5/1.5 f#5/.5 e5/1 c5/1 | d5/1 b4/1 d5/1 g5/1 | e5/3 r/1"
    mB = "f#5/2 b5/1.5 a5/.5 | b5/1 a5/.5 g5/.5 d5/2 | f#5/1.5 g5/.5 a5/1 d5/1 | e5/3 r/1 | f#5/2 b5/1 d6/1 | d6/1.5 b5/.5 g5/2 | g5/1 f#5/1 e5/1 b5/1 | a5/3 r/1"
    gal = [(0, 41, 1), (1, 45, 0.45), (1.5, 45, 0.55), (2, 41, 0.8), (3, 45, 0.45), (3.5, 45, 0.6)]
    for b, ch in ((0, A), (8, A), (16, B), (24, A)):
        s.arp("pz", b, ch, (0, 2, 1, 2, 3, 2, 1, 2), 0.5, 57, 58, hold=0.7)
        s.pad("st", b, ch, 55, 46)
        s.bass("bs", b, ch, ((0, 0.9), (1.5, 0.5), (2, 0.9, 7), (3, 0.9)), 38, 68)
    s.melody("fl", 0, mA, 72, 12)
    s.melody("hn", 8, mA, 90)
    s.melody("vn", 16, mB, 82)
    s.melody("hn", 16, mB, 72, -12)
    s.melody("hn", 24, mA, 92)
    s.melody("fl", 24, mA, 74, 12)
    s.arp("hp", 16, B, (0, 1, 2, 3, 4, 5, 4, 3), 0.5, 62, 46)
    s.hits("tk", 8, 24, gal, 58)
    s.gamelan(16, B, "bonang", 1.0, 66, 0.16, (0, 2, 1, 2))
    s.gong((0, 16), 38, 0.4)
    s.len = 32
    return s


def rimba():
    """Hutan, danau, kabut, salju: misterius dan lembut."""
    s = Song(74)
    for a in (("cel", CELESTA, 76, 78), ("hp", HARP, 48, 78), ("str", SLOWSTR, 64, 72), ("ooh", OOH, 64, 54), ("sh", SHAKU, 58, 84), ("vc", CELLO, 70, 84), ("bs", BASS, 64, 66)):
        s.inst(*a)
    A = ["Am", "FM7", "C", "G", "Am", "Dm7", "FM7", "Em"]
    B = ["Dm7", "G", "CM7", "FM7", "Dm7", "Em", "Am", "Am"]
    mA = "e5/2 a5/1.5 g5/.5 | e5/3 c5/1 | d5/1 e5/1 g5/1.5 e5/.5 | d5/3 r/1 | c5/1.5 d5/.5 e5/1 a5/1 | a5/1 g5/.5 f5/.5 d5/2 | c5/1 e5/1 a5/1 g5/1 | b4/3 r/1"
    mB = "f4/1 a4/1 d5/1.5 c5/.5 | b4/2 d5/1 g4/1 | e5/1.5 d5/.5 b4/1 g4/1 | a4/3 r/1 | d5/1 f5/1 a5/1 f5/1 | g5/1.5 e5/.5 b4/2 | c5/1 b4/.5 c5/.5 a4/2 | a4/3 r/1"
    for b, ch in ((0, A), (8, A), (16, B)):
        s.arp("hp", b, ch, (0, 1, 2, 4, 3, 2), 0.5, 52, 52, hold=3)
        s.pad("str", b, ch, 52, 44)
        s.bass("bs", b, ch, ((0, 3.8),), 33, 54)
    s.arp("cel", 0, A, (None, 4, None, 6, None, 5, None, 3), 0.5, 64, 50)
    s.melody("sh", 8, mA, 70)
    s.pad("ooh", 8, A, 57, 40)
    s.melody("vc", 16, mB, 76)
    s.arp("cel", 16, B, (6, None, 5, None, 4, None, 5, None), 0.5, 64, 44)
    s.pad("ooh", 16, B, 57, 44)
    s.gamelan(0, A, "slenthem", 4.0, 57, 0.22, (0,))
    s.gamelan(16, B, "saron", 2.0, 69, 0.12, (2, 1))
    s.gong((0, 8, 16), 33, 0.45)
    s.len = 24
    return s


def bara():
    """Tambang, ngarai, gurun, gunung api: kering dan tegang (warna pelog)."""
    s = Song(96)
    for a in (("lo", CELLO, 64, 92), ("tr", TREM, 64, 58), ("ob", OBOE, 56, 90), ("kt", KOTO, 84, 80), ("tb", TROMBONE, 48, 62), ("tk", TAIKO, 64, 88), ("tm", TOM, 80, 66), ("ch", CHOIR, 64, 48)):
        s.inst(*a)
    A = ["Em", "Em", "F", "Em", "Em", "Dm", "F", "Em"]
    B = ["Am", "Em", "F", "G", "Am", "Dm", "F", "B7"]
    mA = "b4/1.5 c5/.5 b4/1 a4/1 | b4/3 r/1 | c5/1 a4/1 f4/1 a4/1 | b4/3 r/1 | e5/1.5 f5/.5 e5/1 c5/1 | d5/1 c5/.5 b4/.5 a4/2 | c5/1 b4/.5 a4/.5 c5/1 f5/1 | e5/3 r/1"
    mB = "e5/1 a5/2 g5/1 | g5/1.5 f5/.5 e5/2 | f5/1 e5/.5 c5/.5 a4/1 c5/1 | b4/3 d5/1 | e5/1 a5/1.5 b5/.5 c6/1 | a5/2 f5/1 d5/1 | c5/1 e5/1 f5/1 a5/1 | f#5/2 d#5/1 b4/1"
    dr = [(0, 38, 1), (0.75, 45, 0.45), (1.5, 45, 0.6), (2, 38, 0.8), (2.75, 45, 0.45), (3, 48, 0.55), (3.5, 48, 0.6)]
    for b, ch in ((0, A), (8, A), (16, B), (24, A)):
        s.bass("lo", b, ch, ((0, 0.7), (0.75, 0.7), (1.5, 0.5), (2, 0.9), (3, 0.9, 7)), 40, 66)
        s.pad("tr", b, ch, 52, 42)
    s.hits("tk", 0, 32, dr, 64)
    s.hits("tm", 8, 24, [(0.5, 50, 0.6), (1, 52, 0.5), (2.5, 50, 0.6), (3.75, 55, 0.5)], 58)
    s.arp("kt", 0, A, (0, None, 2, None, 3, 2, None, 1), 0.5, 52, 60)
    s.melody("ob", 8, mA, 82)
    s.melody("ob", 16, mB, 84)
    s.bass("tb", 16, B, ((0, 3.6),), 40, 60)
    s.pad("ch", 16, B, 52, 44)
    s.melody("ob", 24, mA, 80)
    s.melody("kt", 24, mA, 70, 12)
    s.gamelan(8, A, "saron", 1.0, 64, 0.22, (0, 2, 1, 0))
    s.gamelan(24, A, "bonang", 0.5, 64, 0.19, (0, None, 2, 1, None, 2, 0, 1))
    s.gong((0, 8, 16, 24), 28, 0.7)
    s.len = 32
    return s


def samudra():
    """Laut dan pesisir: ayunan 6/8."""
    s = Song(132, 6)
    for a in (("hp", HARP, 48, 84), ("st", SLOWSTR, 64, 70), ("fl", FLUTE, 76, 90), ("vn", VIOLIN, 50, 78), ("bs", CELLO, 64, 82), ("hn", HORN, 60, 60), ("kl", KALIMBA, 88, 66)):
        s.inst(*a)
    A = ["F", "G/F", "Em", "Am", "F", "G", "C", "C"]
    B = ["Dm", "Am", "F", "C/E", "Dm", "Am", "G", "G"]
    mA = "a5/3 c6/3 | b5/3 a5/1 g5/2 | g5/2 e5/1 b5/3 | a5/5 r/1 | a5/2 b5/1 c6/2 a5/1 | b5/2 d6/1 b5/3 | c6/3 g5/3 | e5/5 r/1"
    mB = "f5/2 g5/1 a5/3 | e5/3 c5/3 | f5/2 a5/1 c6/3 | g5/5 r/1 | f5/2 a5/1 d6/3 | c6/2 b5/1 a5/3 | b5/2 a5/1 g5/2 a5/1 | b5/5 r/1"
    for b, ch in ((0, A), (8, A), (16, B), (24, A)):
        s.arp("hp", b, ch, (0, 1, 2, 3, 4, 2), 1.0, 53, 56, hold=2)
        s.pad("st", b, ch, 53, 46)
        s.bass("bs", b, ch, ((0, 2.9), (3, 2.9, 7)), 36, 60)
    s.arp("kl", 0, A, (4, None, 3, None, 5, None), 1.0, 65, 50)
    s.melody("fl", 8, mA, 80)
    s.melody("vn", 16, mB, 78)
    s.pad("hn", 16, B, 50, 42)
    s.melody("fl", 24, mA, 82)
    s.melody("vn", 24, mA, 62, -12)
    s.pad("hn", 24, A, 50, 42)
    s.gamelan(16, B, "bonang", 3.0, 65, 0.2, (0, 2))
    s.gong((0, 16), 41, 0.4)
    s.len = 32
    return s


def labirin():
    """Labirin: gelap dan pelan."""
    s = Song(58)
    for a in (("dr", TREM, 64, 60), ("lo", BASS, 64, 92), ("bl", TUBULAR, 84, 54), ("vb", VIBES, 46, 66), ("ch", CHOIR, 64, 56), ("vc", CELLO, 60, 78), ("tk", TAIKO, 64, 66), ("pd", PAD, 64, 60)):
        s.inst(*a)
    A = ["Cm", "Cm", "Ab", "Ab", "Fm", "Fm", "G", "G"]
    mA = "c4/2 eb4/1 d4/1 | c4/3 r/1 | eb4/2 g4/1 f4/1 | eb4/3 r/1 | ab4/1.5 g4/.5 f4/2 | c5/1 b4/1 ab4/1 f4/1 | g4/3 f4/1 | d4/3 r/1"
    for b in (0, 8):
        s.pad("dr", b, A, 48, 36)
        s.pad("pd", b, A, 48, 44)
        s.bass("lo", b, A, ((0, 3.8),), 31, 66)
    s.arp("vb", 0, A, (0, None, 2, None, None, 1, None, 3), 0.5, 60, 46, hold=3)
    s.melody("bl", 0, "g5/4 | r/4 | ab5/4 | r/4 | f5/4 | r/4 | d5/4 | r/4", 46)
    s.melody("vc", 8, mA, 74)
    s.pad("ch", 8, A, 48, 44)
    s.arp("vb", 8, A, (3, None, None, 2, None, None, 1, None), 0.5, 60, 42, hold=3)
    s.hits("tk", 0, 16, [(0, 36, 1), (0.5, 36, 0.5), (2.5, 41, 0.35)], 56)
    s.gamelan(0, A, "slenthem", 2.0, 48, 0.24, (0, 2))
    s.gong((0, 4, 8, 12), 24, 0.9)
    s.len = 16
    return s


def boss():
    """Mini boss dan boss area."""
    s = Song(150)
    for a in (("st", STR, 50, 88), ("lo", CELLO, 64, 96), ("br", BRASS, 76, 80), ("hn", HORN, 46, 92), ("tp", TRUMPET, 84, 66), ("tk", TAIKO, 64, 104), ("tm", TIMP, 64, 84), ("ch", CHOIR, 64, 58)):
        s.inst(*a)
    A = ["Dm", "Dm", "Bb", "C", "Dm", "Gm", "Bb", "A"]
    B = ["Gm", "Dm", "Eb", "Bb", "Gm", "Dm", "E7", "A"]
    mA = "d5/1.5 a4/.5 d5/1 f5/1 | e5/1 d5/1 a4/2 | bb4/1.5 d5/.5 f5/1 g5/1 | e5/3 c5/1 | d5/1 f5/1 a5/1.5 g5/.5 | bb5/1.5 a5/.5 g5/1 d5/1 | f5/1 e5/.5 d5/.5 bb4/1 d5/1 | c#5/3 r/1"
    mB = "g5/2 bb5/1 a5/1 | a5/1.5 f5/.5 d5/2 | g5/1 bb5/1 eb6/1.5 d6/.5 | d6/3 c6/1 | bb5/1 a5/1 g5/1 bb5/1 | a5/2 f5/1 a5/1 | g#5/1 b5/1 e6/1 d6/1 | c#6/3 r/1"
    dr = [(0, 36, 1), (0.5, 41, 0.45), (1, 41, 0.6), (1.5, 36, 0.8), (2, 41, 0.5), (2.5, 36, 0.85), (3, 45, 0.7), (3.5, 45, 0.55)]
    ost = (0, 0, 2, 0, 1, 0, 2, 1)
    for b, ch in ((0, A), (8, A), (16, B), (24, A)):
        s.arp("st", b, ch, ost, 0.5, 57, 66, hold=0.8)
        s.arp("lo", b, ch, (0, 0, 0, 0, 0, 0, 0, 2), 0.5, 38, 74, hold=0.75)
        s.bass("tm", b, ch, ((0, 0.9), (2.5, 0.5)), 38, 66)
    s.hits("tk", 0, 32, dr, 84)
    s.bass("br", 0, A, ((0, 0.45), (1.5, 0.45), (3, 0.9)), 50, 78)
    s.melody("hn", 8, mA, 96)
    s.melody("tp", 16, mB, 78)
    s.melody("hn", 16, mB, 90, -12)
    s.pad("ch", 16, B, 57, 60)
    s.melody("hn", 24, mA, 98)
    s.melody("tp", 24, mA, 72)
    s.pad("br", 24, A, 50, 58)
    s.gong((0, 8, 16, 24), 26, 0.9)
    s.len = 32
    return s


def penguasa():
    """Boss lantai terakhir: paduan suara, tiup logam, gamelan."""
    s = Song(160)
    for a in (("st", STR, 48, 88), ("lo", CELLO, 64, 98), ("br", BRASS, 78, 84), ("hn", HORN, 44, 96), ("tp", TRUMPET, 86, 72), ("tk", TAIKO, 64, 108), ("ch", CHOIR, 64, 92), ("bl", TUBULAR, 70, 66), ("tb", TROMBONE, 56, 84)):
        s.inst(*a)
    A = ["Cm", "Cm", "Ab", "G", "Cm", "Fm", "Db", "G"]
    B = ["Fm", "Cm", "Db", "Ab", "Fm", "Cm", "Ddim", "G"]
    I = ["Cm", "Db", "Cm", "G"]
    mA = "c5/1 g4/1 c5/1 eb5/1 | d5/1.5 eb5/.5 c5/2 | c5/1 eb5/1 ab5/1.5 g5/.5 | g5/3 f5/1 | eb5/1 g5/1 c6/1.5 b5/.5 | c6/1 ab5/1 f5/2 | f5/1 ab5/1 db6/1 c6/1 | b5/3 r/1"
    mB = "ab5/2 c6/2 | g5/2 eb5/2 | f5/1 ab5/1 db6/2 | c6/3 bb5/1 | ab5/2 f6/2 | eb6/2 c6/2 | d6/1 c6/1 ab5/1 f5/1 | g5/3 r/1"
    dr = [(0, 36, 1), (0.5, 36, 0.55), (0.75, 41, 0.5), (1, 45, 0.7), (1.5, 36, 0.85), (2, 36, 0.6), (2.5, 41, 0.75), (3, 45, 0.8), (3.25, 45, 0.5), (3.5, 45, 0.7), (3.75, 41, 0.5)]
    s.pad("ch", 0, I, 48, 74)
    s.bass("tb", 0, I, ((0, 3.6),), 36, 84)
    s.melody("bl", 0, "c5/4 | db5/4 | c5/4 | b4/4", 70)
    s.hits("tk", 0, 4, [(0, 36, 1), (1.5, 36, 0.7), (3, 41, 0.8), (3.5, 41, 0.9)], 92)
    for b, ch in ((4, A), (12, B), (20, A), (28, B)):
        s.arp("st", b, ch, (0, 2, 1, 2, 3, 2, 1, 2), 0.5, 55, 70, hold=0.8)
        s.arp("lo", b, ch, (0, 0, None, 0, 0, None, 0, 0), 0.5, 36, 82, hold=0.75)
        s.bass("br", b, ch, ((0, 0.45), (0.75, 0.3), (1.5, 0.45), (3, 0.45), (3.5, 0.4)), 48, 74)
    s.hits("tk", 4, 32, dr, 82)
    s.melody("hn", 4, mA, 100)
    s.melody("ch", 12, mB, 92)
    s.melody("ch", 12, mB, 84, -12)
    s.melody("tp", 20, mA, 84)
    s.melody("hn", 20, mA, 98)
    s.pad("ch", 20, A, 55, 74)
    s.melody("ch", 28, mB, 94)
    s.melody("tp", 28, mB, 74)
    s.melody("hn", 28, mB, 92, -12)
    s.gamelan(20, A, "saron", 0.5, 60, 0.26, (0, 2, 1, 2, 3, 2, 1, 2))
    s.gamelan(28, B, "bonang", 0.5, 65, 0.24, (0, 2, 1, 2, 3, 2, 1, 2))
    s.gong((0, 2, 4, 8, 12, 16, 20, 24, 28, 32), 24, 1.0)
    s.len = 36
    return s


TRACKS = {f.__name__: f for f in (kota, desa, kerajaan, padang, rimba, bara, samudra, labirin, boss, penguasa)}

if __name__ == "__main__":
    out = sys.argv[1]
    os.makedirs(out, exist_ok=True)
    for n in sys.argv[2:] or TRACKS:
        TRACKS[n]().render(n, out)
