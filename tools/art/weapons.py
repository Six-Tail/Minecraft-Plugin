"""무기 그림: source의 철 무기 원화를 재료별 색으로 바꾸고 보관함용, 손에 든 모습용, 강화 빛으로 나눈다.

원화(source/*.webp)는 OpenAI 이미지 모델로 만들었다. 왼쪽 아래가 손잡이, 오른쪽 위가 끝이다.
재료_종류 이름은 WeaponKind가 만드는 모델 이름(kkori:weapon/재료_종류)과 같아야 한다.
"""
import math
from pathlib import Path
from typing import NamedTuple

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from common import KKORI, VANILLA, rgba, save_image, save_json, solid

SOURCE = Path(__file__).parent / 'source'
ICON, SMALL, HAND = 64, 128, 512  # 보관함 칸(GUI 배율 4에서 정확히 64픽셀), 떨어지거나 걸린 모습, 손에 든 모습
AURA, AURA_FRAMES = 128, 12


class Style(NamedTuple):
    """금속(어두운 색에서 밝은 색으로), 테두리 장식, 보석과 룬, 손잡이. 원화 그대로 두려면 None"""
    metal: tuple
    trim: str
    glow: str
    grip: str


MATERIALS = {
    'wooden': Style(('#1E1108', '#6B4522', '#B98A50', '#F3D9A6'), '#8C9A4A', '#8FE04A', '#4A5A2C'),
    'stone': Style(('#141313', '#57524C', '#9C958B', '#DAD3C6'), '#8A7256', '#FF9A2E', '#6A4A2C'),
    'copper': Style(('#1E0A06', '#8E3F24', '#E08A5E', '#FFDCC0'), '#F0CE9A', '#35E6B8', '#1F5A4E'),
    'iron': None,
    'golden': Style(('#2A1404', '#A8680F', '#F5BE3C', '#FFF6C0'), '#FFF0D8', '#FF3F5E', '#7E1C2E'),
    'diamond': Style(('#04202C', '#157C92', '#4FDCE0', '#E2FFFB'), '#EDE6FF', '#D05CFF', '#4A2E8E'),
    'netherite': Style(('#060408', '#2E2633', '#645667', '#BBA9BC'), '#C4552E', '#FF5F1E', '#4E1A16'),
}
IRON_GLOW = '#3FA4FF'
# 사방신 무기: 자세를 빌리는 무기와 빛의 색. 재료가 하나뿐이라 원화의 색을 그대로 쓴다.
MYTHIC = {'white_tiger': ('axe', '#E6F4FF'), 'vermilion_bird': ('dagger', '#FF5A1E'),
          'azure_dragon': ('sword', '#2FE0C0'), 'black_tortoise': ('spear', '#3F86FF')}


def load(name):
    image = Image.open(SOURCE / f'{name}.webp').convert('RGBA')
    box = image.getchannel('A').point(lambda v: 255 if v > 40 else 0).getbbox()
    image = image.crop(box)
    side = round(max(image.size) * 1.02)
    square = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    square.paste(image, ((side - image.width) // 2, (side - image.height) // 2))
    return square


def resize(image, size):
    """투명한 곳의 색이 가장자리에 섞이지 않도록 투명도를 곱해서 줄인다."""
    pixels = np.asarray(image, dtype='float32') / 255
    alpha = pixels[..., 3:]
    stacked = np.concatenate([pixels[..., :3] * alpha, alpha], axis=2)
    out = np.stack([np.asarray(Image.fromarray(channel).resize((size, size), Image.LANCZOS))
                    for channel in np.moveaxis(stacked, 2, 0)], axis=2)
    out[..., :3] /= np.maximum(out[..., 3:], 1e-3)
    out[out[..., 3] < .06] = 0
    return Image.fromarray((np.clip(out, 0, 1) * 255).round().astype('uint8'), 'RGBA')


def smooth(value, low, high):
    t = np.clip((value - low) / (high - low), 0, 1)
    return t * t * (3 - 2 * t)


def recolor(image, style):
    """철 무기의 금속, 금장식, 푸른 빛, 남색 손잡이를 색으로 구분해 각각 바꾼다."""
    if style is None:
        return image
    pixels = np.asarray(image, dtype='float32') / 255
    color = pixels[..., :3]
    high, low = color.max(axis=2), color.min(axis=2)
    spread = np.maximum(high - low, 1e-5)
    saturation = spread / np.maximum(high, 1e-5)
    r, g, b = np.moveaxis(color, 2, 0)
    hue = np.select([high == r, high == g], [(g - b) / spread % 6, (b - r) / spread + 2], (r - g) / spread + 4) * 60
    blue = smooth(saturation, .3, .5) * ((hue > 170) & (hue < 262))
    glow = blue * smooth(high, .5, .72)
    grip = blue - glow
    trim = smooth(saturation, .28, .45) * ((hue < 70) | (hue > 340)) * smooth(high, .12, .25)

    light = color @ np.array([.3, .59, .11], dtype='float32')
    ramp = np.array([rgba(c)[:3] for c in style.metal], dtype='float32') / 255
    at = np.clip(light, 0, 1) ** .95 * (len(ramp) - 1)
    index = np.minimum(at.astype(int), len(ramp) - 2)
    part = (at - index)[..., None]
    result = ramp[index] * (1 - part) + ramp[index + 1] * part
    for weight, target, strength in ((trim, style.trim, 1.05), (glow, style.glow, 1.1), (grip, style.grip, 1.9)):
        tone = np.array(rgba(target)[:3], dtype='float32') / 255
        shaded = np.clip(tone * high[..., None] * strength, 0, 1)
        shine = (smooth(high, .8, 1) * (1 - saturation))[..., None]  # 흰 반사광은 남긴다
        result = result * (1 - weight[..., None]) + (shaded * (1 - shine) + shine) * weight[..., None]
    out = np.concatenate([np.clip(result, 0, 1), pixels[..., 3:]], axis=2)
    return Image.fromarray((out * 255).round().astype('uint8'), 'RGBA')


def long_spear(image):
    """손에 든 창. 자루를 늘이고 날을 작게 해서 왼쪽 위를 향하게 놓는다."""
    size = image.width
    flat = image.rotate(-45, Image.BICUBIC, expand=True)
    flat = flat.crop(flat.getchannel('A').point(lambda v: 255 if v > 40 else 0).getbbox())
    cut_from, cut_to = round(flat.width * .12), round(flat.width * .42)  # 무늬가 없는 자루
    left, plain, right = (flat.crop((a, 0, b, flat.height)) for a, b in ((0, cut_from), (cut_from, cut_to), (cut_to, flat.width)))
    plain = plain.resize((round(flat.width * 1.05), flat.height), Image.BICUBIC)
    line = Image.new('RGBA', (left.width + plain.width + right.width, flat.height), (0, 0, 0, 0))
    x = 0
    for piece in (left, plain, right):
        line.paste(piece, (x, 0))
        x += piece.width
    length = round(size * math.sqrt(2) * .99)
    line = line.resize((length, round(line.height * length / line.width)), Image.LANCZOS)
    canvas = Image.new('RGBA', (length, length), (0, 0, 0, 0))
    canvas.paste(line, (0, (length - line.height) // 2))
    canvas = canvas.rotate(135, Image.BICUBIC)
    edge = (length - size) // 2
    return canvas.crop((edge, edge, edge + size, edge + size))


def draw_bow(limbs, pull):
    """시위와 화살을 그려 넣는다. pull은 시위를 당긴 정도(0~1), 화살을 걸지 않았으면 None"""
    size = limbs.width
    scale = 2
    layer = Image.new('RGBA', (size * scale, size * scale), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)

    def at(x, y):
        return x * size * scale, y * size * scale

    nocks = at(.135, .868), at(.872, .14)
    rest = .504
    hand = rest if pull is None else rest + .05 + .2 * pull
    width = size * scale / 260
    for nock in nocks:
        draw.line([nock, at(hand, hand)], fill=rgba('#123A5C'), width=round(width * 4))
        draw.line([nock, at(hand, hand)], fill=rgba('#BFE9FF'), width=round(width * 2))
    if pull is not None:
        head = hand - .6
        draw.line([at(hand, hand), at(head + .05, head + .05)], fill=rgba('#101A3A'), width=round(width * 7))
        draw.line([at(hand, hand), at(head + .05, head + .05)], fill=rgba('#5A6FB8'), width=round(width * 4))
        for side in (-1, 1):  # 깃과 촉
            x, y = hand - .012, hand - .012
            draw.polygon([at(x, y), at(x + .035 * side, y - .035 * side), at(x + .035 * side - .06, y - .035 * side - .06),
                          at(x - .08, y - .08)], fill=rgba('#59C8FF' if side < 0 else '#2A86D8'), outline=rgba('#0C2A4A'))
            draw.polygon([at(head, head), at(head + .06 + .028 * side, head + .06 - .028 * side), at(head + .062, head + .062)],
                         fill=rgba('#FFFFFF' if side < 0 else '#A9B4C8'), outline=rgba('#1A2236'))
    result = Image.new('RGBA', limbs.size, (0, 0, 0, 0))
    result.alpha_composite(layer.resize(limbs.size, Image.LANCZOS))
    result.alpha_composite(limbs)
    return result


def aura(image, strong):
    """무기 둘레의 빛. 색은 아이템 모델이 재료에 맞춰 입히므로 흰색으로 그린다. 무기보다 1/8씩 넓게 퍼진다."""
    inner = AURA * 4 // 5
    shape = Image.new('L', (AURA, AURA), 0)
    shape.paste(resize(image, inner).getchannel('A').point(lambda v: 255 if v > 90 else 0), ((AURA - inner) // 2,) * 2)
    frames = AURA_FRAMES if strong else 1
    sheet = Image.new('RGBA', (AURA, AURA * frames), (255, 255, 255, 0))
    noise = np.random.default_rng(7)
    waves = [(noise.uniform(.05, .16), noise.uniform(.05, .16), noise.uniform(0, math.tau), noise.choice([-1, 1]) * noise.integers(1, 3))
             for _ in range(7)]
    ys, xs = np.mgrid[0:AURA, 0:AURA]
    near = np.asarray(shape.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(2.2)), dtype=float) / 255
    far = np.asarray(shape.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(6)), dtype=float) / 255
    for frame in range(frames):
        light = near * .75 + far * .35
        if strong:
            time = math.tau * frame / frames  # 마지막 장면이 처음으로 자연스럽게 이어진다
            flicker = sum(np.sin(xs * a + ys * b + start + time * turns) for a, b, start, turns in waves) / 7
            light = near * (.85 + .3 * flicker) + far * (.75 + 1.1 * flicker)
        # 사각형 가장자리에서 빛이 잘려 보이지 않게 한다
        edge = np.minimum.reduce([xs, ys, AURA - 1 - xs, AURA - 1 - ys]) / 5
        light = np.clip(light, 0, .92) * np.clip(edge, 0, 1)
        part = np.full((AURA, AURA, 4), 255, dtype='uint8')
        part[..., 3] = (light * 255).astype('uint8')
        sheet.paste(Image.fromarray(part, 'RGBA'), (0, AURA * frame))
    return sheet


def pose(rotation, translation, scale):
    return {'rotation': rotation, 'translation': translation, 'scale': scale if isinstance(scale, list) else [scale] * 3}


def sword_display(third=.85, first=.68, grip=7.0):
    """바닐라 검의 자세. 크기가 달라도 손이 손잡이를 잡도록 무기가 뻗는 방향으로 옮긴다.

    grip은 쥐는 곳에서 그림 가운데까지의 길이(모델 단위, 바닐라 검은 7)
    """
    up, ahead = third * grip - .85 * 7, first * grip - .68 * 7
    result = {}
    for hand, sign in (('righthand', 1), ('lefthand', -1)):
        result[f'thirdperson_{hand}'] = pose([0, -90 * sign, 55 * sign], [0, round(4 + up * .985, 2), round(.5 - up * .174, 2)], third)
        result[f'firstperson_{hand}'] = pose([0, -90 * sign, 25 * sign],
                                             [1.13, round(3.2 + ahead * .94, 2), round(1.13 + ahead * .342, 2)], first)
    return result


def raised_display(display, turn=74):
    """팔을 하늘로 뻗었을 때 날이 팔과 이어져 하늘을 향하는 자세. 쥔 손을 축으로 날을 turn도 돌린다."""
    cos, sin = math.cos(math.radians(turn)), math.sin(math.radians(turn))
    result = {}
    for hand, sign in (('thirdperson_righthand', 1), ('thirdperson_lefthand', -1)):
        (tilt, side, roll), (x, y, z), scale = display[hand]['rotation'], display[hand]['translation'], display[hand]['scale']
        result[hand] = pose([tilt, side, roll + turn * sign], [x, round(y * cos + z * sin, 2), round(z * cos - y * sin, 2)], scale)
    return result


# 바닐라 창과 활의 자세
SPEAR_DISPLAY = {'firstperson_righthand': pose([-20, 90, -35], [3.13, 2, .13], [1.36, 1.36, .68]),
                 'firstperson_lefthand': pose([-20, -90, 35], [3.13, 2, .13], [1.36, 1.36, .68]),
                 'thirdperson_righthand': pose([5, 270, -40], [0, 2, 2], [1.7, 1.7, .85]),
                 'thirdperson_lefthand': pose([5, -270, 40], [0, 2, 2], [1.7, 1.7, .85])}
BOW_DISPLAY = {'thirdperson_righthand': pose([-80, 260, -40], [-1, -2, 2.5], .9),
               'thirdperson_lefthand': pose([-80, -280, 40], [-1, -2, 2.5], .9),
               'firstperson_righthand': pose([0, -90, 25], [1.13, 3.2, 1.13], .68),
               'firstperson_lefthand': pose([0, 90, -25], [1.13, 3.2, 1.13], .68)}
DISPLAYS = {'sword': sword_display(), 'greatsword': sword_display(1.45, 1.1, 7), 'dagger': sword_display(.8, .64, 5.4),
            'staff': sword_display(1.35, 1.0, 3), 'axe': sword_display(1.3, 1.0, 4.5), 'spear': SPEAR_DISPLAY, 'bow': BOW_DISPLAY}
# 강화 빛이 바뀌는 단계. 사방신 무기는 처음부터 빛난다.
AURA_LEVELS = ((7, 'aura'), (10, 'flame'))
MYTHIC_AURA_LEVELS = ((0, 'aura'), (7, 'flame'))


def model(name):
    return {'type': 'minecraft:model', 'model': f'kkori:item/weapon/{name}'}


def with_aura(hand, kind, glow, levels=AURA_LEVELS, suffix=''):
    """강화 단계(custom_model_data의 첫 숫자)에 따라 손에 든 무기 둘레에 빛을 더한다."""
    tint = [{'type': 'minecraft:constant', 'value': int.from_bytes(bytes(rgba(glow)[:3]), 'big') - (1 << 24)}]
    return {'type': 'minecraft:range_dispatch', 'property': 'minecraft:custom_model_data', 'index': 0, 'fallback': hand,
            'entries': [{'threshold': level, 'model': {'type': 'minecraft:composite',
                                                       'models': [hand, {**model(f'{kind}_{aura_name}{suffix}'), 'tints': tint}]}}
                        for level, aura_name in levels]}


def save_item_model(path, name, hand, extra=None):
    save_json({'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                         'cases': [{'when': 'gui', 'model': model(f'{name}_icon')},
                                   {'when': ['ground', 'fixed', 'on_shelf'], 'model': model(f'{name}_small')}], 'fallback': hand},
               **(extra or {})}, path, True)


def save_textured(name, image, size, parent):
    image = resize(image, size)
    save_image(image if size == ICON else solid(image), KKORI / f'textures/item/weapon/{name}.png')
    save_json({'parent': parent, 'textures': {'layer0': f'kkori:item/weapon/{name}'}}, KKORI / f'models/item/weapon/{name}.json', True)


def save_icons(name, image):
    save_textured(f'{name}_icon', image, ICON, 'minecraft:item/generated')
    save_textured(f'{name}_small', image, SMALL, 'minecraft:item/generated')


def save_aura(kind, image, display=None):
    for _, name in AURA_LEVELS:
        strong = name == 'flame'
        path = KKORI / f'textures/item/weapon/{kind}_{name}.png'
        save_image(aura(image, strong), path)
        if strong:
            save_json({'animation': {'frametime': 2, 'interpolate': True}}, path.with_name(path.name + '.mcmeta'), True)
        faces = {side: {'uv': uv, 'texture': '#aura', 'tintindex': 0}
                 for side, uv in (('south', [0, 0, 16, 16]), ('north', [16, 0, 0, 16]))}
        save_json({'gui_light': 'front', 'display': display or DISPLAYS[kind], 'textures': {'aura': f'kkori:item/weapon/{kind}_{name}'},
                   'elements': [{'from': [-2, -2, 8], 'to': [18, 18, 8], 'shade': False, 'light_emission': 15, 'faces': faces}]},
                  KKORI / f'models/item/weapon/{kind}_{name}.json')


def build():
    for kind in ('greatsword', 'dagger', 'staff', 'sword', 'spear'):
        source = load(kind)
        in_hand = long_spear(source) if kind == 'spear' else source
        save_json({'parent': 'minecraft:item/generated', 'display': DISPLAYS[kind]}, KKORI / f'models/item/weapon/{kind}.json')
        save_aura(kind, in_hand)
        vanilla = kind in ('sword', 'spear')
        for material, style in MATERIALS.items():
            if material == 'wooden' and not vanilla:
                continue
            name = f'{material}_{kind}'
            save_icons(name, recolor(source, style))
            save_textured(name, recolor(in_hand, style), HAND, f'kkori:item/weapon/{kind}')
            path = VANILLA / f'items/{name}.json' if vanilla else KKORI / f'items/weapon/{name}.json'
            save_item_model(path, name, with_aura(model(name), kind, style.glow if style else IRON_GLOW),
                            {'swap_animation_scale': 1.95} if kind == 'spear' else None)

    for kind, (pose_of, glow) in MYTHIC.items():
        source = load(kind)
        in_hand = long_spear(source) if pose_of == 'spear' else source
        save_json({'parent': 'minecraft:item/generated', 'display': DISPLAYS[pose_of]}, KKORI / f'models/item/weapon/{kind}_pose.json')
        save_aura(kind, in_hand, DISPLAYS[pose_of])
        save_icons(kind, source)
        save_textured(kind, in_hand, HAND, f'kkori:item/weapon/{kind}_pose')
        hand = with_aura(model(kind), kind, glow, MYTHIC_AURA_LEVELS)
        # 시네마틱에서 하늘로 치켜드는 자세. 아이템을 쓰는 동안 보인다
        for name in (kind, *(f'{kind}_{aura_name}' for _, aura_name in MYTHIC_AURA_LEVELS)):
            save_json({'parent': f'kkori:item/weapon/{name}', 'display': raised_display(DISPLAYS[pose_of], 180 if pose_of == 'spear' else 74)},
                      KKORI / f'models/item/weapon/{name}_raised.json')
        hand = {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_false': hand,
                'on_true': with_aura(model(f'{kind}_raised'), kind, glow, MYTHIC_AURA_LEVELS, '_raised')}
        save_item_model(KKORI / f'items/weapon/{kind}.json', kind, hand)

    limbs = load('bow')
    save_json({'parent': 'minecraft:item/generated', 'display': BOW_DISPLAY}, KKORI / 'models/item/weapon/bow_pose.json')
    save_aura('bow', draw_bow(limbs, None))
    save_icons('bow', draw_bow(limbs, None))
    for name, pull in (('bow', None), ('bow_pulling_0', .1), ('bow_pulling_1', .55), ('bow_pulling_2', 1)):
        save_textured(name, draw_bow(limbs, pull), HAND, 'kkori:item/weapon/bow_pose')
    pulling = {'type': 'minecraft:range_dispatch', 'property': 'minecraft:use_duration', 'scale': .05,
               'fallback': model('bow_pulling_0'), 'entries': [{'threshold': .65, 'model': model('bow_pulling_1')},
                                                               {'threshold': .9, 'model': model('bow_pulling_2')}]}
    hand = {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_false': model('bow'), 'on_true': pulling}
    save_item_model(VANILLA / 'items/bow.json', 'bow', with_aura(hand, 'bow', IRON_GLOW))
