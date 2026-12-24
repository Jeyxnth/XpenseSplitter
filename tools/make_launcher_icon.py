# Builds the launcher icon: vector layers for Android 8+, pixels for Android 7.x, and a preview.
# A peacock coin carrying the rupee from the amount font, with the board's hard shadow and dotted
# trim, on marigold.
#
# Usage, from the repository root (needs Pillow, numpy and fontTools):
#   python tools/make_launcher_icon.py app/src/main/res/font/board_semibold.ttf app/src/main/res preview.png
import math, sys
from PIL import Image, ImageDraw, ImageChops
from fontTools.ttLib import TTFont
from fontTools.pens.basePen import BasePen
from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

font_path, res, preview = sys.argv[1], sys.argv[2], sys.argv[3]
f = TTFont(font_path); gs = f.getGlyphSet(); gname = f.getBestCmap()[0x20B9]
bp = BoundsPen(gs); gs[gname].draw(bp); x0, y0, x1, y1 = bp.bounds
C, R, H = 54.0, 24.0, 27.0          # centre, coin radius (safe zone 33), glyph height
SHADOW = 2.0
s = H / (y1 - y0); dx = C - (x0 + x1) / 2 * s; dy = C + (y0 + y1) / 2 * s
MARIGOLD, INK, TEAL = "#F6C445", "#1B1600", "#00626C"

# ---------- vectors
sp = SVGPathPen(gs); gs[gname].draw(TransformPen(sp, (s, 0, 0, -s, dx, dy))); glyph = sp.getCommands()
def circle(cx, cy, r):
    return f"M{cx - r:.3f},{cy:.3f}a{r:.3f},{r:.3f} 0,1 1,{2 * r:.3f},0a{r:.3f},{r:.3f} 0,1 1,{-2 * r:.3f},0z"
dots = "".join(circle(C + 29 * math.cos(a), C + 29 * math.sin(a), 1.15) for a in (2 * math.pi * k / 24 + math.pi / 24 for k in range(24)))
coin = circle(C, C, R)
head = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated from the rupee in the amount font: a coin on marigold. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp" android:height="108dp"\n    android:viewportWidth="108" android:viewportHeight="108">\n')
coin_body = (f'        <group android:translateX="{SHADOW}" android:translateY="{SHADOW}">\n'
               f'            <path android:fillColor="{INK}" android:pathData="{coin}" />\n        </group>\n'
               f'        <path android:fillColor="{TEAL}" android:pathData="{coin}" />\n'
               f'        <path android:fillColor="{MARIGOLD}" android:pathData="{glyph}" />\n')
mono_body = (f'        <path android:strokeColor="#FF000000" android:strokeWidth="2.6" android:pathData="{circle(C, C, R - 1.3)}" />\n'
             f'        <path android:fillColor="#FF000000" android:pathData="{glyph}" />\n')
fg = head + f'    <path android:fillColor="{INK}" android:pathData="{dots}" />\n' + coin_body.replace('        ', '    ', 1).replace('\n        ', '\n    ') + '</vector>\n'
mono = head + f'    <path android:fillColor="#FF000000" android:pathData="{dots}" />\n' + mono_body.replace('        ', '    ', 1).replace('\n        ', '\n    ') + '</vector>\n'
bg = head + f'    <path android:fillColor="{MARIGOLD}" android:pathData="M0,0h108v108h-108z" />\n</vector>\n'
for name, body in (("ic_launcher_foreground", fg), ("ic_launcher_monochrome", mono), ("ic_launcher_background", bg)):
    open(f"{res}/drawable/{name}.xml", "w", encoding="utf-8", newline="\n").write(body)

# ---------- pixels
class Flat(BasePen):
    def __init__(self, gs): super().__init__(gs); self.contours = []; self.cur = []
    def _moveTo(self, p): self.cur = [p]
    def _lineTo(self, p): self.cur.append(p)
    def _curveToOne(self, a, b, c):
        p0 = self.cur[-1]
        for i in range(1, 17):
            t = i / 16; u = 1 - t
            self.cur.append(tuple(u**3*p0[j]+3*u*u*t*a[j]+3*u*t*t*b[j]+t**3*c[j] for j in (0, 1)))
    def _qCurveToOne(self, a, b):
        p0 = self.cur[-1]
        for i in range(1, 17):
            t = i / 16; u = 1 - t
            self.cur.append(tuple(u*u*p0[j]+2*u*t*a[j]+t*t*b[j] for j in (0, 1)))
    def _closePath(self): self.contours.append(self.cur); self.cur = []
    _endPath = _closePath
fl = Flat(gs); gs[gname].draw(fl)
contours = [[(x * s + dx, -y * s + dy) for x, y in c] for c in fl.contours]
area = lambda c: sum(c[i][0] * c[i - 1][1] - c[i - 1][0] * c[i][1] for i in range(len(c)))

def render(n, mono_mode=False):
    k = n / 108.0
    blank = lambda: Image.new("L", (n, n), 0)
    def disc(cx, cy, r, d=None):
        m = d or blank(); ImageDraw.Draw(m).ellipse([(cx - r) * k, (cy - r) * k, (cx + r) * k, (cy + r) * k], fill=255); return m
    def glyph_mask(ox):
        import numpy as np
        wind = np.zeros((n, n), dtype=np.int32)
        for c in contours:  # non-zero winding: add each contour's direction where it covers
            m = blank(); ImageDraw.Draw(m).polygon([((x + ox) * k, y * k) for x, y in c], fill=1)
            wind += np.asarray(m, dtype=np.int32) * (1 if area(c) > 0 else -1)
        return Image.fromarray(((wind != 0) * 255).astype("uint8"), "L")
    bgc = (0x2B, 0x2E, 0x2A) if mono_mode else (0xF6, 0xC4, 0x45)
    im = Image.new("RGB", (n, n), bgc)
    dots_m = blank()
    for i in range(24):
        a = 2 * math.pi * i / 24 + math.pi / 24; disc(C + 29 * math.cos(a), C + 29 * math.sin(a), 1.15, dots_m)
    light = (0xE8, 0xE6, 0xD8)
    im.paste(light if mono_mode else (0x1B, 0x16, 0x00), mask=dots_m)
    g = glyph_mask(0)
    if mono_mode:
        im.paste(light, mask=ImageChops.subtract(disc(C, C, R), disc(C, C, R - 2.6))); im.paste(light, mask=g)
    else:
        im.paste((0x1B, 0x16, 0x00), mask=disc(C + SHADOW, C + SHADOW, R))
        im.paste((0x00, 0x62, 0x6C), mask=disc(C, C, R))
        im.paste((0xF6, 0xC4, 0x45), mask=g)
    return im
def full(n, mono_mode=False): return render(n * 4, mono_mode).resize((n, n), Image.LANCZOS)
def masked(im, shape):
    n = im.size[0]; ss = n * 4; m = Image.new("L", (ss, ss), 0); d = ImageDraw.Draw(m)
    (d.ellipse if shape == "circle" else (lambda b, fill: d.rounded_rectangle(b, radius=ss * 0.22, fill=fill)))([0, 0, ss - 1, ss - 1], fill=255)
    out = im.convert("RGBA"); out.putalpha(m.resize((n, n), Image.LANCZOS)); return out
for folder, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    big = full(round(px * 1.5)); off = (big.size[0] - px) // 2; crop = big.crop((off, off, off + px, off + px))
    masked(crop, "square").save(f"{res}/mipmap-{folder}/ic_launcher.webp", lossless=True)
    masked(crop, "circle").save(f"{res}/mipmap-{folder}/ic_launcher_round.webp", lossless=True)
big = full(432).crop((72, 72, 360, 360)); mono_im = full(432, True).crop((72, 72, 360, 360))
sheet = Image.new("RGB", (288 * 3 + 300, 360), (0xF2, 0xF3, 0xEE))
for i, im in enumerate((masked(big, "circle"), masked(big, "square"), masked(mono_im, "circle"))): sheet.paste(im, (24 + i * 312, 36), im)
for j, px in enumerate((48, 32)):
    sm = masked(full(round(px * 1.5)).crop((px // 4, px // 4, px // 4 + px, px // 4 + px)), "circle"); sheet.paste(sm, (24 + 3 * 312 + 40 + j * 90, 156), sm)
sheet.save(preview)
