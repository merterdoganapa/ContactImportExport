# -*- coding: utf-8 -*-
"""Loads fictional per-language test data on emulator-5580 (16 contacts) and writes the 5-contact
import VCF to the emulator Downloads folder.  Usage: python testdata.py <lang>
Phone numbers are reserved fiction ranges (US 555-01xx, Ofcom drama 07700 900xxx)."""
import os, subprocess, sys, tempfile, unicodedata
sys.path.insert(0, os.path.dirname(__file__))
from testdata_langs import DATA, ORG_IDX, MAIL_IDX

PHONES = ['+1 555-010-0101', '+1 555-010-0102', '(555) 010-0102', '+1 555-010-0103', '555-010-0103',
          '+1 555-010-0104', '+1 555-010-0105', '+1 555-010-0106', '+1 555-010-0107', '+1 555-010-0108',
          '+1 555-010-0109', '+1 555-010-0110', '+1 555-010-0111', '+1 555-010-0112', '+1 555-010-0113',
          '+1 555-010-0114']
IMPORT_PHONES = ['07700 900101', '07700 900102', '07700 900103', '07700 900104', '07700 900105']
EXTRA = str.maketrans({'ł': 'l', 'Ł': 'L', 'ı': 'i', 'İ': 'I', 'ø': 'o', 'đ': 'd', 'Đ': 'D', 'ß': 'ss'})


def ascii_mail(name):
    n = unicodedata.normalize('NFKD', name.translate(EXTRA))
    n = ''.join(c for c in n if not unicodedata.combining(c))
    return ('.'.join(n.lower().replace("'", '').split())) + '@example.com'


def split(name):
    if ' ' in name:
        g, f = name.rsplit(' ', 1)
        return g, f
    return '', name


def mail_for(d, idx, name):
    rom = d.get('rom')
    if rom:
        return (rom[idx] + '@example.com') if rom[idx] else ''
    return ascii_mail(name)


def main(lang):
    A = os.path.expandvars(r'%LOCALAPPDATA%/Android/Sdk/platform-tools/adb.exe')
    S = [A, '-s', 'emulator-5580']
    env = dict(os.environ, MSYS_NO_PATHCONV='1')
    tmp = tempfile.mkdtemp()
    d = DATA[lang]
    U = 'content://com.android.contacts/'
    lines = [f'content delete --uri {U}raw_contacts >/dev/null 2>&1']
    for i, (name, phone) in enumerate(zip(d['people'], PHONES)):
        g, f = split(name)
        lines.append(f'content insert --uri {U}raw_contacts --bind account_type:n: --bind account_name:n:')
        lines.append(f'ID=$(content query --uri {U}raw_contacts --projection _id --sort "_id DESC" | head -1 | sed "s/.*_id=//")')
        gb = f' --bind data2:s:"{g}"' if g else ''
        lines.append(f'content insert --uri {U}data --bind raw_contact_id:i:$ID --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:"{name}"{gb} --bind data3:s:"{f}"')
        lines.append(f'content insert --uri {U}data --bind raw_contact_id:i:$ID --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:"{phone}" --bind data2:i:2')
        if i in MAIL_IDX:
            lines.append(f'content insert --uri {U}data --bind raw_contact_id:i:$ID --bind mimetype:s:vnd.android.cursor.item/email_v2 --bind data1:s:"{mail_for(d, i, name)}" --bind data2:i:1')
        if i in ORG_IDX:
            org = d['orgs'][ORG_IDX.index(i)]
            lines.append(f'content insert --uri {U}data --bind raw_contact_id:i:$ID --bind mimetype:s:vnd.android.cursor.item/organization --bind data1:s:"{org}"')
    sh = os.path.join(tmp, 'contacts.sh')
    open(sh, 'w', encoding='utf-8', newline='\n').write('\n'.join(lines) + '\n')
    vcf = os.path.join(tmp, f'{lang}_new_contacts.vcf')
    out = ''
    for j, (name, p) in enumerate(zip(d['imports'], IMPORT_PHONES)):
        g, f = split(name)
        out += (f"BEGIN:VCARD\r\nVERSION:3.0\r\nFN:{name}\r\nN:{f};{g};;;\r\nTEL;TYPE=CELL:{p}\r\n"
                f"EMAIL;TYPE=INTERNET:{mail_for(d, 16 + j, name)}\r\nEND:VCARD\r\n")
    open(vcf, 'w', encoding='utf-8', newline='').write(out)
    subprocess.run(S + ['push', sh, '/data/local/tmp/contacts.sh'], check=True, env=env, capture_output=True)
    subprocess.run(S + ['shell', 'sh /data/local/tmp/contacts.sh'], check=True, env=env, capture_output=True)
    subprocess.run(S + ['push', vcf, f'/sdcard/Download/{lang}_new_contacts.vcf'], check=True, env=env, capture_output=True)
    print('loaded', lang)


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'en')
