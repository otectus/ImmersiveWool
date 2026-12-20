"""Editable pixel-art source for Immersive Wool. Deterministic: integer hashes, no random state, no resampling.

PNG files under src/main/resources/assets/immersive_wool/textures are delivery exports. Change this source, then run
`python3 tools/generate_textures.py --write` (and `--check` to verify, `--preview out.png` for a contact sheet).

Material items share one greyscale texture per stage (layer 0, tinted per colour in game) plus an untinted overlay
(layer 1) with the outline and stage details, so every colour, including white yarn, stays readable on pale slots.
Block model JSON in assets/immersive_wool/models/block is hand-written and editable in Blockbench.
"""
import math
from PIL import Image

# Ramps, darkest first. Warm timber shared with the sister mods' starter stations; no iron anywhere.
WOOD = ['#342820', '#503b2d', '#705139', '#916b48', '#af8658', '#c9a572']
WOOD_DARK = ['#2b211b', '#403026', '#59402f', '#704f37', '#896544', '#a07a53']
FLINT = ['#1e1e22', '#34343a', '#4c4c54', '#6a6a72', '#8d8d94']
PAPER = ['#8c7f66', '#b3a483', '#d4c7a5', '#eae0c4', '#f6f0dc']
LINEN = ['#5f5444', '#83755e', '#a7987c', '#c4b597', '#ddd0b2']
TWINE = ['#4a3622', '#6e5233', '#93714a']
OUTLINE = (44, 38, 34, 255)
SOFT_OUTLINE = (70, 62, 56, 255)


def rgba(hex_color, alpha=255):
    h = hex_color.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), alpha)


def hash2(x, y, salt=0):
    """Deterministic per-pixel value in 0..255 (a fixed integer hash, not random)."""
    h = (x * 374761393 + y * 668265263 + salt * 2246822519) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return (h ^ (h >> 16)) & 0xFF


def canvas(w=16, h=16):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


def grey(v, a=255):
    v = max(0, min(255, int(v)))
    return (v, v, v, a)


def blob_mask(lobes, size=16):
    """Union of circles [(cx, cy, r)] sampled at pixel centres."""
    mask = [[False] * size for _ in range(size)]
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            for cx, cy, r in lobes:
                if (px - cx) ** 2 + (py - cy) ** 2 <= r * r:
                    mask[y][x] = True
                    break
    return mask


def edge(mask, x, y):
    size = len(mask)
    if not mask[y][x]:
        return False
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nx, ny = x + dx, y + dy
        if nx < 0 or ny < 0 or nx >= size or ny >= size or not mask[ny][nx]:
            return True
    return False


def shade_blob(mask, base, top_light, salt, contrast):
    """Greyscale fleece body: lit from the top-left, lumpy per-pixel variation, darker toward the rim."""
    im = canvas()
    px = im.load()
    for y in range(16):
        for x in range(16):
            if not mask[y][x]:
                continue
            light = top_light * (1.0 - (x + y) / 30.0)
            lump = (hash2(x // 2, y // 2, salt) - 128) / 128.0 * contrast
            speck = (hash2(x, y, salt + 7) - 128) / 128.0 * contrast * 0.5
            value = base + light + lump + speck
            if edge(mask, x, y):
                value -= 26
            px[x, y] = grey(value)
    return im


def outline(mask, color=OUTLINE):
    im = canvas()
    px = im.load()
    for y in range(16):
        for x in range(16):
            if mask[y][x]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < 16 and 0 <= ny < 16 and mask[ny][nx]:
                    px[x, y] = color
                    break
    return im


# ---------------------------------------------------------------------------------------------------- fleece

RAW_LOBES = [(5.0, 9.0, 3.6), (8.5, 7.0, 4.2), (11.5, 9.5, 3.4), (7.5, 11.0, 3.4), (10.5, 11.8, 2.6), (4.2, 11.6, 2.2)]
WET_LOBES = [(5.0, 10.5, 3.2), (8.5, 9.5, 3.8), (11.5, 11.0, 3.0), (8.0, 12.6, 2.8), (6.6, 13.4, 1.6), (10.4, 13.8, 1.5)]
CLEAN_LOBES = [(4.6, 8.2, 3.3), (8.0, 5.8, 3.9), (11.6, 8.0, 3.4), (7.0, 10.6, 3.6), (11.0, 11.2, 3.0), (3.6, 11.4, 2.0), (13.2, 5.2, 1.4)]


def raw_fleece():
    mask = blob_mask(RAW_LOBES)
    body = shade_blob(mask, 196, 40, 11, 26)
    over = outline(mask)
    px = over.load()
    # Dirt specks and a wisp of straw (untinted): raw fleece is greasy and carries the field with it.
    for (x, y) in ((6, 9), (9, 7), (11, 11), (7, 12), (4, 11), (10, 9)):
        px[x, y] = rgba('#6e5a3c', 210)
    for (x, y) in ((12, 7), (13, 6)):
        px[x, y] = rgba('#c8a850')
    return body, over


def wet_fleece():
    mask = blob_mask(WET_LOBES)
    body = shade_blob(mask, 150, 28, 23, 18)
    over = outline(mask)
    px = over.load()
    # Clumped strands and droplets.
    for (x, y) in ((6, 11), (9, 10), (11, 12), (8, 13)):
        px[x, y] = rgba('#3a3a40', 150)
    for (x, y) in ((5, 15), (10, 15), (13, 13)):
        px[x, y] = rgba('#9cc8ff')
    for (x, y) in ((7, 8), (10, 8)):
        px[x, y] = rgba('#e4f0ff', 200)
    return body, over


def clean_fleece():
    mask = blob_mask(CLEAN_LOBES)
    body = shade_blob(mask, 214, 36, 31, 16)
    over = outline(mask, SOFT_OUTLINE)
    px = over.load()
    for (x, y) in ((6, 6), (9, 4), (12, 7), (5, 9)):
        px[x, y] = (255, 255, 255, 140)
    # Loose wisps outside the body.
    for (x, y) in ((1, 9), (14, 9), (15, 10), (2, 13)):
        px[x, y] = (230, 230, 230, 170)
    return body, over


def yarn():
    """A wound skein: an oval with diagonal windings and a loose end."""
    body = canvas()
    over = canvas()
    bp = body.load()
    op = over.load()
    mask = [[False] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            dx = (x + 0.5 - 8.0) / 6.2
            dy = (y + 0.5 - 8.4) / 5.0
            if dx * dx + dy * dy <= 1.0:
                mask[y][x] = True
    for y in range(16):
        for x in range(16):
            if not mask[y][x]:
                continue
            winding = ((x + y * 2) % 4)
            value = 206 + (24 if winding == 0 else 10 if winding == 1 else -8 if winding == 2 else -22)
            value += int(28 * (1.0 - (x + y) / 30.0))
            if edge(mask, x, y):
                value -= 30
            bp[x, y] = grey(value)
    o = outline(mask)
    over.alpha_composite(o)
    # Core hole and the loose end.
    op[8, 8] = OUTLINE
    op[7, 8] = (90, 80, 70, 255)
    for (x, y) in ((13, 12), (14, 13), (15, 13)):
        bp[x, y] = grey(200)
        op[x, y] = (0, 0, 0, 0)
    return body, over


# ------------------------------------------------------------------------------------------------------ tools

def fill(px, x0, y0, x1, y1, color):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if 0 <= x < 16 and 0 <= y < 16:
                px[x, y] = color


def hand_carders():
    im = canvas()
    px = im.load()
    # Two paddles, offset, each with a handle; flint teeth as dark points.
    for (ox, oy) in ((1, 2), (5, 6)):
        fill(px, ox, oy, ox + 7, oy + 5, rgba(WOOD[3]))
        fill(px, ox, oy, ox + 7, oy, rgba(WOOD[4]))
        fill(px, ox + 7, oy, ox + 7, oy + 5, rgba(WOOD[1]))
        fill(px, ox, oy + 5, ox + 7, oy + 5, rgba(WOOD[1]))
        for ty in range(oy + 1, oy + 5):
            for tx in range(ox + 1, ox + 7):
                if (tx + ty) % 2 == 0:
                    px[tx, ty] = rgba(FLINT[1 + hash2(tx, ty, 3) % 3])
        hx = ox + 8
        fill(px, hx, oy + 2, hx + 2, oy + 3, rgba(WOOD[4]))
        px[hx + 2, oy + 3] = rgba(WOOD[2])
    return im


def weavers_shuttle():
    im = canvas()
    px = im.load()
    # A pointed boat shape from lower-left to upper-right with a thread bobbin in the middle.
    for i in range(16):
        x = i
        y = 15 - i
        for w in range(-2, 3):
            xx, yy = x + w // 2, y + (w - w // 2)
            if 0 <= xx < 16 and 0 <= yy < 16:
                dist = abs(i - 7.5)
                if dist + abs(w) * 2.5 <= 8.2:
                    tone = 4 if w < 0 else 3 if w == 0 else 2
                    px[xx, yy] = rgba(WOOD[tone])
    for (x, y) in ((6, 8), (7, 7), (8, 6), (7, 8), (8, 7)):
        px[x, y] = rgba('#eae6dc')
    for (x, y) in ((6, 7), (9, 6)):
        px[x, y] = rgba(WOOD[1])
    px[1, 14] = rgba(WOOD[1])
    px[14, 1] = rgba(WOOD[1])
    return im


def woolworkers_notes():
    im = canvas()
    px = im.load()
    fill(px, 3, 2, 13, 14, rgba(PAPER[3]))
    fill(px, 3, 2, 13, 2, rgba(PAPER[4]))
    fill(px, 13, 2, 13, 14, rgba(PAPER[1]))
    fill(px, 3, 14, 13, 14, rgba(PAPER[1]))
    for y in (5, 7, 9, 11):
        fill(px, 6, y, 11, y, rgba(PAPER[0]))
    # The stick binding along the left edge.
    fill(px, 2, 1, 3, 15, rgba(WOOD[3]))
    fill(px, 2, 1, 2, 15, rgba(WOOD[4]))
    for y in (3, 8, 13):
        px[4, y] = rgba(TWINE[2])
    # A tiny sheep-shaped doodle.
    for (x, y) in ((9, 4), (10, 4), (9, 3)):
        px[x, y] = rgba('#ffffff')
    return im


def unfinished_textile_batch():
    im = canvas()
    px = im.load()
    mask = blob_mask([(8.0, 9.0, 5.6), (5.0, 7.4, 2.6), (11.0, 7.4, 2.6)])
    for y in range(16):
        for x in range(16):
            if mask[y][x]:
                tone = 2 + (1 if hash2(x // 2, y, 5) > 140 else 0) + (1 if x + y < 14 else 0)
                px[x, y] = rgba(LINEN[min(4, tone)])
    o = outline(mask)
    im.alpha_composite(o)
    # Twine tie and a paper tag.
    fill(px, 7, 4, 8, 14, rgba(TWINE[1]))
    fill(px, 3, 9, 12, 9, rgba(TWINE[1]))
    fill(px, 11, 11, 14, 14, rgba(PAPER[3]))
    px[12, 12] = rgba(PAPER[0])
    return im


# ------------------------------------------------------------------------------------------------- blocks

def planks(ramp, salt):
    """Horizontal boards with seams and grain, matching vanilla texel density without copying it."""
    im = canvas()
    px = im.load()
    for y in range(16):
        board = y // 4
        for x in range(16):
            offset = (board * 5) % 16
            seam_y = y % 4 == 3
            seam_x = (x + offset) % 16 == 0 and not seam_y
            grain = hash2(x // 3 + board * 7, y, salt) % 3
            tone = 3 - (1 if grain == 0 else 0) + (1 if hash2(x, y, salt + 1) > 236 else 0)
            if seam_y:
                tone = 1
            elif seam_x:
                tone = 2
            px[x, y] = rgba(ramp[max(0, min(len(ramp) - 1, tone))])
    return im


def staves():
    """Vertical tub staves with two darker wooden hoops."""
    im = canvas()
    px = im.load()
    for x in range(16):
        stave = x // 4
        for y in range(16):
            seam = x % 4 == 0
            tone = 3 if hash2(stave, y // 2, 41) > 90 else 2
            if seam:
                tone = 1
            if y in (3, 4, 11, 12):
                tone = 1 if y in (3, 11) else 0
                tone += 1
                px[x, y] = rgba(WOOD_DARK[tone + 1])
                continue
            px[x, y] = rgba(WOOD[tone])
    return im


def end_grain():
    im = canvas()
    px = im.load()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            ring = int(r) % 3
            tone = 4 - ring if r < 7 else 2
            px[x, y] = rgba(WOOD[max(1, min(5, tone))])
    for i in range(16):
        px[i, 0] = rgba(WOOD[1])
        px[i, 15] = rgba(WOOD[1])
        px[0, i] = rgba(WOOD[1])
        px[15, i] = rgba(WOOD[1])
    return im


def white():
    im = Image.new('RGBA', (16, 16), (255, 255, 255, 255))
    return im


def fiber_surface(stage):
    """Tileable greyscale surfaces for the bounded 3-D station bundles; tint is applied by the renderer."""
    im = canvas()
    px = im.load()
    for y in range(16):
        for x in range(16):
            if stage == 'wet':
                # Long, dark clumps with sparse reflected droplets.
                clump = ((x + (y // 4) * 2) % 5 == 0)
                value = 184 + (20 if (x + y) % 7 == 0 else 0) - (20 if clump else 0)
                value += (hash2(x // 2, y // 3, 71) % 17) - 8
            elif stage == 'clean':
                # Soft curls separated by small shadowed pockets.
                curl = ((x // 2 + y // 2) % 4)
                value = (242, 222, 250, 232)[curl]
                value += (hash2(x, y, 79) % 13) - 6
            else:
                # Greasy, irregular locks for raw fleece.
                lock = ((x + y * 2) % 6)
                value = 204 + (18 if lock <= 1 else -12 if lock == 4 else 0)
                value += (hash2(x // 2, y // 2, 67) % 21) - 10
            px[x, y] = grey(value)
    return im


def yarn_surface():
    """Diagonal wound strands for the in-world strand and growing bobbin."""
    im = canvas()
    px = im.load()
    for y in range(16):
        for x in range(16):
            winding = (x + y * 2) % 5
            value = 226 if winding == 0 else 201 if winding == 1 else 177
            value += (hash2(x, y, 83) % 9) - 4
            px[x, y] = grey(value)
    return im


def cloth_surface():
    """Subtle over-under weave: readable at normal block scale without a noisy high-resolution pattern."""
    im = canvas()
    px = im.load()
    for y in range(16):
        for x in range(16):
            cell = ((x // 2) + (y // 2)) & 1
            thread = (x + y) & 1
            value = 222 if cell == thread else 186
            if x % 4 == 3 or y % 4 == 3:
                value -= 10
            px[x, y] = grey(value)
    return im


def twine_surface():
    im = canvas()
    px = im.load()
    for y in range(16):
        for x in range(16):
            tone = 2 if (x + y) % 4 == 0 else 1 if (x - y) % 5 else 0
            px[x, y] = rgba(TWINE[tone])
    return im


def textures():
    """Every exported texture, keyed by path under textures/."""
    out = {}
    for name, fn in (('raw_fleece', raw_fleece), ('wet_fleece', wet_fleece), ('clean_fleece', clean_fleece), ('yarn', yarn)):
        body, over = fn()
        out[f'item/{name}.png'] = body
        out[f'item/{name}_overlay.png'] = over
    out['item/hand_carders.png'] = hand_carders()
    out['item/weavers_shuttle.png'] = weavers_shuttle()
    out['item/woolworkers_notes.png'] = woolworkers_notes()
    out['item/unfinished_textile_batch.png'] = unfinished_textile_batch()
    out['block/station_wood.png'] = planks(WOOD, 3)
    out['block/station_wood_dark.png'] = planks(WOOD_DARK, 9)
    out['block/station_wood_end.png'] = end_grain()
    out['block/tub_stave.png'] = staves()
    out['entity/fiber_raw.png'] = fiber_surface('raw')
    out['entity/fiber_wet.png'] = fiber_surface('wet')
    out['entity/fiber_clean.png'] = fiber_surface('clean')
    out['entity/yarn_wound.png'] = yarn_surface()
    out['entity/cloth_weave.png'] = cloth_surface()
    out['entity/station_wood.png'] = planks(WOOD, 3)
    out['entity/station_wood_dark.png'] = planks(WOOD_DARK, 9)
    out['entity/twine.png'] = twine_surface()
    out['entity/white.png'] = white()
    from gui_art import textures as gui_textures
    out.update(gui_textures())
    return out
