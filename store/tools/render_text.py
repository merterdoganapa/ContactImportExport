"""Renders headline/tagline text to transparent PNGs with Edge (headless) so every script
(Arabic, Hindi, Thai, CJK...) is shaped correctly. Pillow here has no raqm, so PIL text is not used.

render(lang, T) -> dict key -> PIL RGBA image   keys: h1..h7 (1080 wide, centered),
                                                       fg_title, fg_tag (left aligned, 2x scale)
"""
import html, os, subprocess, tempfile
from PIL import Image

EDGE = r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'
FONTS = {
    'default': '"Segoe UI","Nirmala UI","Leelawadee UI","Microsoft YaHei","Yu Gothic","Malgun Gothic",Arial',
    'zh': '"Microsoft YaHei","Segoe UI"',
    'ja': '"Yu Gothic","Segoe UI"',
    'ko': '"Malgun Gothic","Segoe UI"',
    'hi': '"Nirmala UI","Segoe UI"',
    'th': '"Leelawadee UI","Segoe UI"',
    'ar': '"Segoe UI",Arial',
}
BLOCK_H = 340
HL_KEYS = ['h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'h7']


def render(lang, T):
    rtl = lang == 'ar'
    fam = FONTS.get(lang, FONTS['default'])
    blocks = []  # (key, text, size, lh, color, weight, align, maxw)
    for k in HL_KEYS:
        blocks.append((k, T[k], 90, 116, '#fff', 700, 'center', 960))
    blocks.append(('fg_title', T['fg_title'], 108, 120, '#fff', 700, 'left', 840))
    blocks.append(('fg_tag', T['fg_tag'], 50, 64, '#dcecff', 400, 'left', 840))
    parts = []
    for i, (k, text, size, lh, color, weight, align, maxw) in enumerate(blocks):
        lines = ''.join(f'<div class="l">{html.escape(l)}</div>' for l in text.split('\n'))
        parts.append(
            f'<div class="b" data-size="{size}" data-maxw="{maxw}" style="top:{i * BLOCK_H}px;'
            f'font-size:{size}px;line-height:{lh}px;color:{color};font-weight:{weight};text-align:{align}">{lines}</div>')
    doc = f'''<!doctype html><html lang="{lang}" dir="{'rtl' if rtl else 'ltr'}"><meta charset="utf-8">
<style>html,body{{margin:0;background:transparent}}
.b{{position:absolute;left:0;width:1080px;font-family:{fam};
text-shadow:0 4px 0 rgba(6,30,80,.35)}}
.l{{white-space:nowrap;display:block;width:max-content;max-width:none;
margin:0 {'auto' if True else '0'}}}
.b[style*="left"] .l{{}}
</style><body>{''.join(parts)}
<script>
document.querySelectorAll('.b').forEach(b=>{{
  let s=parseFloat(b.dataset.size), mw=parseFloat(b.dataset.maxw);
  const lines=[...b.querySelectorAll('.l')];
  const w=()=>Math.max(...lines.map(l=>l.getBoundingClientRect().width));
  while(w()>mw && s>20){{ s-=2; b.style.fontSize=s+'px'; b.style.lineHeight=(s*1.29)+'px'; }}
  if(b.style.textAlign==='left'){{ lines.forEach(l=>l.style.margin='0 auto 0 0'); }}
}});
</script></body></html>'''
    tmp = tempfile.mkdtemp()
    page = os.path.join(tmp, 'p.html')
    png = os.path.join(tmp, 'p.png')
    open(page, 'w', encoding='utf-8').write(doc)
    h = BLOCK_H * len(blocks)
    subprocess.run([EDGE, '--headless=new', '--disable-gpu', '--hide-scrollbars', '--user-data-dir=' + os.path.join(tmp, 'profile'), '--force-device-scale-factor=1',
                    '--default-background-color=00000000', f'--window-size=1080,{h}',
                    f'--screenshot={png}', 'file:///' + page.replace('\\', '/')],
                   check=True, capture_output=True, timeout=120)
    import time
    for _ in range(120):                      # Edge may return before the screenshot is written
        if os.path.exists(png) and os.path.getsize(png) > 0:
            time.sleep(0.5)
            break
        time.sleep(0.5)
    sheet = Image.open(png).convert('RGBA')
    out = {}
    for i, b in enumerate(blocks):
        out[b[0]] = sheet.crop((0, i * BLOCK_H, 1080, (i + 1) * BLOCK_H))
    return out


if __name__ == '__main__':
    import sys
    sys.path.insert(0, os.path.dirname(__file__))
    from texts import TEXTS
    lang = sys.argv[1]
    r = render(lang, TEXTS[lang])
    bg = Image.new('RGBA', (1080, BLOCK_H * 3), (40, 110, 220, 255))
    for i, k in enumerate(['h1', 'fg_title', 'fg_tag']):
        bg.alpha_composite(r[k], (0, i * BLOCK_H))
    bg.save(os.path.join(tempfile.gettempdir(), f'rt_{lang}.png'))
    print(os.path.join(tempfile.gettempdir(), f'rt_{lang}.png'))
