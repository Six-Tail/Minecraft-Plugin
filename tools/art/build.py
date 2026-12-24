"""리소스팩의 그림과 글꼴 설정을 다시 만든다.

    python tools/art/build.py --pixel-font Galmuri11.ttf

Pillow와 NumPy가 필요하다. 데미지 숫자에는 다음 폰트를 쓴다 (둘 다 OFL 1.1).
  --digit-font  Noto Sans KR 가변 폰트 (Windows 11에 포함)
  --pixel-font  Galmuri11.ttf (https://github.com/quiple/galmuri)
--only로 일부만 만들 수 있으며, damage를 빼면 폰트를 지정하지 않아도 된다.
"""
import argparse

import armor
import book
import cash
import damage
import gear
import helmet
import hud
import menus
import skills
import weapons

PARTS = ('cash', 'book', 'menus', 'hud', 'gear', 'weapons', 'armor', 'damage')


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--only', nargs='+', choices=PARTS, default=PARTS)
    parser.add_argument('--digit-font', default='C:/Windows/Fonts/NotoSansKR-VF.ttf')
    parser.add_argument('--pixel-font')
    options = parser.parse_args()
    if 'damage' in options.only and not options.pixel_font:
        parser.error('damage를 만들려면 --pixel-font가 필요합니다.')

    if 'cash' in options.only:
        cash.build()
    if 'book' in options.only:
        book.build()
    if 'menus' in options.only:
        menus.build()
    if 'hud' in options.only:
        hud.build()
    if 'gear' in options.only:
        gear.build()
    if 'weapons' in options.only:
        weapons.build()
        skills.build()
    if 'armor' in options.only:
        armor.build()
        helmet.build()
    if 'damage' in options.only:
        damage.build(options.digit_font, options.pixel_font)
    print('완료:', ', '.join(options.only))


if __name__ == '__main__':
    main()
