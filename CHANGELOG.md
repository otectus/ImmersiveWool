# Changelog

## 0.1.2 - 2026-12-20

Minecraft 1.20.1, Forge 47 (tested on 47.4.23), Java 17. Network protocol `3`.

### Fixed
- **Station model Z-fighting (`drying_rack`, `weavers_loom`, `spinning_wheel`, `spinning_wheel_inventory`):** Seated Drying Rack and Weaver's Loom vertical uprights cleanly on top of their base feet (`y = 1.5` and `y = 1`, removing buried bottom faces) and extended Spinning Wheel axle caps (`z = 9.95..13.05`) clear of the stanchion faces to eliminate flickering under Embeddium/Oculus.
- **Multi-input station recipe compatibility (`TextileRecipe#getIngredients`):** `TextileRecipe#getIngredients()` now returns `inputCount` copies of its ingredient instead of a single entry, fixing a 4× input undercount (e.g. 1 yarn → 1 wool instead of 4 → 1) in external recipe consumers such as Townstead village workstation automation (`immersive_wool:weaving`).

### Added
- **Workstation & recipe interop helpers:** Exposed `TextileRecipe#getIngredientCount()` and `getTool()` aliases on `WeavingRecipe`, `SpinningRecipe`, and `UnravelingRecipe` for reflection-based recipe readers, and shipped `#immersive_wool:workstations` and `#immersive_wool:shepherd_workstations` block tags (`ModTags.WORKSTATIONS`, `ModTags.SHEPHERD_WORKSTATIONS`).

## 0.1.1 - 2026-12-12

Minecraft 1.20.1, Forge 47 (tested on 47.4.23), Java 17. Network protocol `3` (`ImportMapping` per-entry color support).

### Added
- **Guide Tome recognition:** Added `data/guidetome/tags/items/guide_books.json` tagging `immersive_wool:woolworkers_notes` so Guide Tome absorbs and files Woolworker's Notes natively when Guide Tome is installed.
- **DragN's Livestock Overhaul optional compatibility (`dragnlivestock`):**
  - Gated `@Pseudo` harvest mixins (`OSheepMixin`, `OLlamaMixin`, `OGoatMixin`, `FarmGoatMixin`) via `ImmersiveWoolMixinPlugin`, delegating through `DragnLivestockAdapter` and `HarvestConversion` so DragN's woolly animals (`o_sheep`, `o_llama`, `o_goat`, `farm_goat`) yield color-matched Raw Fleece on shearing and death loot when `HarvestOwnership` is `ACTIVE` (passing through untouched in `COEXIST`/`EXTERNAL` modes).
  - Added conditional `data/immersive_wool/immersive_wool/fiber_sources/dragnlivestock.json` (covering all 16 `dragnlivestock:<color>_wool_staple` and `minecraft:<color>_wool` drops) and conditional `import_mappings/dragnlivestock.json` allowing all 16 wool staples to be washed 1:1 into same-color Wet Fleece.
  - Added `"entry_color"` policy support in `ImportMapping`, `WoolDataReader`, and `ImportResolver` alongside color-matched non-vanilla-Sheep shear particle bursts in `HarvestConversion`.
- Added unit tests (`DragnLivestockCompatTest`) for `entry_color` parsing/packet roundtrip, compat mixin gating, and shipped data contracts.

## 0.1.0 - first release

Minecraft 1.20.1, Forge 47 (tested on 47.4.23), Java 17.

### Materials and acquisition
- 64 colour-specific materials: Raw Fleece, Wet Fleece, Clean Fleece and Wool Yarn in all 16 vanilla colours.
- Supported sheep drop same-colour Raw Fleece instead of wool, preserving count, on all three paths: Forge shears
  (`IForgeShearable#onSheared`), the native/dispenser path (`Sheep#shear`) and death loot (a narrowly conditioned
  global loot modifier). Babies, sheared sheep and unrelated drops are untouched.
- Ownership settings `acquisition.mode` (REPLACE_SUPPORTED / COEXIST) and `compat.harvestOwner` (AUTO /
  IMMERSIVE_WOOL / EXTERNAL); AUTO delegates to Extra Steps when it is installed.
- Direct washing: use Raw Fleece on a water source block (one per use, sneak for up to four).

### Stations and tools
- Wool Wash Tub: 4,000 mB tank, Wash and Dye modes, batches of up to 16 units, buckets and fluid pipes, optional
  Auto-start.
- Fleece Drying Rack: four independent lanes of up to 16, environment-aware rate (shelter, sun, cold, rain pause),
  integer work accumulation, partial-lane bundling.
- Spinning Wheel: scored carding-and-spinning session (18 s), unscored Unravel mode, Sort mode for verified imports.
- Weaver's Loom: scored weave-and-pack session (16 s) with the bounded craftsmanship bonus, Mix grades option,
  unscored fixed-yield string weaving.
- Hand Carders and Weaver's Shuttle: 192 durability, wear of one point per four units applied after output is
  committed; Unbreaking and Mending work normally.
- Woolworker's Notes guide and the Unfinished Textile Batch recovery item.

### Craftsmanship
- Yarn grades Crude / Standard / Fine / Masterwork stored as one small compound; exact scores stay in the result
  panel and a local history.
- Weaving bonus `floor(N x max(0, Q - 50) / 200)` with integer arithmetic; splitting batches never helps.

### Sessions and safety
- Server-authoritative sessions at a fixed 20 Hz step with a 3-6 tick playout buffer, client prediction and
  reconciliation, bounded and validated input frames.
- Job ledgers own every reserved stack; sealing on every interruption, resume without rerolls, exact cancellation
  before scored work, once-only completion, held recovery for unknown data, one recovery item per job on removal.

### Workshop extras
- Batch dyeing, yarn to string, lossy unravelling, optional routing of the vanilla string-to-wool recipe.
- Hopper/pipe faces, comparator output (fullness or job state).
- JEI categories and information pages; Jade overlays.
- Datapack recipe types `washing`, `drying`, `spinning`, `weaving`, `dyeing`, `unraveling`; datapack spinning and
  weaving profiles, fiber sources and import mappings; an example datapack.
- `/immersivewool report | inspect | sources | sessions | reload | practice`.
- API: `ImmersiveWoolAPI`, `WoolSpunEvent`, `TextileWovenEvent`, recipe gates, assistance providers, source adapter
  declarations.
- Accessibility: rebindable keys, hold or toggle, single-action weaving, mouse equivalents, requested assistance and
  relaxed mode (server-capped), high contrast, marker size, reduced motion, sound sliders, practice.
- Original textures, models and sounds with in-repo generators.

### Visual and usability polish
- Shared warm wood/linen station panels, distinct output slots, ingredient/tool hints, visible blockers and full cost
  tooltips. Results remain until the next action, with a Next batch button and no reading deadline.
- Scrollable Notes with mouse, Page Up/Down and Home/End, and layouts sized for Minecraft's minimum scaled canvas.
- Textured fleece, drying transitions, growing yarn bobbins and woven cloth; progress-driven moving parts and
  clearer wooden station models, including a visible spinning-wheel rim in inventory.
- Hold/toggle and one-key prompts follow the selected controls. Mouse-control settings also apply in practice.
  Session volume covers carding/spinning as well as shuttle/packing cues.

### Follow-up visual craft pass

- Replaced the stationary in-world wheel rim with a complete rotating rim/spoke/hub assembly, visible twine marker,
  crank, connecting rod and treadle. Rotation accelerates/decelerates continuously from synchronized work state;
  stale active progress coasts to a stop, and reduced motion suppresses decorative rotation.
- Preserved the inventory wheel with a separate baked item model. Added bounded interpolation to tub and loom motion.
- Added original pixel-art GUI panels, wood controls, woven backgrounds, recessed slots, output frames, water vessel,
  timing targets/needles, progress fills and status icons, with dedicated high-contrast framing.
- Replaced GUI line-drawn mechanisms with textured rotating wheels, filling bobbins, layered fleece/carders,
  warp/weft cloth, moving shuttles/beaters and the final folded cloth. Session timing and all gameplay remain unchanged.
- Extended the scripted client with timed motion captures, in-world active-wheel frames, reduced-motion comparisons,
  a mid-bobbin capture, and final-fold evidence. Added regression tests for bounded mechanical animation.

### Hands-on workshop overhaul (0.1.0)
- **Station Focus & Camera Modes:** Right-click any workstation with an empty hand (or compatible item) to step smoothly
  into world-space focus (`Cinematic`, `Reduced Motion`, or `Stationary` fallback; tight-space compact/player fallback
  never hides walls or extends reach). `Sneak + empty hand` opens the classic accessible container menu.
- **Physical Carding & Momentum Spinning:** Card 3×4 fleece clumps in broad strokes on the bench pad, roll the rolag
  onto the distaff, catch the leader, push the rim (momentum keeps the wheel turning), and draft yarn through space.
  Excess feed creates a visible slack bow; overdrawing strains and slips an end that can be rejoined cleanly; quality
  integrates length-weighted over actual wound fiber independent of frame rate.
- **Pattern Book & Weaver's Loom:** Open the mounted Pattern Book on the loom to choose recipes, remember the last
  pattern/structure (`Tabby`, `Twill`, `Herringbone`), seat yarn spools, sweep the warp taut, open the shed (auto-linked
  on Tabby; deliberate on Twill/Herringbone), pass the shuttle across with recoverable short-pass gaps, swap accent
  shuttles, pull the beater bar, optionally Repeat plain rows, and roll cloth off the beam.
- **Wash Tub & Drying Rack:** Rim dye cup previews color and cost before dunking or committing; dunk/press darkens and
  clumps wool before lifting onto the drain rim. Drying Rack supports direct 4-rail hanging with dripping wet bundles
  easing passively while working elsewhere.
- **Shearing & Multiplayer Visibility:** Sheep shearing spawns color-matched falling wool tufts alongside vanilla sheep
  drops without locking the camera. Nearby observers see working player hands, rim spin, sliding shuttles, growing cloth,
  and lifted wool live (protocol `VERSION = "2"`; legacy v1 in-progress batches auto-migrate cleanly).
- **Audio & Accessibility:** Added 6 procedural sounds (`carder_rasp`, seamless `wheel_loop`, `cloth_fold`, `book_page`,
  `water_drip`, `shear_snip`) with subtitles, full `FocusKeys` bindings, Hints-Off physical readability, and `Hands &
  Tools` / `Tools Only` visibility controls.
