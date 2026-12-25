"""Synthesises the two sounds of the app (referee whistle, ball kick) into res/raw. python tools/sounds.py"""
import pathlib, wave, numpy as np
R = 32000; OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res/raw"; rng = np.random.default_rng(4)
def room(x, wet=.25, sec=.55):
    n = int(R * sec); ir = rng.normal(0, 1, n) * np.exp(-np.linspace(0, 7, n)); ir = np.convolve(ir, np.ones(5) / 5, "same"); ir /= np.sqrt((ir ** 2).sum())
    y = np.convolve(x, ir) * wet; y[: len(x)] += x; return y
def save(name, x):
    x = x / np.abs(x).max() * .8
    with wave.open(str(OUT / name), "wb") as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(R); w.writeframes((x * 32767).astype("<i2").tobytes())
def blow(sec):
    t = np.arange(int(R * sec)) / R; trill = .5 + .5 * np.sin(2 * np.pi * 38 * t + 1.2 * np.sin(2 * np.pi * 5 * t))
    f = 2850 + 140 * trill; ph = 2 * np.pi * np.cumsum(f) / R; env = np.minimum(1, t / .015) * np.minimum(1, (sec - t) / .05)
    return env * ((.45 + .55 * trill) * (np.sin(ph) + .35 * np.sin(1.47 * ph) + .12 * np.sin(2 * ph)) + .10 * rng.normal(0, 1, len(t)))
save("whistle.wav", room(np.concatenate([blow(.16), np.zeros(int(R * .07)), blow(.42)]), .30))
t = np.arange(int(R * .22)) / R
kick = np.sin(2 * np.pi * (70 * t + 55 * (1 - np.exp(-t * 32)) / 32 * 3)) * np.exp(-t * 26) + .55 * np.convolve(rng.normal(0, 1, len(t)), np.ones(9) / 9, "same") * np.exp(-t * 130) + .3 * np.sin(2 * np.pi * 410 * t) * np.exp(-t * 60)
save("kick.wav", room(kick, .16, .35))
