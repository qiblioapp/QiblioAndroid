"""Synthesises Qıblio's own 4-second notification sound (res/raw/qiblio_chime.ogg).

Everything is generated from mathematical functions in this script: no recording, sample or existing
melody is used, so the sound is an original work of the Qıblio project. Elements: two soft plucked
tones (D4, A4), a singing-bowl-like bell (D5, inharmonic partials), a quiet warm drone (D3), two
gentle water drops and a short synthetic room reverb. Mono, 44.1 kHz, peak -3 dBFS, ends in silence.

Usage: python3 tools/sound/make_chime.py <out.wav>   (then encode to OGG Vorbis with ffmpeg)
"""
import sys

import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

SR = 44100
DURATION = 4.0
N = int(SR * DURATION)
t = np.arange(N) / SR
rng = np.random.default_rng(20261130)


def envelope(start, attack, tau, length=None):
    """Fast attack then exponential decay, starting at `start` seconds."""
    x = t - start
    env = np.where(x < 0, 0.0, np.where(x < attack, x / attack, np.exp(-(x - attack) / tau)))
    if length is not None:
        env *= np.clip((start + length - t) / 0.3, 0, 1)
    return env


def pluck(freq, start, level, tau=1.1):
    """Plucked string: a few partials, upper ones fade faster (warm, kanun-like but synthetic)."""
    out = np.zeros(N)
    for k, (ratio, amp) in enumerate([(1, 1.0), (2.001, 0.45), (3.003, 0.22), (4.006, 0.10), (5.01, 0.05)]):
        out += amp * np.sin(2 * np.pi * freq * ratio * (t - start)) * envelope(start, 0.004, tau / (1 + 0.8 * k))
    return level * out


def bowl(freq, start, level, tau=1.9):
    """Singing-bowl-like bell: inharmonic partials with a slow beat for a calm shimmer."""
    out = np.zeros(N)
    for ratio, amp, t_scale in [(1.0, 1.0, 1.0), (2.756, 0.38, 0.7), (5.404, 0.14, 0.45)]:
        beat = 1 + 0.06 * np.sin(2 * np.pi * 1.3 * (t - start))
        out += amp * beat * np.sin(2 * np.pi * freq * ratio * (t - start)) * envelope(start, 0.012, tau * t_scale)
    return level * out


def drone(freq, level):
    """Quiet warm bed under the tones: slow swell and release."""
    swell = np.clip(t / 0.8, 0, 1) * np.clip((DURATION - 0.2 - t) / 1.6, 0, 1)
    tone = np.sin(2 * np.pi * freq * t) + 0.3 * np.sin(2 * np.pi * freq * 2 * t)
    return level * swell * tone


def water_drop(start, level, f0=1500.0, f1=620.0):
    """A soft drop: quick downward pitch glide with a fast decay."""
    x = np.clip(t - start, 0, None)
    freq = f1 + (f0 - f1) * np.exp(-x / 0.012)
    phase = 2 * np.pi * np.cumsum(freq) / SR
    return level * np.sin(phase) * envelope(start, 0.002, 0.045)


signal = (
    pluck(293.66, 0.00, 0.55)            # D4
    + pluck(440.00, 0.34, 0.42)          # A4
    + bowl(587.33, 0.72, 0.36)           # D5 bell
    + drone(146.83, 0.05)                # D3 bed
    + water_drop(1.35, 0.10)
    + water_drop(2.20, 0.07, 1300.0, 560.0)
)

# Short synthetic room: exponentially decaying filtered noise, 25 % wet.
ir_len = int(SR * 1.2)
ir = rng.standard_normal(ir_len) * np.exp(-np.arange(ir_len) / (SR * 0.35))
ir = sosfilt(butter(2, 5000, "low", fs=SR, output="sos"), ir)
ir /= np.sqrt(np.sum(ir ** 2))
wet = fftconvolve(signal, ir)[:N]
mix = 0.78 * signal + 0.25 * wet

# Gentle tone shaping: no harsh highs, no rumble.
mix = sosfilt(butter(2, 7500, "low", fs=SR, output="sos"), mix)
mix = sosfilt(butter(1, 90, "high", fs=SR, output="sos"), mix)

# Fade the last 0.6 s to true silence at exactly 4.0 s.
fade = np.clip((DURATION - t) / 0.6, 0, 1) ** 2
mix *= fade
mix *= 10 ** (-3 / 20) / np.max(np.abs(mix))  # peak -3 dBFS

pcm = (mix * 32767).astype("<i2")
out = sys.argv[1] if len(sys.argv) > 1 else "qiblio_chime.wav"
with open(out, "wb") as f:
    import wave

    w = wave.open(f, "wb")
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes(pcm.tobytes())
    w.close()
rms_db = 20 * np.log10(np.sqrt(np.mean(mix ** 2)))
print(f"wrote {out}: {DURATION:.1f} s, peak -3.0 dBFS, RMS {rms_db:.1f} dBFS")
