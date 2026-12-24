"""왼쪽 위 HUD의 그림과 글꼴

좌표를 바꾸면 HudLayout도, 크기를 바꾸면 shaders/core/text.vsh의 HUD_SIZE도 함께 바꿔야 한다.
"""
from PIL import Image, ImageDraw

import menus
import skills
from common import (DEEP, EDGE, GOLD, KKORI, LINE, RESOURCES, VANILLA, bitmap, main_font, mix, rgba, save_font,
                    save_image)

WIDTH, HEIGHT = 160, 46
TOP = 4  # 화면 위쪽과의 간격
NAME_TOP, MONEY_TOP, BAR_TOP, BADGE_TOP, COIN_TOP = 8, 28, 21, 33, 28
BAR_PIECES = (1, 2, 4, 8, 16, 32, 64)
BADGE_ARROW = ('..1..', '.111.', '11111', '..1..', '..1..')

UNITS = 4  # 글자 그림은 1픽셀을 4칸으로 나눠 그린다
TEXT_SIZE, CELL, BASELINE, COLUMNS = 9, 12, 8, 16
COIN_SIZE, COIN_CELL = 9, 10
SKILL_TOP = 47  # 패널 아래의 스킬 아이콘
VITAL_WIDTH, VITAL_HEIGHT = 81, 9  # 핫바 위의 체력과 배고픔. 바닐라의 하트 10개와 같은 크기다
VITAL_BAR_X = 11
PARTY_TOP, PARTY_STEP, PARTY_ROWS = 69, 22, 4  # 스킬 아이콘 아래의 파티원
PARTY_WIDTH, PARTY_HEIGHT, PARTY_BAR_TOP = 104, 20, 11
# 막대 안쪽(높이 7)에서 위아래로 여백이 남게 다른 글자보다 작게 쓴다. /의 아래쪽 끝도 테두리를 넘지 않는다
VITAL_TEXT, VITAL_TEXT_SIZE, VITAL_BASELINE = list('0123456789./+ '), 7.5, 7
# 막대의 밝은 색과 어두운 색. 순서는 Vitals.Fill과 같다: 체력, 독, 시듦, 얼음, 배고픔, 허기
VITAL_FILLS = (('#E5484D', '#A81F2B'), ('#7FA62B', '#4F6E14'), ('#5B4A55', '#33272F'), ('#4FA3D9', '#2A6A9E'),
               ('#D98A2B', '#9A5612'), ('#7E8A3A', '#525C1E'))
PARTY_FILLS = (('#E5484D', '#A81F2B'), ('#7A7A88', '#4C4C58'))  # 보상을 나누는 파티원, 멀리 있는 파티원
HEART = ('.XX.XX.', 'XoXXXXX', 'XXXXXXX', 'XXXXXXX', '.XXXXX.', '..XXX..', '...X...')
DRUMSTICK = ('...XXX.', '..XoXXX', '..XXXXX', '..XXXX.', '.wXXX..', 'ww.....', '.w.....')
# 숨길 바닐라 그림. 탈것의 체력(vehicle_*)은 그대로 둔다
HIDDEN_HEARTS = [f'{kind}{hard}{part}{blink}' for kind in ('', 'poisoned_', 'withered_', 'frozen_', 'absorbing_')
                 for hard in ('', 'hardcore_') for part in ('full', 'half') for blink in ('', '_blinking')]
HIDDEN_HEARTS += ['container', 'container_blinking', 'container_hardcore', 'container_hardcore_blinking']
HIDDEN_FOOD = [f'food_{part}{hunger}' for part in ('empty', 'half', 'full') for hunger in ('', '_hunger')]
INFO_TOP = 4  # 강화 창의 안내 글자. 창 위쪽에서의 위치
# 원과 억은 소지금, 나머지 한글은 강화 창의 안내에 쓴다
TEXT = [chr(code) for code in range(0x20, 0x7F)] + list('원억→강화할장비를클릭하세요성공최대')


SKILL_ORDER = ('blade_wave', 'whirlwind', 'battle_stance', 'dash_slash', 'blade_storm',
               'heavy_blow', 'smash', 'iron_stance', 'earth_splitter', 'endure',
               'twin_stab', 'shadow_step', 'venom', 'shadow_dance', 'smoke_veil',
               'flurry', 'pierce', 'long_reach', 'dragon_charge', 'spear_rain',
               'leap_back', 'volley', 'hawk_eye', 'blast_arrow', 'arrow_rain',
               'magic_bolt', 'fireball', 'arcane_focus', 'meteor', 'frost',
               'tiger_claw', 'tiger_roar', 'predator', 'tiger_descent', 'hunting_hour',
               'flame_feather', 'fire_glide', 'burning_plume', 'phoenix', 'rebirth',
               'chain_lightning', 'waterspout', 'dragon_scale', 'ascension', 'judgment',
               'frost_thrust', 'turtle_shell', 'tortoise_armor', 'tidal_wave', 'sanctuary')


def ascent(top):
    """보스바 제목의 기준선에서 HUD 안의 세로 위치까지"""
    return 10 - TOP - top


def panel():
    image = Image.new('RGBA', (WIDTH, HEIGHT), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([20, 3, WIDTH - 1, HEIGHT - 4], 4, fill=rgba(DEEP, 225), outline=rgba(EDGE))
    draw.rounded_rectangle([21, 4, WIDTH - 2, HEIGHT - 5], 3, outline=rgba(GOLD))
    draw.line([24, 4, WIDTH - 5, 4], fill=rgba('#FFE08A'))
    draw.rectangle([0, 2, 41, 43], fill=rgba(EDGE))  # 얼굴 액자
    draw.rectangle([1, 3, 40, 42], fill=rgba(GOLD))
    draw.line([1, 3, 40, 3], fill=rgba('#FFE9B0'))
    draw.line([1, 3, 1, 42], fill=rgba('#F3C766'))
    draw.line([1, 42, 40, 42], fill=rgba('#8A5A14'))
    draw.rectangle([4, 6, 37, 39], fill=rgba(EDGE))
    draw.rectangle([47, 20, 152, 25], fill=rgba(EDGE))  # 빈 경험치 막대
    draw.rectangle([48, 21, 151, 24], fill=rgba(LINE))
    return image


def bar_piece(width):
    image = Image.new('RGBA', (width, 4), rgba('#FFA033'))
    draw = ImageDraw.Draw(image)
    draw.line([0, 0, width, 0], fill=rgba('#FFD76A'))
    draw.line([0, 3, width, 3], fill=rgba('#E07F1C'))
    return image


def badge():
    image = Image.new('RGBA', (11, 11), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.ellipse([0, 0, 10, 10], fill=rgba(EDGE))
    draw.ellipse([1, 1, 9, 9], fill=rgba('#2F9E4E'))
    draw.line([3, 2, 7, 2], fill=rgba('#7BE495'))
    for y, row in enumerate(BADGE_ARROW):
        for x, cell in enumerate(row):
            if cell == '1':
                image.putpixel((3 + x, 3 + y), (255, 255, 255, 255))
    return image


def coin():
    """소지금 앞의 동전. 옆의 글자와 같은 해상도로 그리고, 숫자의 세로 가운데에 맞춘다."""
    fine = 4  # 가장자리를 매끄럽게 하려고 더 크게 그린 뒤 줄인다
    scale = UNITS * fine
    size = COIN_SIZE * scale

    def disc(inset):
        mask = Image.new('L', (size, size), 0)
        ImageDraw.Draw(mask).ellipse([inset * scale, inset * scale, size - 1 - inset * scale, size - 1 - inset * scale],
                                     fill=255)
        return mask

    def shade(top, bottom):
        column = Image.new('RGBA', (1, size))
        for y in range(size):
            column.putpixel((0, y), mix(top, bottom, y / (size - 1)))
        return column.resize((size, size))

    image = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    for inset, top, bottom in ((0, '#6B430C', '#4A2C05'), (.6, '#FFE9A0', '#C8831C'), (1.4, '#C98A22', '#A86A12'),
                               (1.8, '#FFD766', '#F0A52A')):
        layer = shade(top, bottom)
        layer.putalpha(disc(inset))
        image = Image.alpha_composite(image, layer)
    font = main_font(int(5.2 * scale))
    left, top, right, bottom = font.getbbox('₩')
    position = ((size - (right - left)) / 2 - left, (size - (bottom - top)) / 2 - top)
    ImageDraw.Draw(image).text(position, '₩', font=font, fill=rgba('#7A4A0C'), stroke_width=scale // 10,
                               stroke_fill=rgba('#7A4A0C'))
    image = image.resize((COIN_SIZE * UNITS, COIN_SIZE * UNITS), Image.LANCZOS)

    digits = main_font(TEXT_SIZE * UNITS).getbbox('0', anchor='ls')
    middle = (MONEY_TOP + BASELINE - COIN_TOP) * UNITS + (digits[1] + digits[3]) / 2
    cell = Image.new('RGBA', (COIN_CELL * UNITS, COIN_CELL * UNITS), (0, 0, 0, 0))
    cell.paste(image, (0, round(middle - image.height / 2)))
    return cell


def vital_frame(icon, colors):
    """아이콘과 빈 막대"""
    image = Image.new('RGBA', (VITAL_WIDTH, VITAL_HEIGHT), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([0, 0, VITAL_WIDTH - 1, VITAL_HEIGHT - 1], 2, fill=rgba(EDGE))
    draw.rectangle([VITAL_BAR_X, 1, VITAL_WIDTH - 2, VITAL_HEIGHT - 2], fill=rgba(LINE))
    for y, row in enumerate(icon):
        for x, cell in enumerate(row):
            if cell != '.':
                image.putpixel((2 + x, 1 + y), rgba(colors[cell]))
    return image


def bar_sheet(fills):
    """한 줄에 한 가지 색, 한 칸에 너비가 1, 2, 4, ... 64인 조각 하나"""
    cell, height = BAR_PIECES[-1], VITAL_HEIGHT - 2
    sheet = Image.new('RGBA', (cell * len(BAR_PIECES), VITAL_HEIGHT * len(fills)), (0, 0, 0, 0))
    draw = ImageDraw.Draw(sheet)
    for row, (light, dark) in enumerate(fills):
        for column, width in enumerate(BAR_PIECES):
            for y in range(height):
                color = mix(light, dark, 0.25 + 0.75 * y / (height - 1)) if y else rgba(light)
                left, top = column * cell, row * VITAL_HEIGHT + 1 + y
                draw.line([left, top, left + width - 1, top], fill=color)
    return sheet


def bar_rows(first, fills):
    count = len(BAR_PIECES)
    return [''.join(chr(first + row * count + i) for i in range(count)) for row in range(len(fills))]


def party_frame():
    """이름과 레벨을 쓰는 어두운 바탕과, 그 아래의 빈 체력 막대"""
    image = Image.new('RGBA', (PARTY_WIDTH, PARTY_HEIGHT), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([0, 0, PARTY_WIDTH - 1, PARTY_HEIGHT - 1], 2, fill=rgba(DEEP, 200))
    draw.rounded_rectangle([0, PARTY_BAR_TOP, PARTY_WIDTH - 1, PARTY_HEIGHT - 1], 2, fill=rgba(EDGE))
    draw.rectangle([1, PARTY_BAR_TOP + 1, PARTY_WIDTH - 2, PARTY_HEIGHT - 2], fill=rgba(LINE))
    return image


def build_party(space, name_rows):
    """줄마다 높이만 다른 글꼴. 좌표를 바꾸면 PartyLayout도 함께 바꿔야 한다. 체력 숫자는 핫바 위의 글자를 쓴다."""
    save_image(party_frame(), KKORI / 'textures/hud/party_frame.png')
    save_image(bar_sheet(PARTY_FILLS), KKORI / 'textures/hud/party_bars.png')
    number_rows = text_sheet(VITAL_TEXT, VITAL_TEXT_SIZE, VITAL_BASELINE)[2]
    for row in range(PARTY_ROWS):
        top = PARTY_TOP + PARTY_STEP * row
        save_font(f'hud_party_{row}', [space, bitmap('hud/party_frame', ascent(top), PARTY_HEIGHT, [chr(0xE200)]),
                                       bitmap('hud/party_bars', ascent(top + PARTY_BAR_TOP), VITAL_HEIGHT,
                                              bar_rows(0xE210, PARTY_FILLS)),
                                       bitmap('hud/text', ascent(top + 1), CELL, name_rows)])
        save_font(f'hud_party_health_{row}', [space, bitmap('hud/vital_text', ascent(top + PARTY_BAR_TOP), CELL, number_rows)])


def build_vitals(space):
    text, widths, text_rows = text_sheet(VITAL_TEXT, VITAL_TEXT_SIZE, VITAL_BASELINE)
    save_image(text, KKORI / 'textures/hud/vital_text.png')
    save_widths(widths, 'hud-vitals')
    save_image(vital_frame(HEART, {'X': '#E5484D', 'o': '#FFC9C4'}), KKORI / 'textures/hud/vital_health.png')
    save_image(vital_frame(DRUMSTICK, {'X': '#C9772B', 'o': '#F2B873', 'w': '#F1E7D3'}), KKORI / 'textures/hud/vital_food.png')
    save_image(bar_sheet(VITAL_FILLS), KKORI / 'textures/hud/vital_bars.png')
    rows = bar_rows(0xE110, VITAL_FILLS)
    save_font('hud_vitals', [space, bitmap('hud/vital_health', ascent(0), VITAL_HEIGHT, [chr(0xE100)]),
                             bitmap('hud/vital_food', ascent(0), VITAL_HEIGHT, [chr(0xE101)]),
                             bitmap('hud/vital_bars', ascent(0), VITAL_HEIGHT, rows),
                             bitmap('hud/vital_text', ascent(0), CELL, text_rows)])
    for name in [f'heart/{heart}' for heart in HIDDEN_HEARTS] + HIDDEN_FOOD:
        save_image(Image.new('RGBA', (9, 9), (0, 0, 0, 0)), VANILLA / f'textures/gui/sprites/hud/{name}.png')


def text_sheet(chars, text_size, baseline):
    """글자 그림과 너비. 게임은 정수 픽셀로만 나아가므로 원래 너비와의 차이는 HudLayout이 공백으로 되돌린다."""
    font = main_font(text_size * UNITS)
    font_top = font.getmetrics()[0]
    size = CELL * UNITS
    row_count = -(-len(chars) // COLUMNS)
    sheet = Image.new('RGBA', (size * COLUMNS, size * row_count), (255, 255, 255, 0))
    widths = {' ': (2 * UNITS, round(font.getlength(' ')))}
    for i, char in enumerate(chars):
        if char == ' ':
            continue
        mask = Image.new('L', (size, size), 0)
        left = font.getbbox(char)[0]
        ImageDraw.Draw(mask).text((max(0, -left), baseline * UNITS - font_top), char, font=font, fill=255)
        advance = (int(0.5 + mask.getbbox()[2] / UNITS) + 1) * UNITS
        widths[char] = (advance, round(font.getlength(char)))
        white = Image.new('L', mask.size, 255)
        sheet.paste(Image.merge('RGBA', (white, white, white, mask)), (size * (i % COLUMNS), size * (i // COLUMNS)))
    rows = [''.join('\0' if c == ' ' else c for c in chars[r * COLUMNS:(r + 1) * COLUMNS]).ljust(COLUMNS, '\0')
            for r in range(row_count)]
    return sheet, widths, rows


def save_widths(widths, name):
    header = ('# 유니코드 = 게임이 나아가는 너비, 글꼴의 원래 너비 (1/4픽셀 단위). '
              '리소스팩의 글자 그림과 함께 만들어진다.\n')
    lines = ''.join(f'{ord(char):04x}={advance},{natural}\n' for char, (advance, natural) in sorted(widths.items()))
    (RESOURCES / f'{name}-widths.properties').write_text(header + lines, encoding='utf-8', newline='\n')


def skill_glyphs():
    """스킬 아이콘(E040~, Skill의 순서), 켜짐(E03E), 잠김(E03F), 대기시간 덮개(E090 + 단계). 그림은 skills.py가 만든다."""
    names = [f'skill_{name}' for name in SKILL_ORDER]
    files = {0xE040 + i: name for i, name in enumerate(names)} | {0xE03E: 'skill_active', 0xE03F: 'skill_locked'}
    files |= {0xE090 + step: f'skill_shade_{step}' for step in range(1, skills.SHADE_STEPS + 1)}
    return [bitmap(f'hud/{file}', ascent(SKILL_TOP), skills.SIZE, [chr(code)]) for code, file in files.items()]


def build():
    save_image(panel(), KKORI / 'textures/hud/panel.png')
    for width in BAR_PIECES:
        save_image(bar_piece(width), KKORI / f'textures/hud/bar_{width}.png')
    save_image(badge(), KKORI / 'textures/hud/badge.png')
    save_image(coin(), KKORI / 'textures/hud/coin.png')
    sheet, widths, rows = text_sheet(TEXT, TEXT_SIZE, BASELINE)
    save_image(sheet, KKORI / 'textures/hud/text.png')

    advances = {' ': 2}
    for bit in range(10):  # 1/4픽셀부터 128픽셀까지 왼쪽(F800~)과 오른쪽(F810~)으로 옮기는 공백
        advances[chr(0xF800 + bit)] = -(1 << bit) / 4
        advances[chr(0xF810 + bit)] = (1 << bit) / 4
    save_font('hud_space', [{'type': 'space', 'advances': advances}])
    space = {'type': 'reference', 'id': 'kkori:hud_space'}
    save_font('hud', [space, bitmap('hud/panel', ascent(0), HEIGHT, [chr(0xE010)]),
                      *(bitmap(f'hud/bar_{width}', ascent(BAR_TOP), 4, [chr(0xE020 + i)])
                        for i, width in enumerate(BAR_PIECES)),
                      bitmap('hud/badge', ascent(BADGE_TOP), 11, [chr(0xE030)]),
                      bitmap('hud/coin', ascent(COIN_TOP), COIN_CELL, [chr(0xE031)]),
                      *skill_glyphs()])
    for name, top in (('hud_name', NAME_TOP), ('hud_money', MONEY_TOP)):
        save_font(name, [space, bitmap('hud/text', ascent(top), CELL, rows)])
    save_font('hud_skill', [space, bitmap('hud/text', ascent(SKILL_TOP + 4), CELL, rows)])
    build_vitals(space)
    build_party(space, rows)
    save_font('menu_info', [space, bitmap('hud/text', 13 - INFO_TOP, CELL, rows)])
    save_font('menu_map', [space, bitmap('hud/text', 13 - menus.MAP_INFO_TOP, CELL, rows)])

    save_widths(widths, 'hud')
    for name in ('white_background', 'white_progress'):  # HUD를 싣는 흰색 보스바의 막대를 숨긴다
        save_image(Image.new('RGBA', (182, 5), (0, 0, 0, 0)),
                   VANILLA / f'textures/gui/sprites/boss_bar/{name}.png')
