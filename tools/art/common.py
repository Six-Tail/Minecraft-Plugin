"""그림 제작 스크립트의 공통 도구. 좌표는 모두 게임 화면(GUI) 픽셀 기준이다."""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / 'resourcepack'
KKORI = PACK / 'assets/kkori'
VANILLA = PACK / 'assets/minecraft'
RESOURCES = ROOT / 'src/main/resources'
MAIN_FONT = KKORI / 'font/pretendard-medium.ttf'

# 게임은 글자 하나의 그림이 이 크기를 넘으면 네모로 표시한다
MAX_GLYPH = 256

EDGE = '#0A0B10'
DEEP = '#12131B'
BACKGROUND = '#1B1C28'
PANEL = '#262838'
LINE = '#3A3D52'
GOLD = '#D79A2B'


def rgba(color, alpha=255):
    color = color.lstrip('#')
    return tuple(int(color[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def mix(a, b, amount):
    """a에서 b 쪽으로 amount(0~1)만큼 섞은 색"""
    a, b = rgba(a), rgba(b)
    return tuple(int(a[i] + (b[i] - a[i]) * amount) for i in range(3)) + (255,)


def main_font(size):
    return ImageFont.truetype(str(MAIN_FONT), size)


def save_image(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def save_json(data, path, compact=False):
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(data) if compact else json.dumps(data, indent=2)
    path.write_text(text + '\n', encoding='utf-8', newline='\n')


def save_font(name, providers):
    save_json({'providers': providers}, KKORI / f'font/{name}.json')


def bitmap(file, ascent, height, rows):
    return {'type': 'bitmap', 'file': f'kkori:{file}.png', 'ascent': ascent, 'height': height, 'chars': rows}


def solid(image):
    """가장자리의 반투명한 픽셀을 없애고 맨 바깥 한 줄을 안쪽 색으로 칠한다.

    게임은 가장자리 픽셀마다 옆면(두께)을 만들고 그 픽셀의 색과 투명도를 그대로 쓴다.
    반투명하면 옆면이 줄무늬처럼 비치고, 윤곽선 색이면 옆면이 새까맣다.
    """
    image = image.convert('RGBA')
    mask = image.getchannel('A').point(lambda v: 255 if v >= 128 else 0)
    outline = max(1, image.width // 100)  # 윤곽선 두께
    inside = np.asarray(mask.filter(ImageFilter.MinFilter(outline * 2 + 1)), dtype='float32') / 255
    pixels = np.asarray(image, dtype='float32')[..., :3]

    def blurred(values):
        for axis in (0, 1):  # 앞뒤로 한 번씩 평균을 낸다
            reach = outline * 2
            padded = np.pad(values, [(reach + 1, reach) if i == axis else (0, 0) for i in range(2)])
            total = np.cumsum(padded, axis=axis, dtype='float64')
            size = values.shape[axis]
            values = (np.take(total, range(2 * reach + 1, 2 * reach + 1 + size), axis) - np.take(total, range(size), axis)) / (2 * reach + 1)
        return values

    weight = blurred(inside)
    near = np.dstack([blurred(pixels[..., i] * inside) for i in range(3)]) / np.maximum(weight, 1e-6)[..., None]
    solid_part = np.asarray(mask) > 0
    around = np.pad(solid_part, 1)
    rim = solid_part & ~(around[1:-1, 2:] & around[1:-1, :-2] & around[2:, 1:-1] & around[:-2, 1:-1]) & (weight > .01)
    pixels = np.where(rim[..., None], near * .7, pixels)
    result = Image.fromarray(pixels.round().astype('uint8'), 'RGB').convert('RGBA')
    result.putalpha(mask)
    return result


def save_held_item(name, image):
    """손에 들 수 있는 아이템. 보관함에서는 가장자리가 부드러운 그림, 옆면이 보이는 곳에서는 비치지 않는 그림을 쓴다."""
    save_item(name, image)
    save_item(f'{name}_solid', solid(image))
    (KKORI / f'items/{name}_solid.json').unlink()  # 따로 쓰는 아이템이 아니라 모델만 필요하다
    icon, held = ({'type': 'minecraft:model', 'model': f'kkori:item/{name}{suffix}'} for suffix in ('', '_solid'))
    save_json({'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                         'cases': [{'when': 'gui', 'model': icon}], 'fallback': held}}, KKORI / f'items/{name}.json', True)


def save_item(name, image):
    """kkori:<name> 아이템 모델과 그림을 함께 저장한다."""
    save_image(image, KKORI / f'textures/item/{name}.png')
    save_json({'model': {'type': 'minecraft:model', 'model': f'kkori:item/{name}'}}, KKORI / f'items/{name}.json', True)
    save_json({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'kkori:item/{name}'}},
              KKORI / f'models/item/{name}.json', True)
