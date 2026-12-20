#!/usr/bin/env python3
"""Generates every repetitive resource from one source (spec 5 and 15: "Generate their repetitive data").

  python3 tools/generate_data.py            # --check (default): verify generated files, write nothing
  python3 tools/generate_data.py --write    # (re)write generated files

Generated: per-colour item models, the per-colour core-chain recipes (washing, drying, spinning, weaving), dyeing,
unravelling, yarn-to-string, the starter crafting recipes and their recipe-book advancements, item and entity tags,
block loot tables, blockstates and the generated part of en_us.json (material names). Hand-written and NOT generated:
block models, the base language file tools/lang/en_us.base.json, profiles, fiber sources and import mappings.
"""
import argparse
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / 'src/main/resources'
ASSETS = RES / 'assets/immersive_wool'
DATA = RES / 'data/immersive_wool'
NS = 'immersive_wool'

COLORS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan',
          'purple', 'blue', 'brown', 'green', 'red', 'black']
STAGES = [('raw_fleece', 'Raw Fleece'), ('wet_fleece', 'Wet Fleece'), ('clean_fleece', 'Clean Fleece'), ('yarn', 'Wool Yarn')]
STATIONS = ['wash_tub', 'drying_rack', 'spinning_wheel', 'weavers_loom']


def title(color):
    return ' '.join(w.capitalize() for w in color.split('_'))


def files():
    out = {}

    # ------------------------------------------------------------------------------------------- item models
    for stage, _ in STAGES:
        out[ASSETS / f'models/item/{stage}_template.json'] = {
            'parent': 'minecraft:item/generated',
            'textures': {'layer0': f'{NS}:item/{stage}', 'layer1': f'{NS}:item/{stage}_overlay'}}
        for color in COLORS:
            out[ASSETS / f'models/item/{color}_{stage}.json'] = {'parent': f'{NS}:item/{stage}_template'}
    for item in ['hand_carders', 'weavers_shuttle', 'woolworkers_notes', 'unfinished_textile_batch']:
        parent = 'minecraft:item/handheld' if item in ('hand_carders', 'weavers_shuttle') else 'minecraft:item/generated'
        out[ASSETS / f'models/item/{item}.json'] = {'parent': parent, 'textures': {'layer0': f'{NS}:item/{item}'}}
    for station in STATIONS:
        out[ASSETS / f'models/item/{station}.json'] = {'parent': f'{NS}:block/{station}'}

    # ------------------------------------------------------------------------------------------- blockstates
    rotations = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    for station in STATIONS:
        variants = {}
        for facing, y in rotations.items():
            variant = {'model': f'{NS}:block/{station}'}
            if y:
                variant['y'] = y
            variants[f'facing={facing}'] = variant
        out[ASSETS / f'blockstates/{station}.json'] = {'variants': variants}

    # ---------------------------------------------------------------------------------------- core recipes
    carding = {'tag': f'{NS}:carding_tools'}
    weaving_tools = {'tag': f'{NS}:weaving_tools'}
    for color in COLORS:
        out[DATA / f'recipes/washing/{color}_raw_fleece.json'] = {
            'type': f'{NS}:washing',
            'ingredient': {'item': f'{NS}:{color}_raw_fleece'},
            'input_count': 1,
            'result': {'item': f'{NS}:{color}_wet_fleece', 'count': 1},
            'water_mb_per_unit': 250,
            'duration_ticks': 160,
            'max_batch_units': 16}
        out[DATA / f'recipes/drying/{color}_wet_fleece.json'] = {
            'type': f'{NS}:drying',
            'ingredient': {'item': f'{NS}:{color}_wet_fleece'},
            'input_count': 1,
            'result': {'item': f'{NS}:{color}_clean_fleece', 'count': 1},
            'work_ticks': 600,
            'max_batch_units': 16}
        out[DATA / f'recipes/spinning/{color}_clean_fleece.json'] = {
            'type': f'{NS}:spinning',
            'ingredient': {'item': f'{NS}:{color}_clean_fleece'},
            'input_count': 1,
            'result': {'item': f'{NS}:{color}_yarn', 'count': 4},
            'tool': carding,
            'profile': f'{NS}:default_spinning',
            'result_grade_policy': 'spinning_grade',
            'max_batch_units': 16}
        out[DATA / f'recipes/weaving/{color}_yarn.json'] = {
            'type': f'{NS}:weaving',
            'ingredient': {'item': f'{NS}:{color}_yarn'},
            'input_count': 4,
            'result': {'item': f'minecraft:{color}_wool', 'count': 1},
            'tool': weaving_tools,
            'profile': f'{NS}:default_weaving',
            'yield_policy': 'artisan_wool',
            'max_batch_units': 16}
        out[DATA / f'recipes/string/{color}_yarn_to_string.json'] = {
            'type': 'minecraft:crafting_shapeless',
            'category': 'misc',
            'group': 'immersive_wool_yarn_to_string',
            'ingredients': [{'item': f'{NS}:{color}_yarn'}],
            'result': {'item': 'minecraft:string', 'count': 1}}
    out[DATA / 'recipes/weaving/string.json'] = {
        'type': f'{NS}:weaving',
        'ingredient': {'item': 'minecraft:string'},
        'input_count': 4,
        'result': {'item': 'minecraft:white_wool', 'count': 1},
        'tool': weaving_tools,
        'yield_policy': 'fixed',
        'duration_ticks': 120,
        'max_batch_units': 16}

    # ---------------------------------------------------------------------------------------------- dyeing
    families = {
        'clean_fleece': ([f'{NS}:{c}_clean_fleece' for c in COLORS], 1, lambda c: f'{NS}:{c}_clean_fleece', 1, False),
        'yarn': ([f'{NS}:{c}_yarn' for c in COLORS], 4, lambda c: f'{NS}:{c}_yarn', 4, True),
        'wool': ([f'minecraft:{c}_wool' for c in COLORS], 1, lambda c: f'minecraft:{c}_wool', 1, False),
    }
    for family, (inputs, count, result, result_count, grade) in families.items():
        for color in COLORS:
            recipe = {
                'type': f'{NS}:dyeing',
                'ingredient': [{'item': i} for i in inputs],
                'input_count': count,
                'dye': {'tag': f'forge:dyes/{color}'},
                'result': {'item': result(color), 'count': result_count},
                'water_mb_per_unit': 125,
                'duration_ticks': 120,
                'units_per_dye': 8,
                'max_batch_units': 16}
            if grade:
                recipe['preserve_grade'] = True
            out[DATA / f'recipes/dyeing/{family}/{color}.json'] = recipe

    # ------------------------------------------------------------------------------------------- unravelling
    out[DATA / 'recipes/unraveling/wool.json'] = {
        'type': f'{NS}:unraveling',
        'ingredient': [{'item': f'minecraft:{c}_wool'} for c in COLORS],
        'input_count': 1,
        'result': {'item': 'minecraft:string', 'count': 2},
        'tool': carding,
        'duration_ticks': 120,
        'max_batch_units': 16}
    out[DATA / 'recipes/unraveling/carpet.json'] = {
        'type': f'{NS}:unraveling',
        'ingredient': [{'item': f'minecraft:{c}_carpet'} for c in COLORS],
        'input_count': 3,
        'result': {'item': 'minecraft:string', 'count': 1},
        'tool': carding,
        'duration_ticks': 120,
        'max_batch_units': 16}

    # ------------------------------------------------------------------------------------- starter crafting
    shaped = {
        'wash_tub': (['P P', 'P P', 'PPP'], {'P': {'tag': 'minecraft:planks'}}, 'decorations'),
        'drying_rack': (['SSS', 'S S', 'S S'], {'S': {'item': 'minecraft:stick'}}, 'decorations'),
        'spinning_wheel': (['PPP', 'SPS', 'PCP'], {'P': {'tag': 'minecraft:planks'}, 'S': {'item': 'minecraft:stick'},
                                                    'C': {'item': 'minecraft:cobblestone'}}, 'decorations'),
        'weavers_loom': (['PPP', 'S S', 'PPP'], {'P': {'tag': 'minecraft:planks'}, 'S': {'item': 'minecraft:stick'}}, 'decorations'),
        'hand_carders': (['FF', 'PP'], {'F': {'item': 'minecraft:flint'}, 'P': {'tag': 'minecraft:planks'}}, 'equipment'),
        'weavers_shuttle': (['PS', 'SP'], {'P': {'tag': 'minecraft:planks'}, 'S': {'item': 'minecraft:stick'}}, 'equipment'),
    }
    for item, (pattern, key, category) in shaped.items():
        out[DATA / f'recipes/{item}.json'] = {
            'type': 'minecraft:crafting_shaped', 'category': category, 'pattern': pattern, 'key': key,
            'result': {'item': f'{NS}:{item}', 'count': 1}}
    out[DATA / 'recipes/woolworkers_notes.json'] = {
        'type': 'minecraft:crafting_shapeless', 'category': 'misc',
        'ingredients': [{'item': 'minecraft:paper'}, {'item': 'minecraft:stick'}],
        'result': {'item': f'{NS}:woolworkers_notes', 'count': 1}}
    unlocks = {'wash_tub': '#minecraft:planks', 'drying_rack': 'minecraft:stick', 'spinning_wheel': 'minecraft:cobblestone',
               'weavers_loom': '#minecraft:planks', 'hand_carders': 'minecraft:flint', 'weavers_shuttle': 'minecraft:stick',
               'woolworkers_notes': 'minecraft:paper'}
    for item, trigger_item in unlocks.items():
        items_predicate = {'tag': trigger_item[1:]} if trigger_item.startswith('#') else {'items': [trigger_item]}
        out[DATA / f'advancements/recipes/{item}.json'] = {
            'parent': 'minecraft:recipes/root',
            'criteria': {
                'has_item': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [items_predicate]}},
                'has_fleece': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'tag': f'{NS}:raw_fleece'}]}},
                'has_the_recipe': {'trigger': 'minecraft:recipe_unlocked', 'conditions': {'recipe': f'{NS}:{item}'}}},
            'requirements': [['has_item', 'has_fleece', 'has_the_recipe']],
            'rewards': {'recipes': [f'{NS}:{item}']}}

    # ------------------------------------------------------------------------------------------------ tags
    for stage, _ in STAGES:
        out[DATA / f'tags/items/{stage}.json'] = {'replace': False, 'values': [f'{NS}:{c}_{stage}' for c in COLORS]}
    out[DATA / 'tags/items/carding_tools.json'] = {'replace': False, 'values': [f'{NS}:hand_carders']}
    out[DATA / 'tags/items/weaving_tools.json'] = {'replace': False, 'values': [f'{NS}:weavers_shuttle']}
    out[DATA / 'tags/items/grants_notes.json'] = {'replace': False, 'values': [f'#{NS}:raw_fleece'] + [f'{NS}:{s}' for s in STATIONS]}
    out[DATA / 'tags/entity_types/fiber_source_candidates.json'] = {'replace': False, 'values': ['minecraft:sheep']}
    out[DATA / 'tags/entity_types/fiber_source_exclusions.json'] = {'replace': False, 'values': []}
    out[DATA / 'tags/blocks/workstations.json'] = {'replace': False, 'values': [f'{NS}:{s}' for s in STATIONS]}
    out[DATA / 'tags/blocks/shepherd_workstations.json'] = {'replace': False, 'values': [f'{NS}:weavers_loom', f'{NS}:spinning_wheel']}
    out[RES / 'data/minecraft/tags/blocks/mineable/axe.json'] = {'replace': False, 'values': [f'{NS}:{s}' for s in STATIONS]}

    # ------------------------------------------------------------------------------------------ loot tables
    for station in STATIONS:
        out[DATA / f'loot_tables/blocks/{station}.json'] = {
            'type': 'minecraft:block',
            'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{station}'}],
                       'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
            'random_sequence': f'{NS}:blocks/{station}'}

    # --------------------------------------------------------------------------------------------- language
    base = json.loads((ROOT / 'tools/lang/en_us.base.json').read_text(encoding='utf-8'))
    lang = dict(base)
    for stage, name in STAGES:
        for color in COLORS:
            lang[f'item.{NS}.{color}_{stage}'] = f'{title(color)} {name}'
    out[ASSETS / 'lang/en_us.json'] = dict(sorted(lang.items()))
    return out


def render(value):
    return json.dumps(value, indent=2, ensure_ascii=False) + '\n'


def main():
    parser = argparse.ArgumentParser()
    group = parser.add_mutually_exclusive_group()
    group.add_argument('--write', action='store_true')
    group.add_argument('--check', action='store_true')
    args = parser.parse_args()
    generated = files()
    if args.write:
        for path, value in generated.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(render(value), encoding='utf-8')
        print(f'wrote {len(generated)} files')
        return 0
    problems = []
    for path, value in generated.items():
        if not path.exists():
            problems.append(f'missing {path.relative_to(ROOT)}')
        elif path.read_text(encoding='utf-8') != render(value):
            problems.append(f'differs {path.relative_to(ROOT)}')
    if problems:
        print('FAIL - generated data out of date:')
        for p in problems:
            print('  ' + p)
        return 1
    print(f'PASS - {len(generated)} generated files match tools/generate_data.py')
    return 0


if __name__ == '__main__':
    sys.exit(main())
