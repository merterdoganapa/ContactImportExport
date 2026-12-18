# -*- coding: utf-8 -*-
"""Collects every store/<lang>/listing.md into one store/store_listings.csv (UTF-8 with BOM, opens in Excel/Sheets).
Columns: play_locale, folder, title, short_description, full_description, screenshot_headlines (if present)."""
import csv, os, re
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
PLAY = {'en': 'en-US', 'tr': 'tr-TR', 'ar': 'ar', 'de': 'de-DE', 'es': 'es-ES', 'fr': 'fr-FR', 'hi': 'hi-IN',
        'id': 'id', 'it': 'it-IT', 'ja': 'ja-JP', 'ko': 'ko-KR', 'nl': 'nl-NL', 'pl': 'pl-PL', 'pt': 'pt-BR',
        'ro': 'ro', 'ru': 'ru-RU', 'th': 'th', 'uk': 'uk', 'vi': 'vi', 'zh': 'zh-CN'}
rows = []
for lang, loc in PLAY.items():
    t = open(os.path.join(ROOT, lang, 'listing.md'), encoding='utf-8').read()
    secs = {}
    for m in re.finditer(r'^## (.+?)\n(.*?)(?=^## |\Z)', t, re.S | re.M):
        secs[m.group(1).split(' (')[0].strip().lower()] = m.group(2).strip()
    pick = lambda *keys: next((secs[k] for k in secs if any(k.startswith(x) for x in keys)), '')
    row = [loc, lang, pick('app name', 'title', 'uygulama'), pick('short', 'kısa'), pick('full', 'tam'), pick('screenshot')]
    print(lang, len(row[2]), len(row[3]), len(row[4]), 'MISSING' if not all(row[2:5]) else '')
    rows.append(row)
with open(os.path.join(ROOT, 'store_listings.csv'), 'w', encoding='utf-8-sig', newline='') as f:
    w = csv.writer(f)
    w.writerow(['play_locale', 'folder', 'title', 'short_description', 'full_description', 'screenshot_headlines'])
    w.writerows(rows)
