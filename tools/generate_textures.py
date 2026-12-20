#!/usr/bin/env python3
"""Exports or verifies the artwork defined in art/wool_art.py.

  python3 tools/generate_textures.py            # --check (default): compare exports, write nothing
  python3 tools/generate_textures.py --write    # export every texture into the resource folder
  python3 tools/generate_textures.py --preview out.png   # an upscaled contact sheet for review
"""
import argparse
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / 'art'))
import wool_art  # noqa: E402

TEXTURES = ROOT / 'src/main/resources/assets/immersive_wool/textures'


def main():
    parser = argparse.ArgumentParser()
    group = parser.add_mutually_exclusive_group()
    group.add_argument('--write', action='store_true')
    group.add_argument('--check', action='store_true')
    group.add_argument('--preview')
    args = parser.parse_args()
    art = wool_art.textures()

    if args.preview:
        scale = 4
        cols = 6
        cell_w = max(im.width for im in art.values()) + 8
        cell_h = max(im.height for im in art.values()) + 8
        rows = (len(art) + cols - 1) // cols
        sheet = Image.new('RGBA', (cols * cell_w * scale, rows * cell_h * scale), (54, 48, 40, 255))
        for i, (name, im) in enumerate(sorted(art.items())):
            big = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
            sheet.alpha_composite(big, ((i % cols) * cell_w * scale + 4 * scale, (i // cols) * cell_h * scale + 4 * scale))
        sheet.save(args.preview)
        print(f'preview: {args.preview} ({len(art)} textures)')
        return 0

    if args.write:
        for name, im in art.items():
            path = TEXTURES / name
            path.parent.mkdir(parents=True, exist_ok=True)
            im.save(path)
        print(f'wrote {len(art)} textures')
        return 0

    differing = []
    for name, im in art.items():
        path = TEXTURES / name
        if not path.exists():
            differing.append(f'missing {name}')
            continue
        on_disk = Image.open(path).convert('RGBA')
        if on_disk.size != im.size or on_disk.tobytes() != im.tobytes():
            differing.append(f'differs {name}')
    known = {str(p.relative_to(TEXTURES)) for p in TEXTURES.rglob('*.png')} if TEXTURES.exists() else set()
    for extra in sorted(known - set(art)):
        differing.append(f'not generated {extra}')
    if differing:
        print('FAIL - textures out of date:')
        for line in differing:
            print('  ' + line)
        return 1
    print(f'PASS - {len(art)} textures match art/wool_art.py')
    return 0


if __name__ == '__main__':
    sys.exit(main())
