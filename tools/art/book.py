"""마법 책과 그 메뉴의 아이콘. 크게 그린 뒤 줄여서 가장자리를 부드럽게 한다."""
import math

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from common import mix, rgba, save_held_item, save_item

BIG = 512
VIOLET, GOLD, CREAM = '#8A5CE0', '#E8B23C', '#FFF0C8'


def layer():
    image = Image.new('RGBA', (BIG, BIG), (0, 0, 0, 0))
    return image, ImageDraw.Draw(image)


def paint(target, shape, top, bottom, outline='#160F22', width=14):
    """shape(draw, fill)로 그린 모양을 위아래로 번지는 색으로 칠하고 어두운 테두리와 윗면의 빛을 더한다."""
    mask = Image.new('L', (BIG, BIG), 0)
    shape(ImageDraw.Draw(mask), 255)
    gradient = Image.new('RGBA', (1, BIG))
    box = mask.getbbox()
    for y in range(BIG):
        gradient.putpixel((0, y), mix(top, bottom, min(1, max(0, (y - box[1]) / (box[3] - box[1])))))
    border = mask.filter(ImageFilter.GaussianBlur(width / 2)).point(lambda v: 255 if v > 12 else 0)
    target.paste(Image.new('RGBA', target.size, rgba(outline)), (0, 0), ImageChops.lighter(border, mask))
    target.paste(gradient.resize((BIG, BIG)), (0, 0), mask)
    lit = ImageChops.subtract(mask, ImageChops.offset(mask, 5, 9)).filter(ImageFilter.GaussianBlur(2))
    target.paste(Image.new('RGBA', target.size, mix(top, '#FFFFFF', .7)), (0, 0), lit.point(lambda v: int(v * .7)))


def polygon(points):
    return lambda draw, fill: draw.polygon(points, fill=fill)


def rounded(box, radius):
    return lambda draw, fill: draw.rounded_rectangle(box, radius, fill=fill)


def ellipse(box):
    return lambda draw, fill: draw.ellipse(box, fill=fill)


def star(cx, cy, outer, inner, points=5, turn=-90):
    return [(cx + math.cos(math.radians(turn + 180 / points * i)) * (inner if i % 2 else outer),
             cy + math.sin(math.radians(turn + 180 / points * i)) * (inner if i % 2 else outer)) for i in range(points * 2)]


def rotated(image, angle):
    return image.rotate(angle, Image.BICUBIC, center=(BIG / 2, BIG / 2))


def closed():
    """비스듬히 놓인, 금장식과 보석이 달린 책"""
    image, draw = layer()
    paint(image, rounded([112, 70, 418, 462], 26), '#4A2A86', '#2A1553')  # 뒤표지
    paint(image, rounded([128, 396, 410, 446], 14), '#FFF3D2', '#CDB184', width=6)  # 책장
    for y in range(406, 444, 9):
        draw.line([140, y, 404, y], fill=rgba('#A98C5C'), width=3)
    paint(image, rounded([96, 52, 404, 408], 26), '#7F4FD6', '#43237F')  # 앞표지
    paint(image, rounded([96, 52, 146, 408], 20), '#5E36A8', '#34195F', width=6)  # 책등
    for y in (96, 340):
        paint(image, rounded([92, y, 150, y + 24], 8), '#FFDF86', '#B9781F', width=6)
    draw.rounded_rectangle([172, 82, 376, 378], 16, outline=rgba(GOLD), width=9)
    for x, y, dx, dy in ((172, 82, 1, 1), (376, 82, -1, 1), (172, 378, 1, -1), (376, 378, -1, -1)):  # 모서리 장식
        paint(image, polygon([(x - 8 * dx, y - 8 * dy), (x + 62 * dx, y - 8 * dy), (x - 8 * dx, y + 62 * dy)]),
              '#FFE69A', '#B9781F', width=5)
    paint(image, polygon(star(274, 230, 96, 40, 8)), '#FFE08A', '#C0801F', width=7)
    glow, glow_draw = layer()
    glow_draw.ellipse([204, 160, 344, 300], fill=rgba('#7FF0FF', 170))
    image.alpha_composite(glow.filter(ImageFilter.GaussianBlur(16)))
    paint(image, polygon([(274, 176), (316, 230), (274, 284), (232, 230)]), '#D6FFFF', '#23A6D8', width=7)
    draw.polygon([(274, 190), (274, 230), (244, 230)], fill=rgba('#FFFFFF', 190))
    return rotated(image, 14)


def contacts():
    image, draw = layer()
    paint(image, rounded([98, 60, 420, 452], 34), '#A77BF0', '#5A32A6')
    paint(image, rounded([140, 92, 392, 420], 20), '#FFF6DC', '#E3CB9C', width=5)
    for y in (120, 206, 292, 378):
        paint(image, rounded([72, y - 12, 126, y + 14], 12), '#FFE69A', '#B9781F', width=5)
    paint(image, ellipse([214, 138, 318, 242]), '#8A5CE0', '#5A32A6', width=6)
    paint(image, lambda d, f: d.pieslice([172, 262, 360, 470], 180, 360, fill=f), '#8A5CE0', '#5A32A6', width=6)
    return image


def world_map():
    image, draw = layer()
    for i, (x, y) in enumerate(((52, 110), (188, 74), (324, 110))):
        slope = 36 if i % 2 else -36
        paint(image, polygon([(x, y), (x + 136, y + slope), (x + 136, y + slope + 312), (x, y + 312)]),
              '#FFF0C4' if i != 1 else '#E8CD94', '#DDB878' if i != 1 else '#C49E60', width=8)
    points = [(96, 340), (150, 280), (210, 300), (262, 236), (320, 250)]
    for a, b in zip(points, points[1:]):
        for step in range(3):
            t0, t1 = step / 3, step / 3 + .18
            draw.line([a[0] + (b[0] - a[0]) * t0, a[1] + (b[1] - a[1]) * t0, a[0] + (b[0] - a[0]) * t1, a[1] + (b[1] - a[1]) * t1],
                      fill=rgba('#7A4A24'), width=16)
    paint(image, lambda d, f: (d.ellipse([314, 116, 426, 228], fill=f), d.polygon([(322, 196), (418, 196), (370, 300)], fill=f)),
          '#FF8A6E', '#C22F2F', width=8)
    draw.ellipse([350, 150, 390, 190], fill=rgba('#FFF0E0'))
    return image


def person(image, x, y, size, top, bottom):
    paint(image, lambda d, f: d.pieslice([x - size, y + size * .25, x + size, y + size * 2.5], 180, 360, fill=f), top, bottom, width=9)
    paint(image, ellipse([x - size * .56, y - size * .9, x + size * .56, y + size * .22]), mix_hex(top, .25), top, width=9)


def mix_hex(color, amount):
    return '#%02X%02X%02X' % mix(color, '#FFFFFF', amount)[:3]


def party():
    image, _ = layer()
    person(image, 146, 210, 104, '#5FB4E8', '#2A6CA8')
    person(image, 366, 210, 104, '#5FB4E8', '#2A6CA8')
    person(image, 256, 230, 134, '#8FE0FF', '#2F8FD0')
    return image


def bell(quiet):
    image, draw = layer()
    top, bottom = ('#A9ABBC', '#5C5E72') if quiet else ('#FFE28C', '#C27E1E')
    paint(image, ellipse([212, 372, 300, 456]), top, bottom)
    paint(image, ellipse([222, 44, 290, 112]), top, bottom)
    paint(image, lambda d, f: (d.pieslice([126, 80, 386, 380], 180, 360, fill=f),
                               d.polygon([(126, 228), (386, 228), (404, 340), (446, 396), (66, 396), (108, 340)], fill=f)), top, bottom)
    if quiet:
        for width, color in ((74, '#160F22'), (46, '#F0584A')):
            draw.line([94, 88, 420, 436], fill=rgba(color), width=width)
            for x, y in ((94, 88), (420, 436)):
                draw.ellipse([x - width / 2, y - width / 2, x + width / 2, y + width / 2], fill=rgba(color))
    return image


def stats():
    image, _ = layer()
    for i, (height, top, bottom) in enumerate(((150, '#FF9A7A', '#C8402E'), (240, '#8CE59A', '#2E9A50'), (330, '#8FC4FF', '#2F6CC0'))):
        paint(image, rounded([72 + i * 128, 440 - height, 168 + i * 128, 440], 16), top, bottom)
    paint(image, polygon(star(146, 142, 92, 40)), '#FFF0A8', '#E09A22', width=10)
    return image


def skills():
    image, _ = layer()
    paint(image, polygon(star(256, 256, 226, 78, 4)), '#9FB8FF', '#3A54D0')
    paint(image, polygon(star(256, 256, 138, 50, 4, -45)), '#E4F0FF', '#8FA8FF', width=8)
    paint(image, ellipse([206, 206, 306, 306]), '#FFFFFF', '#CFE0FF', width=5)
    return image


def enhance():
    image, _ = layer()
    paint(image, polygon([(70, 250), (420, 250), (452, 300), (330, 336), (316, 380), (376, 440), (136, 440), (196, 380), (182, 336),
                          (110, 316)]), '#C4C9DA', '#5A6078')
    paint(image, polygon([(256, 40), (342, 142), (292, 142), (292, 214), (220, 214), (220, 142), (170, 142)]), '#FFD27A', '#E0601E')
    return image


def skins():
    image, draw = layer()
    paint(image, lambda d, f: d.ellipse([44, 76, 468, 446], fill=f), '#F3D9A8', '#B98548')
    draw.ellipse([276, 318, 366, 396], fill=rgba('#160F22'))
    draw.ellipse([288, 328, 356, 388], fill=(0, 0, 0, 0))
    for x, y, top, bottom in ((140, 214, '#FF8E80', '#D0342C'), (236, 146, '#FFE48A', '#E09A1E'), (350, 176, '#93EBA2', '#2E9A50'),
                              (150, 320, '#9CC8FF', '#2F6CC0')):
        paint(image, ellipse([x - 42, y - 38, x + 42, y + 38]), top, bottom, width=7)
    return image


def whisper():
    """봉인된 편지"""
    image, draw = layer()
    paint(image, rounded([44, 112, 468, 410], 24), '#FFF6DC', '#DDBF88')
    draw.line([(60, 396), (214, 262)], fill=rgba('#B8945A'), width=9)
    draw.line([(452, 396), (298, 262)], fill=rgba('#B8945A'), width=9)
    paint(image, polygon([(58, 120), (454, 120), (256, 296)]), '#FFFBEA', '#EAD09C', width=8)
    paint(image, ellipse([202, 220, 310, 328]), '#C79BFF', '#6A36C0', width=8)
    draw.polygon(star(256, 274, 34, 14), fill=rgba(CREAM))
    return image


def teleport():
    """소용돌이치는 마법문"""
    image, draw = layer()
    paint(image, ellipse([84, 36, 428, 476]), '#FFE28C', '#B9781F')
    paint(image, ellipse([124, 78, 388, 434]), '#C79BFF', '#3A1C78', width=6)
    for arm in range(3):
        points = []
        for i in range(40):
            angle = math.radians(arm * 120 + i * 9)
            points.append((256 + math.cos(angle) * i * 3, 256 + math.sin(angle) * i * 4))
        for i, (x, y) in enumerate(points):
            size = 5 + i * .32
            draw.ellipse([x - size, y - size, x + size, y + size], fill=mix('#FFFFFF', '#B07CFF', i / 40))
    draw.ellipse([228, 228, 284, 284], fill=rgba('#FFFFFF'))
    return image


def scroll(light, dark, glow_color):
    """되감는 화살표가 그려진 두루마리"""
    image, draw = layer()
    paint(image, rounded([126, 92, 386, 420], 8), '#FFF3D0', '#D9B97E')
    for y in range(128, 400, 34):
        draw.line([150, y, 362, y], fill=rgba('#B8945A', 70), width=5)
    for y in (58, 392):  # 위아래로 말린 부분과 금빛 막대
        paint(image, rounded([52, y + 14, 460, y + 48], 16), '#FFE28C', '#B9781F', width=9)
        for x in (44, 428):
            paint(image, ellipse([x, y + 10, x + 40, y + 52]), light, dark, width=7)
        paint(image, rounded([106, y, 406, y + 62], 26), '#FFF8E2', '#C9A263', width=9)
    glow, glow_draw = layer()
    glow_draw.ellipse([168, 168, 344, 344], fill=rgba(glow_color, 150))
    image.alpha_composite(glow.filter(ImageFilter.GaussianBlur(18)))

    def arrow(d, f):
        d.arc([164, 170, 348, 354], -65, 195, fill=f, width=36)
        turn = math.radians(-65)
        x, y = 256 + 74 * math.cos(turn), 262 + 74 * math.sin(turn)
        ahead, side = (math.sin(turn), -math.cos(turn)), (math.cos(turn), math.sin(turn))
        d.polygon([(x + ahead[0] * 74, y + ahead[1] * 74), (x + side[0] * 48, y + side[1] * 48),
                   (x - side[0] * 48, y - side[1] * 48)], fill=f)
    paint(image, arrow, light, dark, width=8)
    paint(image, polygon(star(256, 266, 36, 13, 4)), '#FFFFFF', light, width=5)
    return rotated(image, 14)


def build():
    for name, colors in (('reset_scroll', ('#8FF0E0', '#1F8C86', '#7FF0E0')), ('talent_scroll', ('#D9B8FF', '#6A36C0', '#C79BFF'))):
        save_held_item(name, scroll(*colors).resize((128, 128), Image.LANCZOS))
    save_held_item('book/closed', closed().resize((128, 128), Image.LANCZOS))
    icons = {'contacts': contacts(), 'map': world_map(), 'party': party(), 'quiet_off': bell(False), 'quiet_on': bell(True),
             'stats': stats(), 'skills': skills(), 'enhance': enhance(), 'skins': skins(), 'whisper': whisper(), 'teleport': teleport()}
    for name, image in icons.items():
        save_item(f'book/{name}', image.resize((64, 64), Image.LANCZOS))
