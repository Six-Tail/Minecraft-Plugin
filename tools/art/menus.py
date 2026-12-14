"""메뉴 배경과 제목, 기능 없는 칸을 가리는 덮개

칸 위치(*_SLOTS)를 바꾸면 StatMenu, TalentMenu, SkinMenu, EnhanceMenu의 칸 번호도 함께 바꿔야 한다.
"""
from PIL import Image, ImageDraw

from common import (BACKGROUND, DEEP, EDGE, GOLD, KKORI, LINE, MAX_GLYPH, PANEL, RESOURCES, VANILLA, bitmap, main_font,
                    mix, rgba, save_font, save_image, save_item)

WIDTH, HEIGHT = 176, 222  # 6줄 상자 화면
SLOTS = 54
SHARP = 4  # 제목은 GUI 배율 4에서 또렷하도록 4배로 그린다
CREAM = '#FFE9B0'

STAT_SLOTS = {4: GOLD, 19: '#E2574C', 21: '#4FBF6B', 37: '#4C9FE0', 39: '#E0B040',
              23: '#E2574C', 25: '#4C8CC8', 41: '#4BA564', 43: '#C9862F'}
TALENT_SLOTS = (20, 22, 24, 39, 41)
TALENT_LINKS = ((20, 39), (22, 39), (22, 41), (24, 41))
FIELD_SLOT, BACK_SLOT = 4, 45
SKIN_SLOTS = {20: '#9FB2D6', 22: '#F0642C', 24: '#58B4F0', 38: '#A35BF0', 40: '#E0B040', 42: '#8A8FA8'}
FIELDS = {'combat': ('전투', '#E2574C'), 'mining': ('채광', '#4C8CC8'),
          'gathering': ('채집', '#4BA564'), 'crafting': ('제작', '#C9862F')}
SKIN_ACCENT = '#8C6BD8'
ENHANCE_ACCENT = '#E0702E'
SKILL_ACCENT = '#5A7CF0'
# /스킬 창: 줄마다 무기 하나와 스킬 다섯 개(일반 둘, 패시브, 궁극기 둘)
SKILL_ROWS = tuple(tuple(row * 9 + column for column in (1, 3, 4, 5, 6, 7)) for row in range(6))
# 사방신 무기는 네 줄이라 한 줄 아래에서 시작한다
MYTHIC_ROWS = SKILL_ROWS[1:5]
MYTHIC_ACCENT = '#C8324E'
PAGE_SLOT = 8
SKILL_COLORS = (GOLD, '#5A7CF0', '#5A7CF0', '#4BA564', '#E0702E', '#E0702E')
WORN_SLOTS = (10, 19, 28, 37)
ITEM_SLOT, RESULT_SLOT = 21, 25
# 상태에 따라 바뀌는 그림. 배경 위에 얹고, 선택 표시를 가리도록 칸마다 같은 그림의 아이템도 놓는다.
STRIPS = {'result': (22, 23, 24), 'button': (39, 40, 41, 42, 43)}

# 제목: 글자, 색, 그림 너비, 놓을 위치
HEADINGS = {'stats': ('스탯', '#FFD76A', 48, (24, 22)), 'fields': ('분야', '#FFD76A', 48, (104, 22)),
            **{name: (label, CREAM, 48, (12, 18)) for name, (label, _) in FIELDS.items()},
            'skins': ('데미지 스킨', '#E6D8FF', 96, (40, 22)),
            'enhance': ('강화', '#FFD9B8', 48, (83, 17)), 'worn': ('착용', '#B8B8C8', 32, (18, 17)),
            'skills': ('스킬', '#D8E2FF', 48, (64, 1)), 'mythic': ('사방신', '#FFD9E0', 60, (58, 12))}
SMALL_HEADINGS = {'worn': 9}
MENU_HEADINGS = {'stats': ('stats', 'fields'), 'skins': ('skins',), 'enhance': ('enhance', 'worn'), 'skills': ('skills',),
                 'mythic': ('mythic',), **{name: (name,) for name in FIELDS}}

# 메뉴 제목 문자열에서 쓰는 글자. Java 코드의 값과 같아야 한다.
MENU_GLYPHS = {'stats': 0xE001, 'combat': 0xE002, 'mining': 0xE003, 'gathering': 0xE004, 'crafting': 0xE005,
               'skins': 0xE006, 'enhance': 0xE007, 'skills': 0xE008, 'mythic': 0xE009}
HEADING_GLYPHS = {'stats': 0xE011, 'fields': 0xE012, 'combat': 0xE013, 'mining': 0xE014, 'gathering': 0xE015,
                  'crafting': 0xE016, 'skins': 0xE017,  # skins는 두 조각이라 0xE018도 쓴다
                  'enhance': 0xE019, 'worn': 0xE01A, 'skills': 0xE01B, 'mythic': 0xE01C}
STRIP_GLYPHS = {'button_on': 0xE020, 'button_off': 0xE022, 'button_max': 0xE024,  # 두 조각씩
                'result_none': 0xE028, 'result_success': 0xE029, 'result_kept': 0xE02A, 'result_dropped': 0xE02B}
SPACES = {0xF008: -8, 0xF009: -153, 0xF00A: 31, 0xF00B: -165, 0xF00C: -137, 0xF00D: -1}


def slot_position(slot):
    return 8 + 18 * (slot % 9), 18 + 18 * (slot // 9)


def slot_center(slot):
    x, y = slot_position(slot)
    return x + 8, y + 8


def draw_slot(draw, slot, color):
    x, y = slot_position(slot)
    draw.rectangle([x - 4, y - 4, x + 19, y + 19], fill=rgba(EDGE))
    draw.rectangle([x - 3, y - 3, x + 18, y + 18], fill=rgba(color))
    draw.line([x - 3, y - 3, x + 18, y - 3], fill=mix(color, '#FFFFFF', .55))
    draw.line([x - 3, y - 3, x - 3, y + 18], fill=mix(color, '#FFFFFF', .35))
    draw.line([x - 3, y + 18, x + 18, y + 18], fill=mix(color, '#000000', .35))
    draw.line([x + 18, y - 3, x + 18, y + 18], fill=mix(color, '#000000', .35))
    draw.rectangle([x - 1, y - 1, x + 16, y + 16], fill=rgba(DEEP))
    for corner in ((x - 4, y - 4), (x + 19, y - 4), (x - 4, y + 19), (x + 19, y + 19)):
        draw.point(corner, fill=rgba(PANEL))


def draw_window(accent):
    image = Image.new('RGBA', (WIDTH, HEIGHT), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    right, bottom = WIDTH - 1, HEIGHT - 1
    draw.rectangle([0, 0, right, bottom], fill=rgba(EDGE))
    draw.rectangle([1, 1, right - 1, bottom - 1], fill=rgba(accent))
    draw.line([1, 1, right - 1, 1], fill=mix(accent, '#FFFFFF', .5))
    draw.line([1, 1, 1, bottom - 1], fill=mix(accent, '#FFFFFF', .3))
    draw.line([1, bottom - 1, right - 1, bottom - 1], fill=mix(accent, '#000000', .4))
    draw.line([right - 1, 1, right - 1, bottom - 1], fill=mix(accent, '#000000', .4))
    draw.rectangle([3, 3, right - 3, bottom - 3], fill=rgba(EDGE))
    for y in range(4, 126):  # 위에서 은은하게 번지는 빛
        draw.line([4, y, right - 4, y], fill=mix(BACKGROUND, accent, max(0, 1 - (y - 4) / 90) * .16))
    for corner in ((0, 0), (right, 0), (0, bottom), (right, bottom)):
        image.putpixel(corner, (0, 0, 0, 0))
    for x, direction in ((6, 1), (right - 6, -1)):
        for i in range(5):
            image.putpixel((x + direction * i, 6), mix(accent, '#FFFFFF', .25))
            image.putpixel((x, 6 + i), mix(accent, '#FFFFFF', .25))

    # 게임이 직접 그리는 "보관함" 글씨가 읽히도록 밝은 띠를 깐다
    draw.rectangle([4, 125, right - 4, bottom - 4], fill=rgba(PANEL))
    draw.line([4, 125, right - 4, 125], fill=rgba(EDGE))
    draw.rectangle([4, 126, right - 4, 135], fill=mix(accent, '#FFFFFF', .38))
    draw.line([4, 126, right - 4, 126], fill=mix(accent, '#FFFFFF', .65))
    for top, rows in ((139, 3), (197, 1)):  # 플레이어 인벤토리와 단축바의 실제 칸 위치
        draw.rectangle([7, top - 1, 168, top + 18 * rows - 2], fill=rgba(LINE))
        for row in range(rows):
            for column in range(9):
                x, y = 8 + 18 * column, top + 18 * row
                draw.rectangle([x, y, x + 15, y + 15], fill=rgba(DEEP))
    return image, draw


def draw_box(draw, left, right, color, top=46, bottom=116):
    draw.rounded_rectangle([left, top, right, bottom], 3, fill=mix(BACKGROUND, '#000000', .35),
                           outline=mix(color, BACKGROUND, .45))
    draw.line([left + 3, top, right - 3, top], fill=mix(color, BACKGROUND, .1))


def draw_link(draw, start, end, middle, color):
    for offset, fill in ((1, rgba(EDGE)), (0, mix(color, '#FFFFFF', .2))):
        x0, y0, x1, y1, y = (v + offset for v in (*start, *end, middle))
        draw.line([x0, y0, x0, y], fill=fill)
        draw.line([x0, y, x1, y], fill=fill)
        draw.line([x1, y, x1, y1], fill=fill)


def stat_menu():
    image, draw = draw_window(GOLD)
    draw_box(draw, 16, 86, GOLD)
    draw_box(draw, 89, 159, GOLD)
    for slot, color in STAT_SLOTS.items():
        draw_slot(draw, slot, color)
    return image


def talent_menu(color):
    image, draw = draw_window(color)
    for slot in TALENT_SLOTS[:3]:
        draw_link(draw, slot_center(FIELD_SLOT), slot_center(slot), 43, color)
    for start, end in TALENT_LINKS:
        draw_link(draw, slot_center(start), slot_center(end), 79, color)
    draw_slot(draw, FIELD_SLOT, GOLD)
    for slot in TALENT_SLOTS:
        draw_slot(draw, slot, color)
    x, y = slot_position(BACK_SLOT)
    draw.rounded_rectangle([x - 1, y - 1, x + 16, y + 16], 3, fill=rgba(EDGE))
    draw.rounded_rectangle([x, y, x + 15, y + 15], 3, fill=mix(color, BACKGROUND, .45))
    for i in range(5):
        draw.line([x + 4 + i, y + 7 - i, x + 4 + i, y + 8 + i], fill=rgba(CREAM))
    draw.rectangle([x + 8, y + 6, x + 12, y + 9], fill=rgba(CREAM))
    return image


def skin_menu():
    image, draw = draw_window(SKIN_ACCENT)
    draw_box(draw, 34, 142, SKIN_ACCENT)
    for slot, color in SKIN_SLOTS.items():
        draw_slot(draw, slot, color)
    return image


def enhance_menu():
    image, draw = draw_window(ENHANCE_ACCENT)
    draw_box(draw, 16, 51, ENHANCE_ACCENT, 33, 110)
    draw_box(draw, 55, 158, ENHANCE_ACCENT, 33, 110)
    for slot in WORN_SLOTS:
        x, y = slot_position(slot)
        draw.rectangle([x - 1, y - 1, x + 16, y + 16], fill=rgba(LINE))
        draw.rectangle([x, y, x + 15, y + 15], fill=rgba(DEEP))
    draw_slot(draw, ITEM_SLOT, '#8A8FA8')
    draw_slot(draw, RESULT_SLOT, GOLD)
    return image


def skills_menu(accent, rows):
    image, draw = draw_window(accent)
    x, y = slot_position(PAGE_SLOT)  # 다른 쪽으로 넘기는 단추
    draw.rounded_rectangle([x - 1, y - 1, x + 16, y + 16], 3, fill=rgba(EDGE))
    draw.rounded_rectangle([x, y, x + 15, y + 15], 3, fill=mix(accent, BACKGROUND, .35))
    for i in range(5):
        draw.line([x + 11 - i, y + 7 - i, x + 11 - i, y + 8 + i], fill=rgba(CREAM))
    draw.rectangle([x + 3, y + 6, x + 7, y + 9], fill=rgba(CREAM))
    for row in rows:
        for i, slot in enumerate(row):
            x, y = slot_position(slot)
            draw.rectangle([x - 1, y - 1, x + 16, y + 16], fill=mix(SKILL_COLORS[i], BACKGROUND, .25))
            draw.rectangle([x, y, x + 15, y + 15], fill=rgba(DEEP))
    return image


def draw_centered(image, text, size, color):
    font = main_font(size * SHARP)
    left, top, right, bottom = font.getbbox(text)
    x, y = (image.width - (right - left)) / 2 - left, (image.height - (bottom - top)) / 2 - top
    for offset, fill in ((2, EDGE), (0, color)):
        layer = Image.new('RGBA', image.size, (0, 0, 0, 0))
        ImageDraw.Draw(layer).text((x + offset, y + offset), text, font=font, fill=rgba(fill))
        image = Image.alpha_composite(image, layer)
    return image


def draw_button(text, color, text_color):
    width, height = 18 * len(STRIPS['button']), 18
    small = Image.new('RGBA', (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(small)
    draw.rounded_rectangle([0, 0, width - 1, height - 1], 2, fill=rgba(EDGE))
    for y in range(1, height - 1):
        draw.line([1, y, width - 2, y], fill=mix(color, '#000000', (y - 1) / (height - 3) * .35))
    draw.line([2, 1, width - 3, 1], fill=mix(color, '#FFFFFF', .5))
    draw.line([2, height - 2, width - 3, height - 2], fill=mix(color, '#000000', .55))
    for corner in ((1, 1), (width - 2, 1), (1, height - 2), (width - 2, height - 2)):
        small.putpixel(corner, rgba(EDGE))
    return draw_centered(small.resize((width * SHARP, height * SHARP), Image.NEAREST), text, 10, text_color)


def draw_arrows():
    width, height = 18 * len(STRIPS['result']), 18
    image = Image.new('RGBA', (width * SHARP, height * SHARP), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    for i, strength in enumerate((.35, .65, 1)):
        x, y = (width / 2 - 10 + 7 * i) * SHARP, height / 2 * SHARP
        points = [(x, y - 4 * SHARP), (x + 4 * SHARP, y), (x, y + 4 * SHARP)]
        draw.line(points, fill=mix(BACKGROUND, '#FFC08A', strength), width=7, joint='curve')
    return image


def strip_images():
    blank = Image.new('RGBA', (18 * len(STRIPS['result']) * SHARP, 18 * SHARP), (0, 0, 0, 0))
    return {'button_on': draw_button('강화하기', '#E0702E', '#FFFFFF'),
            'button_off': draw_button('강화하기', '#4A4D63', '#9A9DB2'),
            'button_max': draw_button('최대 단계', '#8A6420', '#FFE9B0'),
            'result_none': draw_arrows(),
            'result_success': draw_centered(blank, '성공!', 12, '#7BF59A'),
            'result_kept': draw_centered(blank, '실패', 12, '#C9CEDA'),
            'result_dropped': draw_centered(blank, '하락', 12, '#FF6B5E')}


def build_strips(background):
    """상태 그림의 글자와, 칸마다 얹을 같은 그림의 아이템(kkori:menu/enhance_상태_번호)을 만든다."""
    providers = []
    sharp = background.resize((WIDTH * SHARP, HEIGHT * SHARP), Image.NEAREST)
    for name, image in strip_images().items():
        x, y = slot_position(STRIPS[name.split('_')[0]][0])
        drawn = sharp.copy()
        drawn.alpha_composite(image, ((x - 1) * SHARP, (y - 1) * SHARP))
        for i, slot in enumerate(STRIPS[name.split('_')[0]]):
            left, top = (v * SHARP for v in slot_position(slot))
            save_item(f'menu/enhance_{name}_{i}', drawn.crop((left, top, left + 16 * SHARP, top + 16 * SHARP)))
        for i, part in enumerate(split(keep_width(image))):
            save_image(part, KKORI / f'textures/gui/enhance_{name}_{i}.png')
            providers.append(bitmap(f'gui/enhance_{name}_{i}', 13 - (y - 1), 18, [chr(STRIP_GLYPHS[name] + i)]))
    return providers


def keep_width(image):
    """게임은 투명한 오른쪽 끝을 잘라 너비를 재므로, 거의 보이지 않는 점을 찍어 너비를 고정한다."""
    corner = (image.width - 1, 0)
    if image.getpixel(corner)[3] == 0:
        image.putpixel(corner, (0, 0, 0, 1))
    return image


def draw_heading(text, color, width, points=12):
    font = main_font(points * SHARP)
    size = (width * SHARP, 16 * SHARP)
    left, top, right, bottom = font.getbbox(text)
    x, y = (size[0] - (right - left)) // 2 - left, (size[1] - (bottom - top)) // 2 - top
    image = Image.new('RGBA', size, (0, 0, 0, 0))
    for offset, fill in ((3, EDGE), (0, color)):
        layer = Image.new('RGBA', size, (0, 0, 0, 0))
        ImageDraw.Draw(layer).text((x + offset, y + offset), text, font=font, fill=rgba(fill))
        image = Image.alpha_composite(image, layer)
    return keep_width(image)


def split(image):
    """글자 그림의 크기 한도를 넘는 제목은 반으로 나눈다."""
    if image.width <= MAX_GLYPH:
        return [image]
    half = image.width // 2
    return [keep_width(image.crop((half * part, 0, half * (part + 1), image.height))) for part in range(2)]


def build_masks(menus, headings):
    """게임은 빈칸에도 선택 표시를 그린다. 배경과 똑같은 그림의 아이템을 얹어 가린다."""
    for folder in ('textures/item/menu', 'items/menu', 'models/item/menu'):
        for old in (KKORI / folder).glob('mask_*'):
            old.unlink()
    used = {'stats': set(STAT_SLOTS), 'skins': set(SKIN_SLOTS),
            'enhance': {*WORN_SLOTS, ITEM_SLOT, RESULT_SLOT, *STRIPS['result'], *STRIPS['button']},
            'skills': {PAGE_SLOT, *(slot for row in SKILL_ROWS for slot in row)},
            'mythic': {PAGE_SLOT, *(slot for row in MYTHIC_ROWS for slot in row)}}
    masks, lines = {}, []
    for name, menu in menus.items():
        sharp = menu.resize((WIDTH * SHARP, HEIGHT * SHARP), Image.NEAREST)
        for heading in MENU_HEADINGS[name]:
            x, y = HEADINGS[heading][3]
            sharp.alpha_composite(headings[heading], (x * SHARP, y * SHARP))
        for slot in range(SLOTS):
            if slot in used.get(name, {FIELD_SLOT, BACK_SLOT, *TALENT_SLOTS}):
                continue
            x, y = slot_position(slot)
            mask = menu.crop((x, y, x + 16, y + 16))
            detailed = sharp.crop((x * SHARP, y * SHARP, (x + 16) * SHARP, (y + 16) * SHARP))
            if mask.resize(detailed.size, Image.NEAREST).tobytes() != detailed.tobytes():
                mask = detailed  # 제목 일부가 걸친 칸
            key = mask.tobytes()
            if key not in masks:
                masks[key] = len(masks)
                save_item(f'menu/mask_{masks[key]}', mask)
            lines.append(f'{name}.{slot}={masks[key]}')
    header = '# 메뉴.칸 = 그 칸의 배경과 똑같은 그림(kkori:menu/mask_N). 메뉴 이미지와 함께 만들어진다.\n'
    (RESOURCES / 'menu-masks.properties').write_text(header + '\n'.join(lines) + '\n', encoding='utf-8', newline='\n')
    # 선택 표시의 앞쪽 한 겹은 아이템 위에 그려져 가릴 수 없으므로 투명하게 바꾼다
    save_image(Image.new('RGBA', (24, 24), (0, 0, 0, 0)),
               VANILLA / 'textures/gui/sprites/container/slot_highlight_front.png')


def build():
    menus = {'stats': stat_menu(), **{name: talent_menu(color) for name, (_, color) in FIELDS.items()},
             'skins': skin_menu(), 'enhance': enhance_menu(), 'skills': skills_menu(SKILL_ACCENT, SKILL_ROWS),
             'mythic': skills_menu(MYTHIC_ACCENT, MYTHIC_ROWS)}
    headings = {name: draw_heading(text, color, width, SMALL_HEADINGS.get(name, 12)) for name, (text, color, width, _) in HEADINGS.items()}
    build_masks(menus, headings)

    providers = [{'type': 'space', 'advances': {chr(code): advance for code, advance in SPACES.items()}}]
    for name, image in menus.items():
        save_image(image, KKORI / f'textures/gui/menu_{name}.png')
        providers.append(bitmap(f'gui/menu_{name}', 13, HEIGHT, [chr(MENU_GLYPHS[name])]))
    for name, image in headings.items():
        parts = split(image)
        for i, part in enumerate(parts):
            file = f'head_{name}' if len(parts) == 1 else f'head_{name}_{i + 1}'
            save_image(part, KKORI / f'textures/gui/{file}.png')
            providers.append(bitmap(f'gui/{file}', 13 - HEADINGS[name][3][1], 16, [chr(HEADING_GLYPHS[name] + i)]))
    save_font('menu', providers + build_strips(menus['enhance']))
