"""입체 투구: 모양을 작은 정육면체로 쌓고, 겉으로 드러난 면만 모아 아이템 모델로 만든다.

좌표는 머리 가운데가 원점이고 1이 플레이어 모델의 1픽셀이다. 앞은 -z, 위는 +y, 입은 사람의 오른쪽은 +x.
투구 면에는 갑옷 원화를 붙이고 볏, 뿔, 보석은 같은 색으로 칠한다.
"""
import numpy as np
from PIL import Image

from armor import UNIT, flip, join, load, solid, strip
from common import KKORI, VANILLA, rgba, save_image, save_json
from weapons import MATERIALS, recolor, smooth

CELL = .5  # 정육면체 한 변
TRIMS = ('quartz', 'iron', 'netherite', 'redstone', 'copper', 'gold', 'emerald', 'diamond', 'lapis', 'amethyst', 'resin')  # 바닐라의 갑옷 장식 재료
LOW, HIGH = np.array([-12, -6, -9]), np.array([12, 14, 11])
SIZE = np.round((HIGH - LOW) / CELL).astype(int)
SHEET = 1024
WIDE, FRONT, TOP, BOTTOM = 5.75, 6.0, 5.6, -4.5
HELMET, CREST, HORN, RING, BOSS, GEM, SLIT = range(1, 8)
# 면의 방향: (이름, 축, 부호, 그림의 가로 축과 부호, 그림의 세로 축과 부호)
FACES = (('north', 2, -1, (0, -1), (1, -1)), ('south', 2, 1, (0, 1), (1, -1)), ('west', 0, -1, (2, 1), (1, -1)),
         ('east', 0, 1, (2, -1), (1, -1)), ('up', 1, 1, (0, 1), (2, 1)), ('down', 1, -1, (0, 1), (2, -1)))
LIGHT = np.array([.35, .8, -.5]) / np.linalg.norm([.35, .8, -.5])


def shell(p, grow=0.):
    """투구 겉면이 1인 값. 모서리가 둥근 상자 위에 둥근 지붕을 얹은 모양"""
    x, y, z = np.moveaxis(p, -1, 0)
    height = np.maximum(y, 0) / (TOP + grow)
    return ((np.abs(x) / (WIDE + grow)) ** 4.6 + (np.abs(z) / (FRONT + grow)) ** 4.6 + height ** 3.6) ** (1 / 4.6)


def horn(p):
    """오른쪽 뿔의 중심선에서 떨어진 거리와 뿌리(0)에서 끝(1)까지의 위치. 좌우가 같으므로 |x|로 계산한다."""
    q = np.stack([np.abs(p[..., 0]), p[..., 1], p[..., 2]], axis=-1)
    t = np.linspace(0, 1, 48)[:, None]
    points = np.array([[5., 1.6, .4], [10.2, 1.4, .4], [11.2, 6.2, -.6], [8.6, 11.6, -2.2]])
    curve = (1 - t) ** 3 * points[0] + 3 * (1 - t) ** 2 * t * points[1] + 3 * (1 - t) * t ** 2 * points[2] + t ** 3 * points[3]
    best, where = np.full(p.shape[:-1], 99.), np.zeros(p.shape[:-1])
    for at, point in zip(t[:, 0], curve):
        far = np.linalg.norm(q - point, axis=-1) - (1.75 * (1 - at) ** .8 + .3)
        where = np.where(far < best, at, where)
        best = np.minimum(best, far)
    return best, where


def shape():
    """칸마다 무엇으로 만들었는지. 빈 곳은 0, 머리가 들어가는 곳은 -1"""
    axes = [LOW[i] + CELL * (np.arange(SIZE[i]) + .5) for i in range(3)]
    p = np.stack(np.meshgrid(*axes, indexing='ij'), axis=-1)
    x, y, z = np.moveaxis(p, -1, 0)
    side = np.abs(x)
    cells = np.zeros(SIZE, dtype=int)
    chin = BOTTOM + .5 * (z < -2) - .5 * (z > 3.5)  # 목덜미를 조금 더 내린다
    cells[(shell(p) <= 1) & (y > chin)] = HELMET
    # 눈 위를 가로지르는 띠와 목덜미의 겹친 판
    ridge = (shell(p, .5) <= 1) & ((np.abs(y - (2.1 + .06 * side)) < .5) & (z < 2) | (z > 1.5) & (y > chin) & ((y < -3.5) | (np.abs(y + 1.75) < .5)))
    cells[ridge & (cells == 0)] = HELMET
    # 볏은 이마에서 시작해 뒤로 갈수록 높아진다
    back = smooth(z, -6, 5)
    cells[(side < .5) & (y > .5) & (shell(p, .7 + 1.3 * back) <= 1) & (cells == 0) & ((z > -5) | (y > 3))] = CREST
    # 뿔이 박힌 둥근 판
    disc = np.hypot(y - 1.4, z - .4)
    cells[(disc < 2.6) & (side < WIDE + .5) & (side > 4)] = BOSS
    far, at = horn(p)
    cells[(far <= 0) & (side > WIDE)] = HORN
    cells[(far <= .4) & (side > WIDE + 1) & ((np.abs(at - .27) < .022) | (np.abs(at - .37) < .018))] = RING
    # 눈구멍
    slit = (z < -4.9) & (y > chin) & (y < 1.1) & ((side < 4.1) & (np.abs(y - (.25 + .12 * side)) < .8) | (side < 1.1))
    cells[slit] = np.where(z[slit] > -5.5, SLIT, 0)
    cells[(np.hypot(np.hypot(x, y - 2.3), (z + FRONT) * .9) < 1.35) & (z < -5)] = GEM
    cells[(np.maximum(side, np.abs(z)) < 4) & (y < 4)] = np.where(y[(np.maximum(side, np.abs(z)) < 4) & (y < 4)] > -4, -1, 0)
    return cells


def painted(style):
    """투구 네 면과 윗면의 그림. 가로는 앞뒤 폭, 세로는 꼭대기에서 턱까지"""
    front, back = (recolor(load(name), style) for name in ('front', 'back'))
    face, nape = solid(front, (112, 48, 400, 385), 12, 10), solid(back, (108, 62, 404, 462), 12, 10)
    crown = solid(back, (130, 75, 382, 165), 12, 12)
    right = join(flip(strip(nape, 6, 12)), strip(nape, 7, 12), flip(strip(face, 0, 1)))
    left = join(flip(strip(face, 11, 12)), strip(nape, 0, 5), flip(strip(nape, 0, 6)))
    return {name: np.asarray(image.convert('RGB'), dtype='float32') / 255
            for name, image in (('north', face), ('south', nape), ('east', right), ('west', left), ('up', crown), ('down', crown))}


def ramp(colors, value):
    colors = np.array([rgba(c)[:3] for c in colors], dtype='float32') / 255
    at = np.clip(value, 0, 1) * (len(colors) - 1)
    index = np.minimum(at.astype(int), len(colors) - 2)
    part = (at - index)[..., None]
    return colors[index] * (1 - part) + colors[index + 1] * part


def slope(function, p):
    """겉면이 바라보는 방향"""
    step = .05
    parts = [function(p + step * np.eye(3)[i]) - function(p - step * np.eye(3)[i]) for i in range(3)]
    normal = np.stack(parts, axis=-1)
    return normal / np.maximum(np.linalg.norm(normal, axis=-1, keepdims=True), 1e-6)


def paint(name, p, kinds, open_air, arts, style):
    """면 하나의 색. p는 점마다의 좌표, kinds는 그 자리의 재료, open_air는 주위가 트인 정도(0~1)"""
    x, y, z = np.moveaxis(p, -1, 0)
    trim = ('#2A0E06', *(('#8E3A1C', style.trim, '#FFC09A')))
    art = arts[name]
    height, width = art.shape[:2]
    u = {'north': (FRONT - x) / 12, 'south': (x + FRONT) / 12, 'east': (FRONT - z) / 12, 'west': (z + FRONT) / 12}.get(name, (FRONT - x) / 12)
    v = (FRONT - z) / 12 if name in ('up', 'down') else (TOP - y) / (TOP - BOTTOM)
    color = art[np.clip((v * height).astype(int), 0, height - 1), np.clip((np.clip(u, .035, .965) * width).astype(int), 0, width - 1)]
    normal = slope(shell, p)
    light = normal @ LIGHT
    color = color * (.86 + .3 * light)[..., None]
    # 지붕은 면마다 방향이 달라 원화를 붙이면 무늬가 끊긴다. 띠 위쪽은 매끈한 금속과 앞뒤로 흐르는 줄무늬로 칠한다
    streak = .5 + .5 * np.sin(z * 1.1 + 2.2 * np.sin(x * 1.7)) * np.cos(x * 2.3)
    dome = ramp(style.metal, .35 + .3 * light + .3 * np.clip(light, 0, 1) ** 5 + .07 * streak)
    rib = np.abs(np.abs(x) - 2.6 + .05 * np.abs(z))
    dome = np.where((rib < .42)[..., None], ramp(trim, .42 + .4 * light), np.where((rib < .56)[..., None], dome * .35, dome))
    high = smooth(y, 2.75, 3.05)[..., None]
    color = color * (1 - high) + dome * high

    # 볏: 가장자리는 구리, 옆면은 뒤로 흐르는 결
    edge = shell(p, .7 + 1.3 * smooth(z, -6, 5))
    grain = .5 + .5 * np.sin(np.arctan2(y, z) * 26)
    crest = np.where((edge > .925)[..., None], ramp(trim, .45 + .4 * light), ramp(style.metal, .3 + .25 * light + .22 * grain))
    far, at = horn(p)
    normal = slope(lambda q: horn(q)[0], p)
    light = normal @ LIGHT
    shine = np.clip(light, 0, 1) ** 6
    groove = smooth(np.abs((at * 15) % 1 - .5), .34, .5) * (at > .3) * (at < .85)
    ember = smooth(at, .62, 1)[..., None]
    horns = ramp(('#0B090D', '#2E2633', '#6B5C6E', '#D8C6D2'), .36 + .3 * light + .3 * shine - .22 * groove)
    horns = horns * (1 - ember) + ramp(('#7A1E08', style.glow, '#FFD9A0'), .45 + .4 * light) * ember
    rings = ramp(trim, .5 + .35 * light + .25 * shine)
    disc = np.hypot(y - 1.4, z - .4)
    boss = np.where(((disc > 1.95) | (name in ('up', 'down')))[..., None], ramp(trim, .55 + .25 * (y - 1.4) / 2.6), ramp(style.metal, .32 + .1 * (y - 1.4)))
    round_ = np.hypot(x, y - 2.3)
    glint = np.clip(1 - np.hypot(x - .35, y - 2.75) / .55, 0, 1)
    gem = np.where((round_ > .98)[..., None], ramp(trim, .6 + .3 * (y - 2.3)), ramp(('#5A1002', style.glow, '#FFE2B0'), .42 - .22 * (y - 2.3) + .75 * glint))
    slit = np.broadcast_to(np.array([.03, .02, .035]), color.shape)
    for kind, part in ((CREST, crest), (HORN, horns), (RING, rings), (BOSS, boss), (GEM, gem), (SLIT, slit)):
        color = np.where((kinds == kind)[..., None], part, color)
    glows = (kinds == GEM) & (round_ < .98) | (kinds == HORN) & (at > .8)
    return np.clip(color * np.where(glows, 1, .5 + .5 * open_air)[..., None], 0, 1)


def rectangles(needed, allowed):
    """needed를 모두 덮는 직사각형들. 가려져서 안 보이는 칸(allowed)은 함께 덮어도 된다."""
    left = needed.copy()
    for a, b in np.argwhere(needed):
        if not left[a, b]:
            continue
        end = b + 1
        while end < needed.shape[1] and allowed[a, end]:
            end += 1
        while not needed[a, end - 1]:
            end -= 1
        bottom = a + 1
        while bottom < needed.shape[0] and allowed[bottom, b:end].all() and left[bottom, b:end].any():
            bottom += 1
        left[a:bottom, b:end] = False
        yield a, bottom, b, end


def around(cells):
    """주위가 트인 정도. 움푹한 곳일수록 작다."""
    filled = (cells != 0).astype(float)
    for axis in range(3):
        padded = np.pad(filled, [(2, 2) if i == axis else (0, 0) for i in range(3)])
        filled = sum(np.take(padded, range(i, i + SIZE[axis]), axis) for i in range(5)) / 5
    return filled


def sculpt(style):
    """(모델의 요소들, 그림)"""
    cells, arts = shape(), painted(style)
    dense = around(cells)
    density = UNIT  # 1픽셀을 그리는 텍스처 픽셀 수. 입은 갑옷과 같다
    per = round(CELL * density)
    patches = []
    for name, axis, sign, (across, across_sign), (down, down_sign) in FACES:
        ahead = np.roll(cells, -sign, axis)
        edge = [slice(None)] * 3
        edge[axis] = -1 if sign > 0 else 0
        ahead[tuple(edge)] = 0
        for level in range(SIZE[axis]):
            here, there = np.take(cells, level, axis), np.take(ahead, level, axis)
            rest = [i for i in range(3) if i != axis]
            if rest != [down, across]:
                here, there = here.T, there.T
            needed = (here > 0) & (there == 0)
            for a, b, c, d in rectangles(needed, needed | (here != 0) & (there != 0)):
                rows, columns = (np.arange((end - start) * per) + .5 for start, end in ((a, b), (c, d)))
                rows = LOW[down] + CELL * (a + rows / per if down_sign > 0 else b - rows / per)
                columns = LOW[across] + CELL * (c + columns / per if across_sign > 0 else d - columns / per)
                p = np.empty((len(rows), len(columns), 3))
                p[..., down], p[..., across] = rows[:, None], columns[None]
                plane = LOW[axis] + CELL * (level + (sign > 0))
                p[..., axis] = plane
                inside = p.copy()
                inside[..., axis] -= sign * CELL / 2
                index = tuple(np.moveaxis(np.clip(np.floor((inside - LOW) / CELL).astype(int), 0, SIZE - 1), -1, 0))
                outside = p.copy()
                outside[..., axis] += sign * CELL * 1.5
                near = tuple(np.moveaxis(np.clip(np.floor((outside - LOW) / CELL).astype(int), 0, SIZE - 1), -1, 0))
                open_air = 1 - smooth(dense[near], .3, .95)
                start, end = [0.] * 3, [0.] * 3
                start[axis] = end[axis] = float(plane)
                start[down], end[down] = LOW[down] + CELL * a, LOW[down] + CELL * b
                start[across], end[across] = LOW[across] + CELL * c, LOW[across] + CELL * d
                patches.append((name, start, end, paint(name, p, cells[index], open_air, arts, style)))
    patches.sort(key=lambda patch: -patch[3].shape[0])
    sheet = np.zeros((SHEET, SHEET, 4), dtype='uint8')
    x = y = tall = 0
    elements = []
    for name, start, end, colors in patches:
        height, width = colors.shape[:2]
        if x + width + 2 > SHEET:
            x, y, tall = 0, y + tall, 0
        tall = max(tall, height + 2)
        # 둘레를 한 줄씩 넓혀 두면 이음매에 빈 점이 보이지 않는다
        sheet[y:y + height + 2, x:x + width + 2, :3] = np.pad((colors * 255).round(), ((1, 1), (1, 1), (0, 0)), mode='edge')
        sheet[y:y + height + 2, x:x + width + 2, 3] = 255
        uv = [round(v * 16 / SHEET, 5) for v in (x + 1, y + 1, x + 1 + width, y + 1 + height)]
        elements.append({'from': [float(v) + 8 for v in start], 'to': [float(v) + 8 for v in end], 'faces': {name: {'uv': uv, 'texture': '#0'}}})
        x += width + 2
    # 쓰지 않은 아래쪽은 잘라 낸다. 텍스처 크기는 2의 거듭제곱으로 맞춘다
    height = 2 ** int(np.ceil(np.log2(y + tall)))
    for element in elements:
        for face in element['faces'].values():
            face['uv'] = [round(v * SHEET / height, 5) if i % 2 else v for i, v in enumerate(face['uv'])]
    return elements, Image.fromarray(sheet[:height], 'RGBA')


def build():
    elements, image = sculpt(MATERIALS['netherite'])
    name = 'item/armor/netherite_helmet'
    save_image(image, KKORI / f'textures/{name}.png')
    save_json({'textures': {'0': f'kkori:{name}', 'particle': f'kkori:{name}'},
               'display': {'head': {'scale': [1.6, 1.6, 1.6]}},  # 게임이 머리 위 아이템을 0.625배로 그린다
               'elements': elements}, KKORI / f'models/{name}.json', True)
    # 머리에 쓴 모습만 입체로 하고, 보관함과 손에서는 바닐라 설정 그대로 보인다
    flat = {'type': 'minecraft:select', 'property': 'minecraft:trim_material',
            'cases': [{'when': f'minecraft:{trim}', 'model': {'type': 'minecraft:model', 'model': f'minecraft:item/netherite_helmet_{trim}_trim'}}
                      for trim in TRIMS],
            'fallback': {'type': 'minecraft:model', 'model': 'minecraft:item/netherite_helmet'}}
    save_json({'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                         'cases': [{'when': 'head', 'model': {'type': 'minecraft:model', 'model': f'kkori:{name}'}}], 'fallback': flat}},
              VANILLA / 'items/netherite_helmet.json', True)
