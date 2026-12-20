# Pack Authors Guide

Everything in Immersive Wool's processing chain — all six station recipe types, spinning/weaving difficulty profiles, mob fiber sources, and external import mappings — is data-driven. Definitions are parsed by strict readers (`WoolDataReader`) that reject malformed files with a logged reason rather than half-loading invalid data.

* **Minecraft pack format (`1.20.1`):** `15` (`pack.mcmeta`)
* **Forge conditions:** Every non-recipe definition under `data/<namespace>/immersive_wool/...` supports Forge `"conditions"` (such as `forge:mod_loaded`); files whose conditions fail are skipped silently.
* **Atomic reload safety:** `WoolDataLoader` validates all profiles, sources, and mappings into a new generation on reload (up to `256` files per folder). If `immersive_wool:default_spinning` or `immersive_wool:default_weaving` is missing after reload, the entire data reload is rejected and the previous generation stays active. Active stations snapshot their parameters at **Start**, so reloading datapacks never breaks in-flight jobs (active sessions safely seal during the reload swap).
* **Diagnostic checks:** Run `/immersivewool report` and `/immersivewool sources` in-game to inspect accepted recipe counts, coverage gaps, data problems, and any crafting loops.

## Sample `pack.mcmeta`

```json
{
  "pack": {
    "description": "Custom Immersive Wool datapack",
    "pack_format": 15
  }
}
```

---

## Station recipe types

All six custom recipe types (`data/<namespace>/recipes/...`) share these common fields:

| Field | Type | Default | Bounds & Rules |
| --- | --- | --- | --- |
| `type` | String | *(required)* | One of `immersive_wool:washing`, `drying`, `spinning`, `weaving`, `dyeing`, `unraveling`. |
| `ingredient` | Ingredient | *(required)* | Item, `#tag`, or array of ingredients. Resolves to at least 1 item (stations refuse items carrying unexpected NBT). |
| `input_count` | Int | `1` | `1–64` items consumed per batch unit. |
| `result` | ItemStack | *(required)* | `{ "item": "...", "count": N }`. Non-empty output per batch unit. |
| `max_batch_units` | Int | `16` | `1–16`; `result.count × max_batch_units` must be `<= 128`. Also capped at runtime by `processing.activeBatchUnits`. |

If two recipes of the same type claim the same input item, the lexicographically **lower recipe ID** wins and the conflict is logged in `/immersivewool report`.

### 1. `immersive_wool:washing` (Wool Wash Tub & direct washing)

| Field | Type | Default | Bounds |
| --- | --- | --- | --- |
| `water_mb_per_unit` | Int | *(required)* | `0–4000` mB water per unit. |
| `duration_ticks` | Int | *(required)* | `1–72000` ticks per batch (multiplied by `processing.washTimeMultiplier`). |

```json
{
  "type": "immersive_wool:washing",
  "ingredient": { "item": "immersive_wool:white_raw_fleece" },
  "input_count": 1,
  "result": { "item": "immersive_wool:white_wet_fleece", "count": 1 },
  "water_mb_per_unit": 250,
  "duration_ticks": 160,
  "max_batch_units": 16
}
```

### 2. `immersive_wool:drying` (Fleece Drying Rack)

Each rack lane holds up to `16` items and must contain an exact multiple of `input_count`.

| Field | Type | Default | Bounds |
| --- | --- | --- | --- |
| `work_ticks` | Int | *(required)* | `1–72000` work ticks at rate `1.0` (multiplied by `processing.dryTimeMultiplier`). |

```json
{
  "type": "immersive_wool:drying",
  "ingredient": { "item": "immersive_wool:white_wet_fleece" },
  "input_count": 1,
  "result": { "item": "immersive_wool:white_clean_fleece", "count": 1 },
  "work_ticks": 600,
  "max_batch_units": 16
}
```

### 3. `immersive_wool:spinning` (Spinning Wheel)

| Field | Type | Default | Rules |
| --- | --- | --- | --- |
| `tool` | Ingredient | *(required)* | Required tool slot item (built-in: `{"tag": "immersive_wool:carding_tools"}`). |
| `profile` | ResourceLocation | *(required)* | Must match a loaded `spinning_profiles` ID; otherwise rejected. |
| `result_grade_policy` | String | `"spinning_grade"` | `"spinning_grade"` (output must be an Immersive Wool `YarnItem`) or `"none"` (ungraded output). |

```json
{
  "type": "immersive_wool:spinning",
  "ingredient": { "item": "immersive_wool:white_clean_fleece" },
  "input_count": 1,
  "result": { "item": "immersive_wool:white_yarn", "count": 4 },
  "tool": { "tag": "immersive_wool:carding_tools" },
  "profile": "immersive_wool:default_spinning",
  "result_grade_policy": "spinning_grade",
  "max_batch_units": 16
}
```

### 4. `immersive_wool:weaving` (Weaver's Loom)

| Field | Type | Default | Rules |
| --- | --- | --- | --- |
| `tool` | Ingredient | *(required)* | Required tool slot item (built-in: `{"tag": "immersive_wool:weaving_tools"}`). |
| `yield_policy` | String | *(required)* | `"artisan_wool"` (scored session + craftsmanship bonus; rejected unless **every** matched input item is an Immersive Wool `YarnItem`) or `"fixed"` (unscored passive job, never earns a bonus). |
| `profile` | ResourceLocation | `"immersive_wool:default_weaving"` | Weaving profile ID used by `"artisan_wool"`. |
| `duration_ticks` | Int | `120` | `1–72000`; duration of `"fixed"` passive weaving jobs. |

```json
{
  "type": "immersive_wool:weaving",
  "ingredient": { "item": "immersive_wool:white_yarn" },
  "input_count": 4,
  "result": { "item": "minecraft:white_wool", "count": 1 },
  "tool": { "tag": "immersive_wool:weaving_tools" },
  "profile": "immersive_wool:default_weaving",
  "yield_policy": "artisan_wool",
  "max_batch_units": 16
}
```

Fixed-yield example (required if using `recipes.replaceStringToWool = true`):

```json
{
  "type": "immersive_wool:weaving",
  "ingredient": { "item": "minecraft:string" },
  "input_count": 4,
  "result": { "item": "minecraft:white_wool", "count": 1 },
  "tool": { "tag": "immersive_wool:weaving_tools" },
  "yield_policy": "fixed",
  "duration_ticks": 120,
  "max_batch_units": 16
}
```

### 5. `immersive_wool:dyeing` (Wool Wash Tub, Dye mode)

| Field | Type | Default | Bounds & Rules |
| --- | --- | --- | --- |
| `dye` | Ingredient | *(required)* | Dye ingredient (`{"tag": "..."}` or explicit `{"item": "..."}`). Target color is inferred from `result`. |
| `water_mb_per_unit` | Int | *(required)* | `0–4000` mB per unit. |
| `duration_ticks` | Int | *(required)* | `1–72000` ticks per batch (multiplied by `processing.dyeTimeMultiplier`). |
| `units_per_dye` | Int | `8` | `1–64`. Dye cost is `ceil(units / units_per_dye)`. |
| `preserve_grade` | Boolean | `false` | Copies input `YarnData` grade to output (used by yarn dyeing). |

* **Tag ambiguity rule:** If a dye item belongs to two different tagged dyeing recipes with conflicting target colors, that dye is ignored as ambiguous unless a recipe names it explicitly with `"dye": { "item": "..." }`, which always wins.

```json
{
  "type": "immersive_wool:dyeing",
  "ingredient": [
    { "item": "immersive_wool:white_clean_fleece" },
    { "item": "immersive_wool:light_gray_clean_fleece" }
  ],
  "input_count": 1,
  "dye": { "item": "minecraft:lapis_lazuli" },
  "result": { "item": "immersive_wool:blue_clean_fleece", "count": 1 },
  "water_mb_per_unit": 125,
  "duration_ticks": 120,
  "units_per_dye": 8,
  "max_batch_units": 16
}
```

### 6. `immersive_wool:unraveling` (Spinning Wheel, Unravel mode)

Unravelling is passive, unscored, never grants XP or bonus, and never posts API completion events.

| Field | Type | Default | Bounds |
| --- | --- | --- | --- |
| `tool` | Ingredient | *(required)* | Required tool (built-in: `{"tag": "immersive_wool:carding_tools"}`). |
| `duration_ticks` | Int | *(required)* | `1–72000` ticks per batch. |

```json
{
  "type": "immersive_wool:unraveling",
  "ingredient": { "item": "minecraft:cobweb" },
  "input_count": 1,
  "result": { "item": "minecraft:string", "count": 1 },
  "tool": { "tag": "immersive_wool:carding_tools" },
  "duration_ticks": 80,
  "max_batch_units": 16
}
```

---

## Custom definitions (`data/<namespace>/immersive_wool/...`)

### `spinning_profiles`
Path: `data/<namespace>/immersive_wool/spinning_profiles/<name>.json`

All fields are optional and default to `immersive_wool:default_spinning`. **`immersive_wool:default_spinning` must exist.**

| Field | Default | Valid Range | Meaning |
| --- | --- | --- | --- |
| `count_in_ticks` | `40` | `0–200` | Initial count-in ticks before carding (`2 s`). |
| `resume_count_in_ticks` | `30` | `0–200` | Count-in ticks when resuming a sealed session (`1.5 s`). |
| `carding_ticks` | `80` | `1–400` | Held-`CARD` ticks required to finish carding (`4 s`). |
| `spinning_ticks` | `240` | `20–1200` | Total spinning ticks (`12 s`). |
| `teach_ticks` | `20` | `0` to `spinning_ticks - 1` | Unscored leading ticks during spinning (`1 s`). |
| `band_half_width` | `0.16` | `0.01–0.5` | Half-width of the full-credit target band (`0..1` scale). |
| `falloff` | `0.32` | `> 0`, `<= 1.0` | Distance past band edge where credit falls linearly to `0`. |
| `drift_amplitude` | `0.12` | `0` to `0.5 - band_half_width / 2` | Max drift offset of band center from `0.5`. |
| `drift_waypoint_ticks` | `40` | `5–400` | Ticks between smoothstep drift waypoints. |
| `rise_per_tick` | `0.02` | `0.001–0.2` | Tension gained per tick while holding Feed. |
| `fall_per_tick` | `0.016` | `0.001–0.2` | Tension lost per tick while Feed is released. |

```json
{
  "band_half_width": 0.2,
  "drift_amplitude": 0.08,
  "drift_waypoint_ticks": 60
}
```

### `weaving_profiles`
Path: `data/<namespace>/immersive_wool/weaving_profiles/<name>.json`

All fields are optional and default to `immersive_wool:default_weaving`. **`immersive_wool:default_weaving` must exist.**

| Field | Default | Valid Range | Meaning |
| --- | --- | --- | --- |
| `count_in_ticks` | `40` | `0–200` | Initial count-in ticks (`2 s`). |
| `resume_count_in_ticks` | `30` | `0–200` | Resume count-in ticks (`1.5 s`). |
| `rows` | `6` | `1–16` | Number of scored rows. |
| `row_ticks` | `40` | `10–200` | Ticks per row (`2 s`). |
| `finish_ticks` | `40` | `0–200` | Unscored folding finish ticks (`2 s`). |
| `shuttle_open` | `3` | `0` to `row_ticks - 1` | First tick shuttle can be sent. |
| `shuttle_ideal` | `11` | `shuttle_open` to `row_ticks - 1` | Nominal ideal shuttle tick. |
| `shuttle_close` | `20` | `shuttle_ideal` to `row_ticks - 1` | Last tick shuttle can be sent. |
| `pack_open` | `21` | `shuttle_close + 1` to `row_ticks - 1` | First tick row can be packed. |
| `pack_ideal` | `30` | `pack_open` to `row_ticks - 1` | Nominal ideal pack tick. |
| `pack_close` | `38` | `pack_ideal` to `row_ticks - 1` | Last tick row can be packed. |
| `perfect_half_width` | `3` | `0` to `row_ticks / 2` | Ticks either side of ideal for `100%` credit. |
| `ideal_jitter` | `2` | `0` to `row_ticks / 4` | Max random per-row ideal shift from server seed. |

```json
{
  "rows": 4,
  "perfect_half_width": 4,
  "ideal_jitter": 1
}
```

### `fiber_sources`
Path: `data/<namespace>/immersive_wool/fiber_sources/<name>.json`

Defines which mobs' wool drops convert into Raw Fleece. Note: a datapack entry alone adds **no Java shearing hook** — `death_loot` works automatically for any entity also added to `#immersive_wool:fiber_source_candidates`, while shearing non-vanilla mobs requires an adapter mod calling `ImmersiveWoolAPI.convertHarvest`.

| Field | Type | Default | Rules |
| --- | --- | --- | --- |
| `entities` | String[] | *(required)* | `1–64` entity IDs or `#entity_tags`. |
| `priority` | Int | `0` | `-1000..1000`. Higher wins; `#immersive_wool:fiber_source_exclusions` always wins over all sources. |
| `drops` | Map | *(required)* | `1–64` item ID -> vanilla `DyeColor` name (`white` .. `black`). |
| `color_resolver` | String | `"drop_item"` | `"drop_item"` (color from `drops` map) or `"sheep_color"` (uses `Sheep#getColor()`). |
| `result_stage` | String | `"raw"` | Must be `"raw"` in `0.1.1`. |
| `harvest_paths` | String[] | *(required)* | Non-empty list from `"forge_shear"`, `"native_shear"`, `"death_loot"`. |

```json
{
  "entities": ["#example_wool:woolly_mobs"],
  "priority": -10,
  "drops": {
    "minecraft:white_wool": "white",
    "minecraft:brown_wool": "brown"
  },
  "color_resolver": "drop_item",
  "result_stage": "raw",
  "harvest_paths": ["death_loot"]
}
```

### `import_mappings`
Path: `data/<namespace>/immersive_wool/import_mappings/<name>.json`

Defines one-way `1:1` compatibility imports from another mod's wool items into Immersive Wool stages.

| Field | Type | Default | Rules |
| --- | --- | --- | --- |
| `mod` | String | *(required)* | Informational owning mod ID (pair with Forge `"conditions"` `forge:mod_loaded`). |
| `adapter_version` | Int | *(required)* | Must be `1`. |
| `color_policy` | String | *(required)* | `"extra_steps_nbt"` (reads integer `color` tag), `"entry_color"` (uses each entry's explicit `"color"`), or `"none"` (defaults to `white`). |
| `recognized_metadata` | String[] | `[]` | Whitelisted NBT keys allowed on the imported item; any other NBT key causes a safe refusal. |
| `entries` | Object[] | *(required)* | `1–32` entries of `{ "item": "<id>", "stage": "raw|wet|clean", "ratio": 1, "operation": "direct|sorting" }` plus optional `"color": "<dye>"` (required when `"color_policy": "entry_color"`). (`"sorting"` requires `"stage": "raw"`). |

```json
{
  "conditions": [{ "type": "forge:mod_loaded", "modid": "extra_steps" }],
  "mod": "extra_steps",
  "adapter_version": 1,
  "color_policy": "extra_steps_nbt",
  "recognized_metadata": ["color", "fillFactor", "colorList0", "colorList1", "colorList2", "colorCount0", "colorCount1", "colorCount2"],
  "entries": [
    { "item": "extra_steps:raw_wool", "stage": "raw", "ratio": 1, "operation": "direct" },
    { "item": "extra_steps:crumbled_wool", "stage": "raw", "ratio": 1, "operation": "sorting" },
    { "item": "extra_steps:wet_wool", "stage": "wet", "ratio": 1, "operation": "direct" },
    { "item": "extra_steps:fibered_wool", "stage": "clean", "ratio": 1, "operation": "direct" },
    { "item": "extra_steps:brushed_wool", "stage": "clean", "ratio": 1, "operation": "direct" }
  ]
}
```

---

## Tags

Tags act as candidate sets; stations still validate every item via explicit recipes/mappings. Intermediate stages are intentionally **not** added to `minecraft:wool`.

| Tag Type & ID | Default Contents | Purpose |
| --- | --- | --- |
| Item `immersive_wool:raw_fleece` | All 16 `<color>_raw_fleece` items | Groups raw fleece stages |
| Item `immersive_wool:wet_fleece` | All 16 `<color>_wet_fleece` items | Groups wet fleece stages |
| Item `immersive_wool:clean_fleece` | All 16 `<color>_clean_fleece` items | Groups clean fleece stages |
| Item `immersive_wool:yarn` | All 16 `<color>_yarn` items | Groups yarn items |
| Item `immersive_wool:carding_tools` | `immersive_wool:hand_carders` | Tool slot filter on Spinning Wheel |
| Item `immersive_wool:weaving_tools` | `immersive_wool:weavers_shuttle` | Tool slot filter on Weaver's Loom |
| Item `immersive_wool:grants_notes` | `#immersive_wool:raw_fleece` + all 4 stations | First pickup grants Woolworker's Notes |
| Entity `immersive_wool:fiber_source_candidates` | `minecraft:sheep` | Entities inspected by `fleece_from_sources` death-loot modifier |
| Entity `immersive_wool:fiber_source_exclusions` | *(empty)* | Entities whose drops are never converted |
| Block `minecraft:mineable/axe` | All 4 station blocks | Vanilla axe harvesting speed |
| Item `guidetome:guide_books` | `immersive_wool:woolworkers_notes` | Integrates **Woolworker's Notes** with **Guide Tome** when installed |

---

## Resource packs

Textures, blockstates, and models are standard Forge `1.20.1` resources under `assets/immersive_wool/`:
* Material stages share grayscale base textures tinted per color (`layer0`) with untinted overlays (`layer1`).
* Block models (`wash_tub`, `drying_rack`, `spinning_wheel`, `weavers_loom`) are standard blockstate/model JSON files, while GUI art sprites live under `assets/immersive_wool/textures/gui/`.
* Player-facing translations are in `assets/immersive_wool/lang/en_us.json`.

## Economy safety & world migration

* **Loop check:** Immersive Wool intentionally provides no crafting path from vanilla wool or string back into fleece or graded yarn. `/immersivewool report` warns if any loaded datapack recipe creates `immersive_wool:*` materials from `#minecraft:wool`, `#minecraft:wool_carpets`, or `minecraft:string`.
* **Adding to an existing world:** Completely safe. Existing vanilla wool blocks, beds, carpets, and sheep farms keep working; newly sheared or slain sheep drop Raw Fleece (or stay vanilla if `acquisition.mode = COEXIST`).
* **Removing datapacks or updating:** Any station job whose recipe/profile/item becomes missing enters the **`HELD`** state instead of being deleted, and recovers automatically once the datapack returns. Removing the mod itself from a world leaves existing vanilla wool intact and removes Immersive Wool's blocks, items, and stations.
