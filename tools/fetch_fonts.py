#!/usr/bin/env python3
"""
fetch_fonts.py
Mengunduh font Rajdhani (Google Fonts, lisensi SIL OFL) ke app/src/main/res/font/
dengan nama file yang sesuai aturan resource Android (huruf kecil + underscore).

Pemakaian:  python3 tools/fetch_fonts.py
Jika gagal (tanpa internet), unduh manual dari https://fonts.google.com/specimen/Rajdhani
lalu ganti nama file menjadi: rajdhani_light.ttf, rajdhani_regular.ttf,
rajdhani_medium.ttf, rajdhani_semibold.ttf, rajdhani_bold.ttf
"""

import os
import urllib.request

BASE = 'https://github.com/google/fonts/raw/main/ofl/rajdhani/'
FILES = {
    'Rajdhani-Light.ttf': 'rajdhani_light.ttf',
    'Rajdhani-Regular.ttf': 'rajdhani_regular.ttf',
    'Rajdhani-Medium.ttf': 'rajdhani_medium.ttf',
    'Rajdhani-SemiBold.ttf': 'rajdhani_semibold.ttf',
    'Rajdhani-Bold.ttf': 'rajdhani_bold.ttf',
}


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    out_dir = os.path.normpath(os.path.join(here, '..', 'app', 'src', 'main', 'res', 'font'))
    os.makedirs(out_dir, exist_ok=True)
    for remote, local in FILES.items():
        target = os.path.join(out_dir, local)
        print(f'Mengunduh {remote} -> {target}')
        urllib.request.urlretrieve(BASE + remote, target)
    print('Font Rajdhani siap.')


if __name__ == '__main__':
    main()
