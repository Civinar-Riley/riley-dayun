"""Synthesize the truck's four original mono effects. Requires numpy and FFmpeg with libvorbis."""
from pathlib import Path
import subprocess
import numpy as np

OUT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/riley_dayun/sounds'
RATE = 32000
TAU = 2 * np.pi
rng = np.random.default_rng(320)


def noise(t, low, high):
    # A circular filter keeps the noise continuous across loop boundaries.
    f = np.fft.rfftfreq(t.size, 1 / RATE)
    band = (1 - np.exp(-(f / low)**4)) * np.exp(-(f / high)**4)
    y = np.fft.irfft(np.fft.rfft(rng.standard_normal(t.size)) * band, n=t.size)
    return y / y.std()


def save(name, y):
    y = np.tanh(y - y.mean())
    data = (y * (.82 / np.max(np.abs(y)))).astype('<f4').tobytes()
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1',
                    '-i', 'pipe:0', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', '5', str(OUT / (name + '.ogg'))], input=data, check=True)


def diesel(t, firing):
    # Six uneven exhaust pulses per four-stroke cycle, with short valve clatter.
    phase = TAU * firing
    cycle = phase / 6
    pulse = np.exp(-5 * (1 - np.cos(phase)))
    exhaust = (.28 * np.sin(phase) + .48 * np.sin(2 * phase - .7) + .23 * np.sin(3 * phase - 1.6)
               + .15 * np.sin(4 * phase) + .09 * np.sin(7 * phase + .5))
    exhaust *= 1 + .19 * np.sin(cycle) + .14 * np.cos(3 * cycle + .8)
    return (exhaust + (.05 + .18 * pulse) * noise(t, 100, 620)
            + (.012 + .10 * pulse) * noise(t, 920, 3600) + .08 * np.sin(5 * cycle))


OUT.mkdir(parents=True, exist_ok=True)
t = np.arange(RATE * 2) / RATE
save('engine', diesel(t, 36 * t + .026 * np.sin(TAU * 2 * t) + .017 * np.sin(TAU * 5.5 * t)))

# Two air horns with different overtone balances. Integer cycles in a two-second loop.
horn = 0
for hz, weight, ph in [(163.5, .56, 0), (206, .43, .55)]:
    angle = TAU * hz * t + ph + .04 * np.sin(TAU * 3 * t + ph)
    horn += weight * sum(a * np.sin((i + 1) * angle + .32 * i)
                         for i, a in enumerate((1, .55, .38, .29, .09, .11, .052, .03)))
save('horn', horn * (.93 + .04 * np.cos(TAU * 5 * t)) + .018 * noise(t, 1300, 3900))

t = np.arange(int(.96 * RATE)) / RATE
fade = np.clip(t / .012, 0, 1) * np.clip((.96 - t) / .16, 0, 1)
rpm = 8 + 2 * np.sin(TAU * 4 * t) + 28 / (1 + np.exp(-40 * (t - .43)))
starter = .17 * np.sin(TAU * (290 * t + 44 * t**2)) + .075 * noise(t, 380, 1650)
save('start', fade * (starter * np.clip((.56 - t) / .08, 0, 1)
                      + diesel(t, np.cumsum(rpm) / RATE) * (.37 + .66 * (t > .39))))

t = np.arange(int(.82 * RATE)) / RATE
valve = (1 - np.exp(-190 * t)) * np.exp(-5.7 * t) * np.clip((.82 - t) / .1, 0, 1)
save('brake', valve * (.42 * noise(t, 820, 5800) + .18 * noise(t, 215, 2100)
                       + .37 * np.exp(-30 * t) * np.sin(TAU * 112 * t)))
