"""스킬 아이콘. 파일 이름은 Skill과 같아야 한다.

원화(source/icons*.webp)는 OpenAI 이미지 모델로 만든 3×2칸짜리 그림이다. HUD에서는 아이콘(글자) 위에 남은 시간만큼
어두운 덮개를 얹고, /스킬 창에서는 아이템 그림으로 쓴다.
"""
from PIL import Image, ImageChops, ImageDraw, ImageFilter

from common import EDGE, KKORI, mix, rgba, save_image, save_item
from weapons import SOURCE

SIZE, SHARP = 18, 4  # HUD에서의 크기와 해상도
SHADE_STEPS = 16
MARGIN = 12  # 칸 사이의 검은 선을 피해 안쪽만 쓴다

SWORD, GREATSWORD, DAGGER, SPEAR, BOW, STAFF = '#FF6A5C', '#FFB347', '#A06BFF', '#58D4FF', '#7BE85A', '#FF8A3C'
TIGER, BIRD, DRAGON, TORTOISE = '#E6F2FF', '#FF5A3C', '#2FE0C0', '#4A8CFF'
# 원화의 칸 순서(왼쪽 위부터)대로 이름과 테두리 색
SHEETS = {'icons1': (('whirlwind', SWORD), ('dash_slash', SWORD), ('smash', GREATSWORD),
                     ('endure', GREATSWORD), ('shadow_step', DAGGER), ('venom', BOW)),
          'icons2': (('pierce', SPEAR), ('leap_back', SPEAR), ('volley', BOW),
                     ('blast_arrow', STAFF), ('fireball', STAFF), ('frost', SPEAR)),
          'icons3': (('blade_wave', SWORD), ('battle_stance', SWORD), ('blade_storm', SWORD),
                     ('heavy_blow', GREATSWORD), ('iron_stance', GREATSWORD), ('earth_splitter', GREATSWORD)),
          'icons4': (('twin_stab', DAGGER), ('shadow_dance', DAGGER), ('smoke_veil', DAGGER),
                     ('flurry', SPEAR), ('long_reach', SPEAR), ('dragon_charge', SPEAR)),
          'icons5': (('spear_rain', SPEAR), ('hawk_eye', BOW), ('arrow_rain', BOW),
                     ('magic_bolt', SPEAR), ('arcane_focus', DAGGER), ('meteor', STAFF)),
          'icons6': (('tiger_claw', TIGER), ('tiger_roar', TIGER), ('predator', TIGER),
                     ('tiger_descent', TIGER), ('hunting_hour', TIGER), ('flame_feather', BIRD)),
          'icons7': (('fire_glide', BIRD), ('burning_plume', BIRD), ('phoenix', BIRD),
                     ('rebirth', BIRD), ('chain_lightning', DRAGON), ('waterspout', DRAGON)),
          'icons8': (('dragon_scale', DRAGON), ('ascension', DRAGON), ('judgment', DRAGON),
                     ('frost_thrust', TORTOISE), ('turtle_shell', TORTOISE), ('tortoise_armor', TORTOISE)),
          'icons9': (('tidal_wave', TORTOISE), ('sanctuary', TORTOISE))}  # 나머지 네 칸은 쓰지 않는다


def rounded(size, inset, radius):
    mask = Image.new('L', (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).rounded_rectangle([inset * 4, inset * 4, (size - inset) * 4 - 1, (size - inset) * 4 - 1], radius * 4, fill=255)
    return mask.resize((size, size), Image.LANCZOS)


def framed(picture, color, size):
    """어두운 외곽선과 색 테두리를 두른다."""
    unit = size / 72
    icon = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    for inset, fill in ((0, rgba(EDGE)), (3, mix(color, '#FFFFFF', .25)), (5.5, rgba(EDGE))):
        icon.paste(fill, (0, 0), rounded(size, round(inset * unit), round((9 - inset) * unit) + 1))
    inner = round(6.5 * unit)
    icon.paste(picture.resize((size, size), Image.LANCZOS), (0, 0), rounded(size, inner, round(3 * unit) + 1))
    return icon


def pictures():
    for sheet, cells in SHEETS.items():
        image = Image.open(SOURCE / f'{sheet}.webp').convert('RGB')
        width, height = image.width // 3, image.height // 2
        for i, (name, color) in enumerate(cells):
            x, y = width * (i % 3), height * (i // 3)
            yield name, color, image.crop((x + MARGIN, y + MARGIN, x + width - MARGIN, y + height - MARGIN))


def shade(step):
    """아이콘을 아래에서부터 step/SHADE_STEPS만큼 덮는 어두운 그림"""
    size = SIZE * SHARP
    mask = rounded(size, 0, 9)
    top = round(size * (1 - step / SHADE_STEPS))
    alpha = mask.point(lambda v: v * 205 // 255)
    alpha.paste(mask.point(lambda v: v * 95 // 255).crop((0, 0, size, top)), (0, 0))  # 숫자가 읽히도록 위쪽도 조금 어둡게
    image = Image.new('RGBA', (size, size), rgba('#06070C'))
    image.putalpha(alpha)
    return image


def locked():
    size = SIZE * SHARP
    icon = framed(Image.new('RGB', (size, size), '#1B1C28'), '#5A5D75', size)
    draw = ImageDraw.Draw(icon)
    draw.arc([25, 17, 47, 43], 180, 360, fill=rgba('#9A9DB2'), width=5)
    draw.line([27, 29, 27, 38], fill=rgba('#9A9DB2'), width=5)
    draw.line([45, 29, 45, 38], fill=rgba('#9A9DB2'), width=5)
    draw.rounded_rectangle([20, 34, 52, 56], 4, fill=rgba('#9A9DB2'))
    draw.ellipse([33, 41, 39, 47], fill=rgba('#1B1C28'))
    return icon


def active():
    """켜져 있는 패시브에 얹는 빛나는 테두리"""
    size = SIZE * SHARP
    ring = Image.new('L', (size, size), 0)
    ring.paste(255, (0, 0), rounded(size, 0, 9))
    ring.paste(0, (0, 0), rounded(size, 6, 5))
    image = Image.new('RGBA', (size, size), rgba('#8DFFB0'))
    inner = ring.filter(ImageFilter.GaussianBlur(5))
    glow = Image.new('L', (size, size), 0)
    glow.paste(inner, (0, 0), rounded(size, 0, 9))
    image.putalpha(ImageChops.lighter(glow, ring.point(lambda v: v * 235 // 255)))
    return image


def build():
    """글꼴은 hud.py가 만든다."""
    for name, color, picture in pictures():
        save_image(framed(picture, color, SIZE * SHARP), KKORI / f'textures/hud/skill_{name}.png')
        save_item(f'skill/{name}', framed(picture, color, 64))
    for step in range(1, SHADE_STEPS + 1):
        save_image(shade(step), KKORI / f'textures/hud/skill_shade_{step}.png')
    save_image(active(), KKORI / 'textures/hud/skill_active.png')
    save_image(locked(), KKORI / 'textures/hud/skill_locked.png')
