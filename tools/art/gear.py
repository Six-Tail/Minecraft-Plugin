"""장비 등급별 설명 창. 색은 Rarity와 같아야 한다."""
from PIL import Image, ImageDraw

from common import DEEP, EDGE, KKORI, mix, rgba, save_image, save_json

SIZE, BORDER = 100, 12  # 모서리 BORDER픽셀은 그대로, 나머지는 설명 길이에 맞춰 늘어난다
EDGE_AT = 8  # 바깥 테두리가 시작하는 위치. 게임이 글자를 놓는 자리에 맞춘 값
RARITIES = {'common': '#C9CEDA', 'uncommon': '#6BE585', 'rare': '#6EC6FF', 'epic': '#C58BFF', 'legendary': '#FFB03A',
            'mythic': '#FF5C7A'}


def background(color):
    image = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    last = SIZE - 1 - EDGE_AT
    for y in range(EDGE_AT, last + 1):
        glow = max(0, 1 - (y - EDGE_AT) / 60) * .2  # 위쪽이 등급 색으로 은은하게 빛난다
        draw.line([EDGE_AT, y, last, y], fill=mix(DEEP, color, glow)[:3] + (244,))
    for corner in ((EDGE_AT, EDGE_AT), (last, EDGE_AT), (EDGE_AT, last), (last, last)):
        image.putpixel(corner, (0, 0, 0, 0))
    return image


def frame(color):
    image = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    first, last = EDGE_AT, SIZE - 1 - EDGE_AT
    draw.line([first + 1, first, last - 1, first], fill=rgba(EDGE))
    draw.line([first + 1, last, last - 1, last], fill=rgba(EDGE))
    draw.line([first, first + 1, first, last - 1], fill=rgba(EDGE))
    draw.line([last, first + 1, last, last - 1], fill=rgba(EDGE))
    top, bottom = mix(color, '#FFFFFF', .25), mix(color, '#000000', .55)
    for y in range(first + 1, last):
        amount = (y - first - 1) / (last - first - 2)
        side = tuple(int(top[i] + (bottom[i] - top[i]) * amount) for i in range(3)) + (255,)
        for x in (first + 1, last - 1):
            image.putpixel((x, y), side)
    draw.line([first + 1, first + 1, last - 1, first + 1], fill=top)
    draw.line([first + 1, last - 1, last - 1, last - 1], fill=bottom)
    for x, dx in ((first, 1), (last, -1)):  # 모서리 장식
        for y, dy in ((first, 1), (last, -1)):
            for i in range(-1, 4):
                for j in range(-1, 4):
                    if i + j <= 2:
                        image.putpixel((x + dx * i, y + dy * j), rgba(EDGE))
            bright = mix(color, '#FFFFFF', .45 if dy > 0 else 0)
            for i, j in ((0, 0), (1, 0), (0, 1)):
                image.putpixel((x + dx * i, y + dy * j), bright)
    return image


def build():
    scaling = {'gui': {'scaling': {'type': 'nine_slice', 'width': SIZE, 'height': SIZE, 'border': BORDER,
                                   'stretch_inner': True}}}
    for name, color in RARITIES.items():
        for part, image in (('background', background(color)), ('frame', frame(color))):
            path = KKORI / f'textures/gui/sprites/tooltip/gear_{name}_{part}.png'
            save_image(image, path)
            save_json(scaling, path.with_name(path.name + '.mcmeta'))
