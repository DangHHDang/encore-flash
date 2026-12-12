"""Draws the Encore Flash launcher icon in the family style of Encore Music's icons (make_icon.py b_ring and
b_ring_dev in ..\\Encore-music\\tools): the same glowing ring of bars, here electric yellow to amber on a
charcoal background, with a white lightning bolt in place of the E.

    python make_icon.py <project folder>            writes app/res/drawable-{xhdpi,xxhdpi}/ic_launcher.png
    python make_icon.py preview <out.png> [other]   this icon next to another 192 px PNG, on light and dark
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

S = 768
SIZES = {'drawable-xhdpi': 96, 'drawable-xxhdpi': 144}
CORNER = 170
WHITE = (255, 255, 255, 255)
# Charcoal into a warm brown-black, amber light at the top right (pure yellow over black turned olive),
# a dim orange glow at the bottom left; bars from pale lemon to amber.
CHARCOAL, EMBER, AMBER, ORANGE = (14, 14, 18), (36, 27, 12), (255, 168, 28), (255, 120, 0)
LEMON, BAR_AMBER, BOLT_GLOW = (255, 240, 120), (255, 170, 0), (255, 214, 60)


def gradient(c1, c2, angle=45):
    a = math.radians(angle)
    dx, dy = math.cos(a), math.sin(a)
    span = abs(dx) + abs(dy)
    yy, xx = np.mgrid[0:S, 0:S] / (S - 1) - 0.5
    t = np.clip((xx * dx + yy * dy) / span + 0.5, 0, 1)
    rgb = np.stack([c1[i] + (c2[i] - c1[i]) * t for i in range(3)] + [np.full_like(t, 255)], axis=-1)
    return Image.fromarray(rgb.astype(np.uint8), 'RGBA')


def layer(draw_fn):
    l = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(l))
    return l


def fill_with(shape, colours):
    g = gradient(*colours)
    g.putalpha(shape.getchannel('A'))
    return g


def glow(img, shape, blur, alpha):
    halo = shape.filter(ImageFilter.GaussianBlur(blur))
    halo.putalpha(halo.getchannel('A').point(lambda v: v * alpha // 255))
    img.alpha_composite(halo)
    img.alpha_composite(shape)


def shadow(img, shape, blur, offset, alpha):
    sh = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    sh.putalpha(shape.getchannel('A').point(lambda v: v * alpha // 255))
    sh = sh.filter(ImageFilter.GaussianBlur(blur))
    img.alpha_composite(sh, (0, offset))
    img.alpha_composite(shape)


def rounded(img):
    mask = Image.new('L', (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle((24, 24, S - 24, S - 24), radius=CORNER, fill=255)
    out = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    out.paste(img, (0, 0), mask)
    return out


def icon():
    img = gradient(CHARCOAL, EMBER, 60)
    img.alpha_composite(layer(lambda d: (d.ellipse((380, -120, 900, 400), fill=AMBER + (120,)),
                                         d.ellipse((-200, 480, 360, 960), fill=ORANGE + (70,))))
                        .filter(ImageFilter.GaussianBlur(130)))
    cx = cy = S / 2

    def bars(d):
        n = 44
        for i in range(n):
            a = 2 * math.pi * i / n - math.pi / 2
            v = 0.3 + 0.7 * abs(math.sin(i * 0.83) * math.cos(i * 0.29 + 0.6))
            r0, r1 = 206, 206 + 20 + 70 * v
            x0, y0 = cx + r0 * math.cos(a), cy + r0 * math.sin(a)
            x1, y1 = cx + r1 * math.cos(a), cy + r1 * math.sin(a)
            d.line((x0, y0, x1, y1), fill=WHITE, width=14)
            for x, y in ((x0, y0), (x1, y1)):
                d.ellipse((x - 7, y - 7, x + 7, y + 7), fill=WHITE)
    glow(img, fill_with(layer(bars), (LEMON, BAR_AMBER)), blur=18, alpha=140)

    # The bolt fills about the same box as Encore's E (300 x 300 around the centre).
    bolt = [(cx + 14, cy - 166), (cx - 122, cy + 30), (cx - 22, cy + 30), (cx - 62, cy + 166),
            (cx + 124, cy - 42), (cx + 22, cy - 42), (cx + 84, cy - 166)]
    img.alpha_composite(layer(lambda d: d.polygon(bolt, fill=BOLT_GLOW + (220,))).filter(ImageFilter.GaussianBlur(30)))
    shadow(img, layer(lambda d: d.polygon(bolt, fill=WHITE)), blur=14, offset=8, alpha=110)
    return rounded(img)


def main():
    img = icon()
    if len(sys.argv) >= 3 and sys.argv[1] == 'preview':
        icons = [img.resize((192, 192), Image.LANCZOS)]
        if len(sys.argv) > 3:
            icons.insert(0, Image.open(sys.argv[3]).convert('RGBA').resize((192, 192), Image.LANCZOS))
        cell = 232
        sheet = Image.new('RGB', (len(icons) * cell + 20, 2 * cell + 20), (235, 235, 240))
        sheet.paste(Image.new('RGB', (sheet.width, cell + 10), (18, 18, 22)), (0, cell + 10))
        for i, ic in enumerate(icons):
            for row in range(2):
                sheet.paste(ic, (20 + i * cell + 10, 20 + row * cell), ic)
        sheet.save(sys.argv[2])
        return
    root = sys.argv[1]
    for folder, px in SIZES.items():
        out = os.path.join(root, 'app', 'res', folder)
        os.makedirs(out, exist_ok=True)
        img.resize((px, px), Image.LANCZOS).save(os.path.join(out, 'ic_launcher.png'), optimize=True)
        print('wrote', os.path.join(out, 'ic_launcher.png'))


main()
