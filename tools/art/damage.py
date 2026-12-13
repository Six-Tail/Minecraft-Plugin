"""데미지 스킨 숫자와 체력바

스킨을 추가하면 DamageSkin에도 같은 순서로 추가하고, SkinMenu와 menus.py에 칸을 만들어야 한다.
"""
from typing import NamedTuple, Optional

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

from common import EDGE, KKORI, bitmap, rgba, save_font, save_image, save_item

GLYPHS = '0123456789.!'
DETAIL = 6  # 1픽셀을 6칸으로 나눠 그린다
CELL_WIDTH, CELL_HEIGHT = 14 * DETAIL, 16 * DETAIL
FIRST_GLYPH, SKIN_STEP, CRITICAL_OFFSET = 0xE100, 32, 16

BAR_WIDTH, BAR_DETAIL, FIRST_LEVEL = 48, 5, 0xE200
BAR_ROWS = (('#1B1C28', 1), ('#2A2C3B', .92), ('#2A2C3B', .92), ('#2A2C3B', .82), ('#33364A', .66))


class Look(NamedTuple):
    top: str
    middle: str
    bottom: str
    edge: str
    glow: Optional[str] = None


# 스킨: (일반, 치명타)
SKINS = {
    'basic': (Look('#FFFFFF', '#FFFFFF', '#D9E2F2', '#2A3350'),
              Look('#FFF6B0', '#FFC93C', '#FF8A1E', '#6E1E00')),
    'fire': (Look('#FFF3A0', '#FFA62B', '#F0441C', '#5A0E06'),
             Look('#FFFFFF', '#FFE14D', '#FF3B1F', '#7A0A0A', '#FF7A1A')),
    'ice': (Look('#FFFFFF', '#A9ECFF', '#3C9DF0', '#0D2F66'),
            Look('#FFFFFF', '#7FF3FF', '#3A5BFF', '#081A5C', '#8FE9FF')),
    'magic': (Look('#FFE3FF', '#D98BFF', '#7B3DF0', '#2A0B57'),
              Look('#FFFFFF', '#FF8FEA', '#B02BFF', '#3A0552', '#FF9BF2')),
    'gold': (Look('#FFF9D6', '#FFD24A', '#B97512', '#4A2A05'),
             Look('#FFFFFF', '#FFE680', '#E08A00', '#5C2500', '#FFE9A0')),
    'pixel': (Look('#FFFFFF', '#FFFFFF', '#FFFFFF', '#14151E'),
              Look('#FFE14D', '#FFE14D', '#FF9D2E', '#14151E')),
}


def gradient(look):
    column = Image.new('RGBA', (1, CELL_HEIGHT))
    stops = ((0, look.top), (.51, look.middle), (1, look.bottom))
    for y in range(CELL_HEIGHT):
        at = y / (CELL_HEIGHT - 1)
        for (start, a), (end, b) in zip(stops, stops[1:]):
            if start <= at <= end:
                amount = (at - start) / (end - start)
                a, b = rgba(a), rgba(b)
                column.putpixel((0, y), tuple(int(a[i] + (b[i] - a[i]) * amount) for i in range(4)))
                break
    return column.resize((CELL_WIDTH, CELL_HEIGHT))


def smooth_shape(char, font_file):
    font = ImageFont.truetype(font_file, 13 * DETAIL)
    font.set_variation_by_axes([900])
    shape = Image.new('L', (CELL_WIDTH, CELL_HEIGHT), 0)
    position = (2 * DETAIL - font.getbbox(char)[0], 3 * DETAIL - font.getbbox('0')[1])
    ImageDraw.Draw(shape).text(position, char, font=font, fill=255)

    def outline(size):
        grown = shape.filter(ImageFilter.MaxFilter(size)).filter(ImageFilter.GaussianBlur(.8))
        return grown.point(lambda v: 255 if v > 150 else int(v * 1.2))

    return shape, outline(11), outline(17)


def pixel_shape(char, font_file):
    font = ImageFont.truetype(font_file, 12)
    small = Image.new('L', (CELL_WIDTH // DETAIL, CELL_HEIGHT // DETAIL), 0)
    draw = ImageDraw.Draw(small)
    draw.fontmode = '1'
    left = font.getbbox(char)[0]
    for x in (2, 3):  # 두 번 겹쳐 굵게
        draw.text((x - left, 2), char, font=font, fill=255)
    size = (CELL_WIDTH, CELL_HEIGHT)
    return small.resize(size, Image.NEAREST), small.filter(ImageFilter.MaxFilter(3)).resize(size, Image.NEAREST), None


def draw_glyph(shapes, look, shine):
    shape, edge, glow = shapes
    layers = []
    if look.glow:
        layers.append((Image.new('RGBA', shape.size, rgba(look.glow)), glow))
    layers.append((Image.new('RGBA', shape.size, rgba(look.edge)), edge))
    layers.append((gradient(look), shape))
    if shine:
        band = Image.new('L', shape.size, 0)
        ImageDraw.Draw(band).rectangle([0, int(CELL_HEIGHT * .38), CELL_WIDTH, int(CELL_HEIGHT * .5)], fill=120)
        layers.append((Image.new('RGBA', shape.size, (255, 255, 255, 255)), ImageChops.multiply(shape, band)))
    image = Image.new('RGBA', shape.size, (0, 0, 0, 0))
    for fill, mask in layers:
        fill.putalpha(mask)
        image = Image.alpha_composite(image, fill)

    # 흐릿한 끝부분을 버리고 왼쪽에 붙인다. 남기면 게임이 너비를 넓게 재서 숫자 사이가 벌어진다.
    alpha = image.getchannel('A').point(lambda v: 0 if v < 30 else v)
    image.putalpha(alpha)
    left, _, right, _ = alpha.getbbox()
    flush = Image.new('RGBA', image.size, (0, 0, 0, 0))
    flush.paste(image.crop((left, 0, right, image.height)), (0, 0))
    return flush


def draw_icon(normal, critical, resample):
    """메뉴에 보이는 64x64 그림: 위는 일반, 아래는 치명타"""
    icon = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    for sheet, text, y, scale in ((normal, '12', 0, .55), (critical, '98', 28, .62)):
        cells = []
        for char in text:
            x = GLYPHS.index(char) * CELL_WIDTH
            cell = sheet.crop((x, 0, x + CELL_WIDTH, CELL_HEIGHT))
            cells.append(cell.crop((cell.getbbox()[0], 0, cell.getbbox()[2], CELL_HEIGHT)))
        line, x = Image.new('RGBA', (sum(cell.width for cell in cells), CELL_HEIGHT)), 0
        for cell in cells:
            line.paste(cell, (x, 0))
            x += cell.width
        scale = scale * 4 / DETAIL
        line = line.resize((int(line.width * scale), int(line.height * scale)), resample)
        icon.alpha_composite(line, ((64 - line.width) // 2, y))
    return icon


def build_skins(digit_font, pixel_font):
    providers = [{'type': 'reference', 'id': 'kkori:hud_space'}]
    for index, (name, looks) in enumerate(SKINS.items()):
        pixel = name == 'pixel'
        shapes = [pixel_shape(c, pixel_font) if pixel else smooth_shape(c, digit_font) for c in GLYPHS]
        sheets = []
        for critical, look in enumerate(looks):
            sheet = Image.new('RGBA', (CELL_WIDTH * len(GLYPHS), CELL_HEIGHT), (0, 0, 0, 0))
            for i, shape in enumerate(shapes):
                sheet.paste(draw_glyph(shape, look, name == 'gold'), (i * CELL_WIDTH, 0))
            sheets.append(sheet)
            file = f'damage/{name}_critical' if critical else f'damage/{name}'
            save_image(sheet, KKORI / f'textures/{file}.png')
            first = FIRST_GLYPH + index * SKIN_STEP + critical * CRITICAL_OFFSET
            providers.append(bitmap(file, 12, 16, [''.join(chr(first + i) for i in range(len(GLYPHS)))]))
        save_item(f'skin/{name}', draw_icon(*sheets, Image.NEAREST if pixel else Image.LANCZOS))
    save_font('damage', providers)


def build_health_bar():
    """조각을 이어 붙이면 월드에서 이음새가 보이므로 채워진 정도마다 완성된 막대를 그린다."""
    width, height = BAR_WIDTH + 2, len(BAR_ROWS) + 2
    levels = Image.new('RGBA', (width * BAR_DETAIL, height * BAR_DETAIL * (BAR_WIDTH + 1)))
    for level in range(BAR_WIDTH + 1):
        color = '#5BE36F' if level > BAR_WIDTH / 2 else '#FFC93C' if level > BAR_WIDTH / 4 else '#FF5A4A'
        bar = Image.new('RGBA', (width, height), rgba(EDGE))
        draw = ImageDraw.Draw(bar)
        for y, (empty, brightness) in enumerate(BAR_ROWS, 1):
            draw.line([1, y, BAR_WIDTH, y], fill=rgba(empty))
            if level:
                draw.line([1, y, level, y], fill=tuple(int(v * brightness) for v in rgba(color)[:3]) + (255,))
        levels.paste(bar.resize((width * BAR_DETAIL, height * BAR_DETAIL), Image.NEAREST),
                     (0, height * BAR_DETAIL * level))
    save_image(levels, KKORI / 'textures/health/levels.png')
    save_font('health', [bitmap('health/levels', 7, 7, [chr(FIRST_LEVEL + i) for i in range(BAR_WIDTH + 1)])])


def build(digit_font, pixel_font):
    build_health_bar()
    build_skins(digit_font, pixel_font)
