# -*- coding: utf-8 -*-
"""Captures the raw store screenshots for one language on emulator-5580 (never touches a phone).
Usage: python capture.py <lang>      -> store/source/<lang>/*.png
Layout coordinates are for the 1080x2400 Pixel 6 emulator; RTL languages (ar) are mirrored."""
import os, subprocess, sys, time
sys.path.insert(0, os.path.dirname(__file__))
import testdata

lang = sys.argv[1]
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'store', 'source', lang)
os.makedirs(OUT, exist_ok=True)
A = os.path.expandvars(r'%LOCALAPPDATA%/Android/Sdk/platform-tools/adb.exe')
S = [A, '-s', 'emulator-5580']
ENV = dict(os.environ, MSYS_NO_PATHCONV='1')
PKG = 'com.mea.contact_import_export'
LOCALE = {'in': 'id', 'zh': 'zh-CN', 'pt': 'pt-BR'}.get(lang, lang)
RTL = lang == 'ar'


def adb(*a, out=False):
    r = subprocess.run(S + list(a), env=ENV, capture_output=True)
    return r.stdout if out else None


def tap(x, y, mirror=True):
    adb('shell', 'input', 'tap', str(1080 - x if (RTL and mirror) else x), str(y))
    time.sleep(1.2)


def shot(name):
    data = adb('exec-out', 'screencap', '-p', out=True)
    open(os.path.join(OUT, name + '.png'), 'wb').write(data)


def night(on):
    adb('shell', 'cmd', 'uimode', 'night', 'yes' if on else 'no')
    time.sleep(2)


TAB = {'contacts': (130, 2200), 'import': (400, 2200), 'export': (680, 2200), 'settings': (950, 2200)}

adb('shell', 'cmd', 'uimode', 'night', 'no')
testdata.main(lang)
adb('shell', 'pm', 'clear', PKG)
for p in ('READ_CONTACTS', 'WRITE_CONTACTS'):
    adb('shell', 'pm', 'grant', PKG, f'android.permission.{p}')
adb('shell', 'cmd', 'locale', 'set-app-locales', PKG, '--locales', LOCALE)
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'monkey', '-p', PKG, '-c', 'android.intent.category.LAUNCHER', '1')
time.sleep(7)

# Pro (test store) so no ad dialogs appear
tap(*TAB['settings']); time.sleep(1)
tap(850, 575); time.sleep(3)
adb('shell', 'input', 'tap', '330' if RTL else '748', '1360'); time.sleep(4)          # RevenueCat test dialog (system LTR)

# import flow
tap(*TAB['import']); time.sleep(1)
tap(540, 810); tap(540, 1020); time.sleep(3)
adb('shell', 'input', 'tap', '296', '1000'); time.sleep(3)            # system file picker, newest file
tap(540, 456); adb('shell', 'input', 'text', '44'); time.sleep(1)
adb('shell', 'input', 'keyevent', '4'); time.sleep(1)
shot('preview_light')
tap(540, 2226); time.sleep(5)
tap(*TAB['import']); time.sleep(2); shot('import_light')
tap(*TAB['contacts']); time.sleep(2); shot('contacts_light')
tap(950, 755); time.sleep(2); shot('duplicates_light')
tap(950, 562); time.sleep(1)                                          # deselect all
tap(*TAB['export']); time.sleep(2); shot('export_light')
night(True); shot('export_dark')
tap(*TAB['settings']); time.sleep(2); shot('settings_dark')
night(False)

# backups: five entries in different minutes
tap(540, 890); time.sleep(2)
tap(932, 494); time.sleep(1)
for _ in range(5):
    tap(540, 697); time.sleep(62)
shot('backups_after')
print('captured', lang)
