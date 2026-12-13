"""금액별 화폐 그림 (32x32)"""
from PIL import Image, ImageDraw

from common import KKORI, rgba, save_image

SMALL_WON = ('1.1.1', '11111', '1.1.1', '.1.1.')
LARGE_WON = ('1..1..1', '1..1..1', '1111111', '.1.1.1.', '1111111', '.1.1.1.', '..1.1..')


def stamp(image, x, y, rows, color):
    for dy, row in enumerate(rows):
        for dx, cell in enumerate(row):
            if cell == '1':
                image.putpixel((x + dx, y + dy), rgba(color))


def note(dark, frame, light, paper, shade):
    image = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle([1, 7, 30, 24], fill=rgba(dark))
    draw.rectangle([2, 8, 29, 23], fill=rgba(frame))
    draw.line([2, 8, 29, 8], fill=rgba(light))
    draw.line([2, 8, 2, 23], fill=rgba(light))
    draw.rectangle([4, 10, 27, 21], fill=rgba(paper))
    draw.line([4, 21, 27, 21], fill=rgba(shade))
    draw.line([27, 10, 27, 21], fill=rgba(shade))
    for corner in ((1, 7), (30, 7), (1, 24), (30, 24)):
        image.putpixel(corner, (0, 0, 0, 0))
    for corner in ((4, 10), (27, 10), (4, 21), (27, 21)):
        image.putpixel(corner, rgba(frame))
    return image, draw


def emblem(image, draw, x, y, edge, fill, light, mark):
    draw.ellipse([x - 4, y - 4, x + 4, y + 4], fill=rgba(edge))
    draw.ellipse([x - 3, y - 3, x + 3, y + 3], fill=rgba(fill))
    for dx, dy in ((-2, -2), (-1, -3), (-3, -1), (0, -3)):
        image.putpixel((x + dx, y + dy), rgba(light))
    stamp(image, x - 2, y - 1, SMALL_WON, mark)


def coin(edge, rim, fill, light, dark, mark, stacked):
    image = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    if stacked:  # 아래에 깔린 동전 두 개
        for y in (27, 23):
            draw.rounded_rectangle([5, y - 2, 27, y + 2], 2, fill=rgba(edge))
            draw.line([7, y - 1, 25, y - 1], fill=rgba(light))
            draw.line([6, y, 26, y], fill=rgba(rim))
            draw.line([7, y + 1, 25, y + 1], fill=rgba(dark))
    y, r = (11, 10) if stacked else (16, 12)
    draw.ellipse([16 - r, y - r, 15 + r, y + r - 1], fill=rgba(edge))
    draw.ellipse([17 - r, y - r + 1, 14 + r, y + r - 2], fill=rgba(rim))
    draw.ellipse([19 - r, y - r + 3, 12 + r, y + r - 4], fill=rgba(dark))
    draw.ellipse([19 - r, y - r + 3, 11 + r, y + r - 5], fill=rgba(fill))
    draw.arc([17 - r, y - r + 1, 14 + r, y + r - 2], 190, 290, fill=rgba(light))
    stamp(image, 12, y - 4, LARGE_WON, mark)
    return image


def bill(dark, frame, light, paper, shade, emblem_edge, emblem_fill, emblem_light):
    front, draw = note(dark, frame, light, paper, shade)
    emblem(front, draw, 15, 15, emblem_edge, emblem_fill, emblem_light, dark)
    for y in (12, 18):
        draw.line([6, y, 9, y], fill=rgba(frame))
        draw.line([22, y, 25, y], fill=rgba(frame))
    front = front.crop((0, 7, 31, 25))
    image = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)  # 뒤에 겹친 지폐
    draw.rectangle([3, 4, 31, 20], fill=rgba(dark))
    draw.rectangle([4, 5, 30, 20], fill=rgba(frame))
    draw.line([4, 5, 30, 5], fill=rgba(light))
    image.paste(front, (0, 9), front)
    return image


def check():
    image, draw = note('#5A3A12', '#D79A2B', '#FFE08A', '#FFF4D2', '#E8CF97')
    emblem(image, draw, 10, 15, '#9A6415', '#F4B93A', '#FFF0B8', '#7A4A0C')
    for y, right in ((12, 25), (14, 23), (16, 25)):
        draw.line([17, y, right, y], fill=rgba('#C2A56A'))
    draw.line([18, 19, 24, 19], fill=rgba('#8A6A35'))  # 서명
    image.putpixel((20, 18), rgba('#8A6A35'))
    image.putpixel((22, 18), rgba('#8A6A35'))
    return image


def bond():
    image, draw = note('#0B1020', '#C9973A', '#FFE08A', '#22305C', '#172246')
    emblem(image, draw, 15, 15, '#8A5A14', '#F4B93A', '#FFF0B8', '#6E430A')
    for y in (12, 15, 18):
        draw.line([6, y, 9, y], fill=rgba('#5B74C4'))
        draw.line([22, y, 25, y], fill=rgba('#5B74C4'))
    for corner in ((6, 11), (25, 11), (6, 20), (25, 20)):
        image.putpixel(corner, rgba('#FFE08A'))
    return image


def build():
    images = {
        'coin_copper': coin('#5C2A12', '#C8713A', '#B35F2C', '#FFC08A', '#8E4720', '#5C2A12', False),
        'coin_silver': coin('#3C4350', '#C3CCD8', '#A9B3C1', '#FFFFFF', '#7F8A9A', '#454D5B', True),
        'bill_blue': bill('#173252', '#4C8CC8', '#A6D3F6', '#E4F1FB', '#B2CFE6', '#2A5F93', '#8FC3EC', '#E4F4FF'),
        'bill_green': bill('#173D24', '#4BA564', '#A8E6B4', '#E7F6E6', '#B5D9B7', '#2B7340', '#8FD79E', '#E4FFE8'),
        'check': check(),
        'bond': bond(),
    }
    for name, image in images.items():
        save_image(image, KKORI / f'textures/item/{name}.png')
