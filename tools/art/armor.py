"""갑옷 그림: source의 철 갑옷 원화를 재료별 색으로 바꾸고 보관함용과 입은 모습용으로 나눈다.

원화(source/armor_*.webp)는 OpenAI 이미지 모델로 만들었다. 앞모습과 뒷모습이 각각 투구, 흉갑, 각반, 장화의 2x2 배열이다.
바닐라 텍스처와 이름이 같아 아이템과 엔티티의 설정 파일은 바닐라 것을 그대로 쓴다.
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from common import VANILLA, save_image
from weapons import MATERIALS, Style, recolor, resize, smooth

SOURCE = Path(__file__).parent / 'source'
WORN = VANILLA / 'textures/entity/equipment'
ICON = 64
UNIT = 8  # 모델의 1픽셀을 텍스처 몇 픽셀로 그리는지
# 앞모습 원화에서 그림 하나가 차지하는 곳
PIECES = {'helmet': (0, 0, 512, 473), 'chestplate': (512, 0, 1024, 473),
          'leggings': (0, 473, 512, 1024), 'boots': (512, 473, 1024, 1024)}

# 아이템 이름: (입은 모습의 텍스처 이름, 색)
ARMORS = {**{name: (name, MATERIALS[name]) for name in ('copper', 'iron', 'diamond', 'netherite')},
          'golden': ('gold', MATERIALS['golden']),
          'chainmail': ('chainmail', Style(('#0C0D10', '#3E444C', '#848D97', '#D4DAE0'), '#9C7A4E', '#7FC4D8', '#3A2E26')),
          'turtle': ('turtle_scute', Style(('#06170B', '#2C6B36', '#6DBB5E', '#DDF7B4'), '#E6D9A0', '#FFC94A', '#5A4326'))}


def load(name):
    """그림 둘레의 옅은 빛을 지운다."""
    pixels = np.asarray(Image.open(SOURCE / f'armor_{name}.webp').convert('RGBA'), dtype='float32').copy()
    pixels[..., 3] = smooth(pixels[..., 3] / 255, .55, .9) * 255
    return Image.fromarray(pixels.round().astype('uint8'), 'RGBA')


def linked(image):
    """사슬 갑옷: 금속 면에 고리 무늬를 입힌다."""
    pixels = np.asarray(image, dtype='float32').copy()
    color = pixels[..., :3] / 255
    plain = 1 - smooth(color.max(axis=2) - color.min(axis=2), .08, .2)
    y, x = np.mgrid[0:image.height, 0:image.width]
    row = y // 11
    ring = np.hypot((x + row % 2 * 8) % 16 - 8, (y % 11 - 5.5) * 1.25)
    pixels[..., :3] *= (1 - plain * smooth(np.abs(ring - 5.6), .6, 2.4) * .5)[..., None]
    return Image.fromarray(np.clip(pixels, 0, 255).round().astype('uint8'), 'RGBA')


def leather(image):
    """가죽: 염색되는 바탕(회색)과 그 위에 얹는 장식으로 나눈다."""
    pixels = np.asarray(image, dtype='float32') / 255
    color = pixels[..., :3]
    high, low = color.max(axis=2), color.min(axis=2)
    fixed = smooth((high - low) / np.maximum(high, 1e-5), .25, .42)
    light = np.clip(color @ np.array([.3, .59, .11], dtype='float32') * .9 + .12, 0, 1) ** .8
    base = np.dstack([light, light, light, pixels[..., 3]])
    toned = np.asarray(recolor(image, Style(('#1E1108', '#6B4522', '#B98A50', '#F3D9A6'), '#B98A50', '#E8C98A', '#3A2414')),
                       dtype='float32') / 255
    overlay = np.dstack([toned[..., :3], pixels[..., 3] * fixed])
    return tuple(Image.fromarray((np.clip(part, 0, 1) * 255).round().astype('uint8'), 'RGBA') for part in (base, overlay))


def icon(front, piece):
    image = front.crop(PIECES[piece])
    image = image.crop(image.getchannel('A').point(lambda v: 255 if v > 40 else 0).getbbox())
    side = round(max(image.size) * 1.04)
    square = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    square.paste(image, ((side - image.width) // 2, (side - image.height) // 2))
    return resize(square, ICON)


def scaled(values, width, height, method):
    return np.asarray(Image.fromarray(values).resize((width, height), method))


def spread(color, weight):
    """빈 곳을 채운다. 반씩 줄여 가며 주변 색을 모은 뒤 다시 키우면서 빈 곳에만 넣는다."""
    height, width = weight.shape
    if min(width, height) <= 2:
        return np.broadcast_to(color.sum(axis=(0, 1)) / max(weight.sum(), 1e-6), color.shape)
    half = (width + 1) // 2, (height + 1) // 2
    small = spread(np.stack([scaled(channel, *half, Image.BOX) for channel in np.moveaxis(color, 2, 0)], axis=2),
                   scaled(weight, *half, Image.BOX))
    around = np.stack([scaled(channel.copy(), width, height, Image.BILINEAR) for channel in np.moveaxis(small, 2, 0)], axis=2)
    return color + around * (1 - np.clip(weight, 0, 1))[..., None]


def widened(part):
    """둥근 갑옷이 네모난 면을 꽉 채우도록 줄마다 양 끝까지 늘인다. 빈 모서리가 남으면 상자에 그린 그림처럼 보인다."""
    pixels = np.asarray(part, dtype='float32')
    height, width = pixels.shape[:2]
    inside = np.asarray(part.getchannel('A').point(lambda v: 255 if v > 200 else 0).filter(ImageFilter.MinFilter(9))) > 0
    rows = np.nonzero(inside.sum(axis=1) > width * .3)[0]
    left, right = inside[rows].argmax(axis=1), width - 1 - inside[rows][:, ::-1].argmax(axis=1)
    kernel = np.hanning(33)[1:-1]
    kernel /= kernel.sum()
    ends = [np.convolve(np.pad(np.interp(np.arange(height), rows, end), 15, mode='edge'), kernel, 'valid') for end in (left, right)]
    result = np.empty_like(pixels)
    for y in range(height):
        at = np.linspace(ends[0][y], ends[1][y], width)
        for channel in range(4):
            result[y, :, channel] = np.interp(at, np.arange(width), pixels[y, :, channel])
    return Image.fromarray(result.round().astype('uint8'), 'RGBA')


def solid(sheet, box, width, height):
    """원화의 한 부분을 면 하나로 만든다. 윤곽선과 바깥의 빈 곳은 가까운 안쪽 색으로 채운다."""
    part = widened(sheet.crop(box))
    inside = part.getchannel('A').point(lambda v: 255 if v > 200 else 0).filter(ImageFilter.MinFilter(15))
    pixels = np.asarray(part, dtype='float32')[..., :3]
    weight = np.asarray(inside, dtype='float32') / 255
    dim = .86 + .14 * np.asarray(inside.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(3)), dtype='float32') / 255
    filled = spread(pixels * weight[..., None], weight) * dim[..., None]  # 어둡게 하면 상자 모서리가 드러난다
    image = Image.fromarray(np.clip(filled, 0, 255).round().astype('uint8'), 'RGB')
    return image.resize((width * UNIT, height * UNIT), Image.LANCZOS).convert('RGBA')


def join(*parts):
    """왼쪽부터 이어 붙인다."""
    image = Image.new('RGBA', (sum(part.width for part in parts), parts[0].height))
    x = 0
    for part in parts:
        image.paste(part, (x, 0))
        x += part.width
    return image


def flip(image):
    return image.transpose(Image.FLIP_LEFT_RIGHT)


def strip(image, left, right):
    return image.crop((round(left * UNIT), 0, round(right * UNIT), image.height))


def wrap(front, back, depth):
    """앞면과 뒷면의 가장자리를 접어 옆면과 윗면을 만든다. 이음매에서 무늬가 이어진다."""
    width, half = front.width // UNIT, depth / 2
    right = join(flip(strip(back, width - half, width)), flip(strip(front, 0, half)))
    left = join(flip(strip(front, width - half, width)), flip(strip(back, 0, half)))
    top = Image.new('RGBA', (front.width, depth * UNIT))
    rows = round(half * UNIT)
    top.paste(flip(back.crop((0, 0, back.width, rows))), (0, 0))
    top.paste(front.crop((0, 0, front.width, rows)).transpose(Image.FLIP_TOP_BOTTOM), (0, rows))
    return right, left, top


def place(texture, at, size, faces, start=0):
    """상자 하나의 면들을 바닐라 배치대로 놓는다. start는 위에서부터 비워 두는 높이"""
    (u, v), (width, height, depth) = at, size
    front, back, right, left, top = faces
    y = v + depth + start
    for x, face in ((u, right), (u + depth, front), (u + depth + width, left), (u + 2 * depth + width, back)):
        texture.paste(face.crop((0, 0, face.width, min(face.height, (height - start) * UNIT))), (x * UNIT, y * UNIT))
    if top is not None:
        texture.paste(top, ((u + depth) * UNIT, v * UNIT))


def shade(image, amount):
    return Image.merge('RGBA', [band.point(lambda v: round(v * amount)) for band in image.split()[:3]] + [image.getchannel('A')])


def outer(front, back):
    """투구, 흉갑, 장화"""
    texture = Image.new('RGBA', (64 * UNIT, 32 * UNIT), (0, 0, 0, 0))
    face, nape = solid(front, (112, 48, 400, 385), 8, 8), solid(back, (100, 55, 412, 470), 8, 8)
    # 옆면은 눈구멍이 비치지 않도록 뒷모습으로 만들고, 앞쪽 끝에만 볼 가리개를 잇는다
    right = join(flip(strip(nape, 4, 8)), strip(nape, 5, 8), flip(strip(face, 0, 1)))
    left = join(flip(strip(face, 7, 8)), strip(nape, 0, 3), flip(strip(nape, 0, 4)))
    crown = solid(back, (130, 75, 382, 165), 8, 8)
    place(texture, (0, 0), (8, 8, 8), (face, nape, right, left, crown))

    chest, spine = solid(front, (640, 70, 896, 440), 8, 12), solid(back, (640, 70, 896, 480), 8, 12)
    sides = wrap(chest, spine, 4)
    place(texture, (16, 16), (8, 12, 4), (chest, spine, *map(lambda part: shade(part, .88), sides[:2]), sides[2]))
    shoulder, rear = solid(front, (524, 60, 668, 304), 4, 8), solid(back, (860, 60, 1006, 314), 4, 8)
    place(texture, (40, 16), (4, 12, 4), (shoulder, rear, *wrap(shoulder, rear, 4)))

    shin, calf = solid(front, (578, 492, 756, 1004), 4, 7), solid(back, (786, 534, 966, 1006), 4, 7)
    place(texture, (0, 16), (4, 12, 4), (shin, calf, *wrap(shin, calf, 4)[:2], None), 5)
    ImageDraw.Draw(texture).rectangle([8 * UNIT, 16 * UNIT, 12 * UNIT - 1, 20 * UNIT - 1], fill=(26, 22, 30, 255))  # 밑창
    return texture


def inner(front, back):
    """각반"""
    texture = Image.new('RGBA', (64 * UNIT, 32 * UNIT), (0, 0, 0, 0))
    belt, behind = solid(front, (120, 486, 394, 590), 8, 4), solid(back, (140, 522, 376, 630), 8, 4)
    place(texture, (16, 16), (8, 12, 4), (belt, behind, *wrap(belt, behind, 4)[:2], None), 8)
    thigh, ham = solid(front, (128, 560, 246, 1000), 4, 12), solid(back, (268, 580, 372, 1010), 4, 12)
    place(texture, (0, 16), (4, 12, 4), (thigh, ham, *wrap(thigh, ham, 4)))
    return texture


def trim_mark():
    """대장장이 장식을 한 갑옷의 아이콘 오른쪽 아래에 붙는 보석. 게임이 이 회색들을 장식 재료의 색으로 바꾼다."""
    image = Image.new('RGBA', (ICON, ICON), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    x = y = ICON - 11
    for reach, tone in ((10, 0), (8, 64), (6, 128), (4, 192)):
        draw.polygon([(x, y - reach), (x + reach, y), (x, y + reach), (x - reach, y)], fill=(tone, tone, tone, 255))
    draw.polygon([(x, y - 6), (x, y), (x - 6, y)], fill=(224, 224, 224, 255))
    return image


def build():
    front, back = load('front'), load('back')
    for name, (worn, style) in ARMORS.items():
        sheets = [recolor(sheet, style) for sheet in (front, back)]
        if name == 'chainmail':
            sheets = [linked(sheet) for sheet in sheets]
        for piece in ('helmet',) if name == 'turtle' else PIECES:
            save_image(icon(sheets[0], piece), VANILLA / f'textures/item/{name}_{piece}.png')
        save_image(outer(*sheets), WORN / f'humanoid/{worn}.png')
        if name != 'turtle':
            save_image(inner(*sheets), WORN / f'humanoid_leggings/{worn}.png')

    leathers = {**{VANILLA / f'textures/item/leather_{piece}': icon(front, piece) for piece in PIECES},
                WORN / 'humanoid/leather': outer(front, back), WORN / 'humanoid_leggings/leather': inner(front, back)}
    for path, image in leathers.items():
        for suffix, part in zip(('', '_overlay'), leather(image)):
            save_image(part, path.with_name(f'{path.name}{suffix}.png'))
    for piece in PIECES:
        save_image(trim_mark(), VANILLA / f'textures/trims/items/{piece}_trim.png')
