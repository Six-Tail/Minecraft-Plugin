"""그림 제작 스크립트의 공통 도구. 좌표는 모두 게임 화면(GUI) 픽셀 기준이다."""
import json
from pathlib import Path

from PIL import ImageFont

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


def save_item(name, image):
    """kkori:<name> 아이템 모델과 그림을 함께 저장한다."""
    save_image(image, KKORI / f'textures/item/{name}.png')
    save_json({'model': {'type': 'minecraft:model', 'model': f'kkori:item/{name}'}}, KKORI / f'items/{name}.json', True)
    save_json({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'kkori:item/{name}'}},
              KKORI / f'models/item/{name}.json', True)
