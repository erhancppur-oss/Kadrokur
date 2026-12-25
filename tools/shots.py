"""Frames raw captures as Play Store screenshots: python tools/shots.py RAW_DIR  (RAW_DIR/tr_home.png, en_home.png ...)"""
import sys, pathlib
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from art import pic, rounded, STORE, LIME

T = {"tr": [("home", "Halı saha maçını\nsaniyeler içinde kur"), ("match", "Kodu paylaş,\nherkes yanıt versin"), ("web", "Uygulama yoksa\nwebden yanıt verilir"), ("line", "Yapay zekâ ile\ndengeli kadro"),
            ("players", "Kim geliyor,\nkim ödedi?"), ("res", "Skor, gol, asist\nve maçın adamı"), ("table", "Sezon boyu\npuan durumu")],
     "en": [("home", "Set up your match\nin seconds"), ("match", "Share the code,\neveryone answers"), ("web", "No app? Friends\nanswer on the web"), ("line", "Balanced teams\nbuilt by AI"),
            ("players", "Who is coming,\nwho has paid?"), ("res", "Score, goals, assists\nand man of the match"), ("table", "Standings for\nthe whole season")]}
W, H = 1080, 1920

def frame(raw, text):
    g = pic("grass.webp"); g = g.resize((round(g.width * H / g.height), H), Image.LANCZOS); im = g.crop(((g.width - W) // 2, 0, (g.width - W) // 2 + W, H))
    im.alpha_composite(Image.new("RGBA", (W, H), (0, 30, 12, 90))); d = ImageDraw.Draw(im, "RGBA")
    f = ImageFont.truetype("C:/Windows/Fonts/seguibl.ttf", 84)
    for i, line in enumerate(text.split("\n")): d.text((W/2, 110 + i * 104), line, font=f, fill="white" if i == 0 else LIME, anchor="mm", stroke_width=5, stroke_fill="#06210f")
    s = Image.open(raw).convert("RGB")
    if s.width >= 1000: s = s.crop((0, 0, s.width, int(s.height * .943)))   # without the system buttons
    w = 820; s = s.resize((w, round(s.height * w / s.width)), Image.LANCZOS).crop((0, 0, w, H - 300 + 60)); s = rounded(s, 56)
    x, y = (W - w) // 2, 300
    sh = Image.new("RGBA", im.size, (0, 0, 0, 0)); sd = ImageDraw.Draw(sh); sd.rounded_rectangle([x - 14, y + 10, x + w + 14, H + 80], 70, fill=(0, 0, 0, 170))
    im.alpha_composite(sh.filter(ImageFilter.GaussianBlur(26))); d = ImageDraw.Draw(im); d.rounded_rectangle([x - 14, y - 14, x + w + 14, H + 90], 70, fill="#06110b", outline="#3c6b4d", width=3)
    im.alpha_composite(s.crop((0, 0, w, min(s.height, H - y))), (x, y)); return im.convert("RGB")

raw = pathlib.Path(sys.argv[1])
for lang, items in T.items():
    out = STORE / "screenshots" / lang; out.mkdir(parents=True, exist_ok=True)
    for i, (name, text) in enumerate(items, 1): frame(raw / f"{lang}_{name}.png", text).save(out / f"{i}-{name}.png")
