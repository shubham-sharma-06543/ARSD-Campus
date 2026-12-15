"""Draw the ARSD launcher mark at every density.

The wordmark is rendered from a font at each target size rather than scaled from one bitmap, so
every density gets clean edges. The adaptive foreground keeps the word inside the middle 66dp of
the 108dp canvas, which is the area no launcher mask cuts into.
"""
from PIL import Image, ImageDraw, ImageFont
import os

NAVY = (11, 18, 32, 255)
LIGHT = (241, 245, 249, 255)
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def draw_mark(size, color, text="ARSD", width_fraction=0.62):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    target = size * width_fraction
    px = int(size)
    while px > 8:
        f = ImageFont.truetype(FONT, px)
        box = d.textbbox((0, 0), text, font=f)
        if box[2] - box[0] <= target:
            break
        px -= 2
    f = ImageFont.truetype(FONT, px)
    box = d.textbbox((0, 0), text, font=f)
    w, h = box[2] - box[0], box[3] - box[1]
    d.text(((size - w) / 2 - box[0], (size - h) / 2 - box[1]), text, font=f, fill=color)
    return img


def foreground(dp_px):
    img = Image.new("RGBA", (dp_px, dp_px), (0, 0, 0, 0))
    safe = int(dp_px * 66 / 108)
    mark = draw_mark(safe, LIGHT)
    img.alpha_composite(mark, ((dp_px - safe) // 2, (dp_px - safe) // 2))
    return img


def legacy(px, round_mask=False):
    img = Image.new("RGBA", (px, px), NAVY)
    mark = draw_mark(int(px * 0.78), LIGHT, width_fraction=0.8)
    img.alpha_composite(mark, ((px - mark.width) // 2, (px - mark.height) // 2))
    if round_mask:
        m = Image.new("L", (px, px), 0)
        ImageDraw.Draw(m).ellipse((0, 0, px - 1, px - 1), fill=255)
        img.putalpha(m)
    return img


DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
base = "app/src/main/res"
for name, scale in DENSITIES.items():
    d = os.path.join(base, "mipmap-" + name)
    os.makedirs(d, exist_ok=True)
    adaptive_px = int(round(108 * scale))
    foreground(adaptive_px).save(os.path.join(d, "ic_launcher_foreground.png"))
    foreground(adaptive_px).save(os.path.join(d, "ic_launcher_monochrome.png"))
    legacy_px = int(round(48 * scale))
    legacy(legacy_px).save(os.path.join(d, "ic_launcher.png"))
    legacy(legacy_px, round_mask=True).save(os.path.join(d, "ic_launcher_round.png"))
    print(name, "adaptive", adaptive_px, "legacy", legacy_px)
