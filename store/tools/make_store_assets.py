"""Generates Play Store screenshots (panoramic story) and the feature graphic.

Usage (from project root):  python store/tools/make_store_assets.py en
Inputs : store/source/<lang>/*.png   (raw emulator captures, 1080x2400)
Outputs: store/<lang>/screenshots/<lang>_NN.png (1080x1920), store/<lang>/<lang>_feature-graphic.png (1024x500)
Headlines come from store/tools/texts.py (per language).
"""
import math, os, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, os.path.dirname(__file__))
from texts import TEXTS
from render_text import render as render_text

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
lang = sys.argv[1] if len(sys.argv) > 1 else 'en'
T = TEXTS[lang]
TXT = render_text(lang, T)
SRC = os.path.join(ROOT, 'store', 'source', lang)
OUT = os.path.join(ROOT, 'store', lang)
os.makedirs(os.path.join(OUT, 'screenshots'), exist_ok=True)

FW, FH = 1080, 1920
FRAMES = [  # (source capture, headline key)
    ('contacts_light', 'h1'), ('import_light', 'h2'), ('preview_light', 'h3'),
    ('export_light', 'h4'), ('duplicates_light', 'h5'), ('backups_after', 'h6'), ('settings_dark', 'h7'),
]
N = len(FRAMES)
C1, C2 = (0x3B, 0x9C, 0xFF), (0x17, 0x45, 0x8C)
ACCENT = (0x8F, 0xE3, 0xFF)
FONT_B = 'C:/Windows/Fonts/segoeuib.ttf'
FONT_R = 'C:/Windows/Fonts/segoeui.ttf'


def font(path, size):
    return ImageFont.truetype(path, size)


def background(w, h):
    """Wide gradient that shifts blue -> deep blue left to right, with soft diagonal."""
    g = Image.new('RGB', (256, 64))
    px = g.load()
    for x in range(256):
        for y in range(64):
            t = min(1, max(0, (x / 255) * 0.85 + (y / 63) * 0.15))
            # ping-pong so the strip loops visually: light -> deep -> light-ish
            t = 1 - abs(2 * t - 1) * 0.0 if False else t
            px[x, y] = tuple(int(C1[i] * (1 - t) + C2[i] * t) for i in range(3))
    return g.resize((w, h), Image.BICUBIC).convert('RGBA')


def glows(w, h):
    layer = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for fx, fy, r, col in ((0.06, 0.12, 520, (120, 200, 255, 110)), (0.30, 0.95, 620, (90, 170, 255, 80)),
                           (0.55, 0.28, 560, (130, 215, 255, 90)), (0.78, 0.98, 640, (60, 120, 230, 110)),
                           (0.95, 0.15, 560, (140, 200, 255, 90))):
        x, y = int(fx * w), int(fy * h)
        d.ellipse([x - r, y - r, x + r, y + r], fill=col)
    return layer.filter(ImageFilter.GaussianBlur(160))


def decorations(w, h):
    """Translucent rings, a flowing ribbon and dots that cross frame seams."""
    S = 1
    layer = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    # big rings centred on seams
    for i in range(1, N):
        cx = i * FW
        for r, a in ((520, 26), (380, 20), (250, 16)):
            d.ellipse([cx - r, 1180 - r, cx + r, 1180 + r], outline=(255, 255, 255, a), width=6)
    # flowing ribbon (sine) across everything, behind phones
    pts_top, pts_bot = [], []
    for x in range(0, w + 8, 8):
        y = 1500 + math.sin(x / w * math.pi * 2 * 2.5) * 150
        pts_top.append((x, y))
        pts_bot.append((x, y + 130))
    d.polygon(pts_top + pts_bot[::-1], fill=(255, 255, 255, 48))
    pts_top2 = [(x, y - 60) for x, y in pts_top]
    d.line(pts_top2, fill=(*ACCENT, 200), width=7, joint='curve')
    # dots
    import random
    rnd = random.Random(7)
    for _ in range(70):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        r = rnd.choice((4, 6, 9))
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255, rnd.randint(30, 80)))
    return layer


def chip(text, accent=False):
    f = font(FONT_B, 40)
    tw = int(f.getlength(text))
    w, h = tw + 130, 104
    im = Image.new('RGBA', (w + 40, h + 40), (0, 0, 0, 0))
    sh = Image.new('RGBA', im.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([20, 28, 20 + w, 28 + h], 52, fill=(8, 30, 70, 120))
    im.alpha_composite(sh.filter(ImageFilter.GaussianBlur(14)))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([20, 20, 20 + w, 20 + h], 52, fill=(255, 255, 255, 255))
    ini = ''.join(p[0] for p in text.split()[:2]).upper()
    d.ellipse([34, 32, 34 + 80, 32 + 80], fill=(0xDD, 0xEB, 0xFF))
    fi = font(FONT_B, 32)
    d.text((34 + 40, 32 + 40), ini, font=fi, fill=(0x31, 0x5D, 0x8A), anchor='mm')
    d.text((130, 20 + h // 2), text, font=f, fill=(0x12, 0x1B, 0x2B), anchor='lm')
    return im


def prepare(path):
    im = Image.open(path).convert('RGB')
    name = os.path.basename(path)
    def stitch(*boxes):
        parts = [im.crop((0, a, im.width, b)) for a, b in boxes]
        out = Image.new('RGB', (im.width, sum(p.height for p in parts)))
        y = 0
        for pt in parts:
            out.paste(pt, (0, y)); y += pt.height
        return out
    if name.startswith('duplicates_light'):      # drop title/search so the Merge bar stays visible
        return stitch((0, 120), (480, 2400))
    if name.startswith('settings_dark'):         # drop the Account ID row (found by its text, layout differs per language)
        px = im.load()
        ys = [y for y in range(1250, 1700)
              if any(sum(px[x, y]) > 270 for x in range(680, 700))]
        if ys:
            cy = ys[0] + 14
            return stitch((0, cy - 70), (cy + 70, im.height))
        return im
    if name.startswith('backups_after'):         # short screen: end the phone early
        return im
    return im


def phone(shot_path, width):
    shot = prepare(shot_path)
    sw = width
    sh = int(shot.height * sw / shot.width)
    shot = shot.resize((sw, sh), Image.LANCZOS)
    bez = 20
    rad = 84
    W, H = sw + bez * 2, sh + bez * 2
    S = 2
    mask = Image.new('L', (sw * S, sh * S), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, sw * S - 1, sh * S - 1], (rad - bez) * S, fill=255)
    mask = mask.resize((sw, sh), Image.LANCZOS)
    body = Image.new('RGBA', (W * S, H * S), (0, 0, 0, 0))
    bd = ImageDraw.Draw(body)
    bd.rounded_rectangle([0, 0, W * S - 1, H * S - 1], rad * S, fill=(14, 20, 32, 255))
    bd.rounded_rectangle([4 * S, 4 * S, (W - 4) * S - 1, (H - 4) * S - 1], (rad - 4) * S,
                         outline=(70, 82, 104, 255), width=3 * S)
    body = body.resize((W, H), Image.LANCZOS)
    body.paste(shot, (bez, bez), mask)
    # punch-hole camera
    ImageDraw.Draw(body).ellipse([W // 2 - 14, bez + 20, W // 2 + 14, bez + 48], fill=(10, 14, 22, 255))
    return body


def shadowed(im, blur=40, off=(0, 30), alpha=140):
    pad = blur * 3
    out = Image.new('RGBA', (im.width + pad * 2, im.height + pad * 2), (0, 0, 0, 0))
    sh = Image.new('RGBA', out.size, (0, 0, 0, 0))
    a = im.split()[3].point(lambda v: int(v * alpha / 255))
    blk = Image.new('RGBA', im.size, (6, 22, 56, 255))
    blk.putalpha(a)
    sh.paste(blk, (pad + off[0], pad + off[1]))
    out.alpha_composite(sh.filter(ImageFilter.GaussianBlur(blur)))
    out.alpha_composite(im, (pad, pad))
    return out, pad


def headline(canvas, cx, key):
    img = TXT[key]
    canvas.alpha_composite(img, (cx - img.width // 2, 160))


def build_screens():
    W = FW * N
    canvas = background(W, FH)
    canvas.alpha_composite(glows(W, FH))
    canvas.alpha_composite(decorations(W, FH))
    phone_w = 820
    for i, (src, key) in enumerate(FRAMES):
        cx = i * FW + FW // 2
        ph = phone(os.path.join(SRC, src + '.png'), phone_w)
        sph, pad = shadowed(ph)
        canvas.alpha_composite(sph, (cx - ph.width // 2 - pad, 520 - pad))
        headline(canvas, cx, key)
    for i in range(N):
        frame = canvas.crop((i * FW, 0, (i + 1) * FW, FH)).convert('RGB')
        frame.save(os.path.join(OUT, 'screenshots', f'{lang}_{i + 1:02d}.png'), optimize=True)
    canvas.convert('RGB').resize((W // 4, FH // 4), Image.LANCZOS).save(os.path.join(OUT, f'{lang}_panorama-preview.png'))


def build_feature():
    W, H = 1024, 500
    S = 2
    bg = background(W * S, H * S)
    bg.alpha_composite(glows(W * S, H * S))
    bg.alpha_composite(decorations(W * S, H * S).resize((W * S, H * S)))
    icon = Image.open(os.path.join(ROOT, 'store', 'ic_launcher_512.png')).convert('RGBA').resize((150 * S, 150 * S), Image.LANCZOS)
    m = Image.new('L', icon.size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, icon.width - 1, icon.height - 1], 34 * S, fill=255)
    icon.putalpha(m)
    sic, pad = shadowed(icon, blur=24, off=(0, 14))
    bg.alpha_composite(sic, (60 * S - pad, 60 * S - pad))
    d = ImageDraw.Draw(bg)
    bg.alpha_composite(TXT['fg_title'], (60 * S, 240 * S - 60))
    bg.alpha_composite(TXT['fg_tag'], (60 * S, 392 * S - 60))
    # two phones on the right: light + dark, tilted
    for shot, x, y, ang in (('contacts_light', 575, 38, -6), ('export_dark', 790, 30, 6)):
        ph = phone(os.path.join(SRC, shot + '.png'), 176 * S)
        ph = ph.rotate(ang, resample=Image.BICUBIC, expand=True)
        sph, pad = shadowed(ph, blur=20, off=(0, 14))
        bg.alpha_composite(sph, (x * S - pad, y * S - pad))
    bg.convert('RGB').resize((W, H), Image.LANCZOS).save(os.path.join(OUT, f'{lang}_feature-graphic.png'), optimize=True)


build_screens()
build_feature()
import shutil
shutil.copy(os.path.join(ROOT, 'store', 'ic_launcher_512.png'), os.path.join(OUT, f'{lang}_icon-512.png'))
print('done', lang)
