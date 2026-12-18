# -*- coding: utf-8 -*-
"""Writes store/<lang>/listing.md for the translated languages and checks Play limits
(title <= 30, short <= 80, full <= 4000).  Usage: python store/tools/make_listings.py"""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from listings_a import L as A
from listings_b import L as B
from listings_c import L as C
from texts import TEXTS

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
ALL = {}
for d in (A, B, C):
    ALL.update(d)
NAMES = {'in': 'id'}  # store folder / locale code per language key


def block(head, items):
    return head + '\n' + '\n'.join('• ' + i for i in items)


def screenshot_texts(lang):
    t = TEXTS[lang]
    rows = [f'{i}. {t["h%d" % i].replace(chr(10), " ")}' for i in range(1, 8)]
    return ('## Screenshot headlines (01-07)\n' + '\n'.join(rows) + '\n\n## Feature graphic\n'
            + t['fg_title'].replace(chr(10), ' ') + ' — ' + t['fg_tag'].replace(chr(10), ' ') + '\n')


for lang, v in ALL.items():
    (title, short, intro, h_imp, i1, i2, i3, i4, h_exp, e1, e2, e3, e4, h_dup, d1, d2, h_bk, b1, b2, b3,
     h_nice, n1, n2, n3, n4, h_priv, priv, pro, contact) = v
    full = '\n\n'.join([intro, block(h_imp, [i1, i2, i3, i4]), block(h_exp, [e1, e2, e3, e4]),
                        block(h_dup, [d1, d2]), block(h_bk, [b1, b2, b3]), block(h_nice, [n1, n2, n3, n4]),
                        h_priv + '\n' + priv, pro, contact])
    folder = NAMES.get(lang, lang)
    problems = []
    if len(title) > 30: problems.append(f'title {len(title)}')
    if len(short) > 80: problems.append(f'short {len(short)}')
    if len(full) > 4000: problems.append(f'full {len(full)}')
    out = os.path.join(ROOT, 'store', folder)
    os.makedirs(out, exist_ok=True)
    open(os.path.join(out, 'listing.md'), 'w', encoding='utf-8').write(
        f'# Google Play listing — {folder}\n\n## App name (max 30)\n{title}\n\n'
        f'## Short description (max 80)\n{short}\n\n## Full description (max 4000)\n{full}\n\n'
        + screenshot_texts(lang))
    print(lang, len(title), len(short), len(full), problems or 'ok')
