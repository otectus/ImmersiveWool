# Compatibility

Immersive Wool modifies no vanilla block or recipe by default (unless `recipes.replaceStringToWool = true`), keeps finished output as ordinary vanilla wool, and includes explicit ownership rules so it never fights another wool-processing mod over sheep drops.

Status labels below follow what is verified in this repository:
* **Tested** — verified directly by automated JUnit/GameTest/client smoke runs against the listed version.
* **Experimental** — implemented from source inspection without a runnable verified build in tests.
* **Untested** — expected to work via standard Forge capabilities/events, with no dedicated compat test run recorded.
* **Unsupported** — deliberately left untouched or unmapped out of the box.

## Harvest ownership (`acquisition.mode` and `compat.harvestOwner`)

Three paths convert supported sheep drops into Raw Fleece: Forge shearing (`IForgeShearable#onSheared` via `SheepMixin`), native/dispenser shearing (`Sheep#shear` via `SheepMixin`), and sheep death drops (`FleeceLootModifier`). Ownership is resolved cleanly without event-priority contests or cancelled interactions:

| `acquisition.mode` | `compat.harvestOwner` | Extra Steps present? | Outcome (`HarvestOwnership.Status`) |
| --- | --- | --- | --- |
| `REPLACE_SUPPORTED` | `AUTO` | No | **`ACTIVE`** — Immersive Wool converts sheep harvests to Raw Fleece (**tested**). |
| `REPLACE_SUPPORTED` | `AUTO` | Yes | **`DELEGATED`** — Defers sheep drops to Extra Steps even if Extra Steps' wool processing is disabled (**experimental**). |
| `REPLACE_SUPPORTED` | `IMMERSIVE_WOOL` | No | **`ACTIVE`** — Immersive Wool converts sheep harvests (**tested**). |
| `REPLACE_SUPPORTED` | `IMMERSIVE_WOOL` | Yes (`skipWoolProcess = true`) | **`ACTIVE`** — Immersive Wool reads Extra Steps' loaded `COMMON` config (`Processing_Chains.skipWoolProcess`) and claims sheep drops safely (**experimental**). |
| `REPLACE_SUPPORTED` | `IMMERSIVE_WOOL` | Yes (`skipWoolProcess` false/unreadable) | **`CONFLICT`** — Stays inactive with a warning notice in `/immersivewool report` so neither mod double-processes or breaks drops (**experimental**). |
| `REPLACE_SUPPORTED` | `EXTERNAL` | Any | **`EXTERNAL`** — Never converts sheep drops. |
| `COEXIST` | Any | Any | **`COEXIST`** — Never converts sheep drops; the workshop still processes existing fleece, imports, dyeing, string weaving, and unravelling (**tested**). |

> **Notes:** No path ever produces both fleece and wool from one harvest, mutates another mod's config file, or cancels another mod's shearing event. Check live resolution any time with `/immersivewool report`.

## Compatibility matrix

| Mod / Area | Status | Details |
| --- | --- | --- |
| **Vanilla sheep** (shears, dispensers, death loot) | **Tested** | Preserves wool count, color, mutton, and NBT-tagged stacks; leaves baby sheep and already-sheared sheep untouched. |
| **Vanilla wool, carpets, beds, banners, vanilla Loom** | **Tested** | Outputs ordinary `minecraft:<color>_wool` with zero NBT. Vanilla Loom and banner/carpet recipes remain untouched. |
| **JEI** (`15.20.0.135`) | **Tested** | Displays all 6 station recipe categories, catalysts, live multiplier/bonus limits, and info pages. `[+]` recipe transfer is intentionally omitted. |
| **Jade** (`11.13.3`) | **Tested** (dev client with JEI) | Shows Wash Tub mode/tank, Drying Rack rate/lanes/rain pause, Wheel/Loom job status, active player name, and blockers. |
| **Extra Steps** (inspected snapshot `42c555e`) | **Experimental** | Ownership delegation/takeover and one-way material imports (details below). No verified 1.20.1 jar was available at test time. |
| **Immersive Tanning / Brewing / Smithing / Enchanting / Jewelry** | **Untested** | Fully independent; no shared registries or dependencies. Immersive Wool's death-loot modifier only replaces wool stacks, so hides/other mod drops survive untouched. |
| **Modded sheep / livestock mods** | **Tested** (`dragnlivestock` 4.0) / **Unsupported** (others) | **DragN's Livestock Overhaul** (`o_sheep`, `o_llama`, `o_goat`, `farm_goat`) is hooked optionally via `ImmersiveWoolMixinPlugin` (`DragnLivestockAdapter`) and conditional `fiber_sources` / `import_mappings` (`dragnlivestock:<color>_wool_staple` 1:1 into Raw Fleece). Other livestock mods pass drops through unchanged out of the box unless given datapack definitions or an API adapter calling `ImmersiveWoolAPI.convertHarvest`. |
| **Guide Tome** (`guidetome`) | **Tested** | Ships `#guidetome:guide_books` containing `immersive_wool:woolworkers_notes` so the manual files cleanly when Guide Tome is present. |
| **Hoppers, pipes, and Create contraptions** | **Tested** (hoppers) / **Untested** (Create) | Exposes standard sided `IItemHandler` and `IFluidHandler` capabilities (`UP`/`Sides`/`DOWN`); simulated calls are side-effect-free. Create deployer shearing behavior has not been tested. |
| **World protection / claims mods** | **Untested** | Direct washing checks `ServerLevel#mayInteract` and `Player#mayUseItemAt` through normal item-use events; stations use standard block interaction. |
| **Performance mods** | **Untested** | Uses no global `Ingredient`, `ItemStack`, loot table, or `RecipeManager` replacement. Empty station tickers return immediately. |
| **Progression / skill / quest mods** | **Untested** | Integrate cleanly via `WoolSpunEvent`, `TextileWovenEvent`, `IWoolRecipeGate`, and `IWoolAssistProvider` in [Java API](API.md). |

## Extra Steps imports (experimental)

When `compat.extraStepsImports = true` and `extra_steps` is loaded, Immersive Wool enables `data/immersive_wool/immersive_wool/import_mappings/extra_steps.json` (`1:1`, one-way, never creates fleece from finished wool, never earns higher yield than own materials):

| Extra Steps item | Mapped stage | Where to insert | Notes |
| --- | --- | --- | --- |
| `extra_steps:raw_wool` | Raw Fleece | Wool Wash Tub (Wash mode) | Washes directly into Wet Fleece. |
| `extra_steps:crumbled_wool` | Raw Fleece *(Sort first)* | Spinning Wheel (**Sort** mode) | `2 s` passive job with Hand Carders -> Raw Fleece (`1:1`). |
| `extra_steps:wet_wool` | Wet Fleece | Fleece Drying Rack | Starts drying from `0%`. |
| `extra_steps:fibered_wool`, `extra_steps:brushed_wool` | Clean Fleece | Spinning Wheel (Spin mode) | Spins directly into Wool Yarn. |
| `extra_steps:colorable_wool` | *(Not imported)* | — | Finished external wool; never turned back into fleece. |

### External color & metadata validation

* **Recognized NBT keys:** Only `color`, `fillFactor`, `colorList0`, `colorList1`, `colorList2`, `colorCount0`, `colorCount1`, `colorCount2`. Any other NBT key refuses the import without consuming items.
* **Color resolution:** Missing `color` defaults to `white` (`0xFFFFFF`). Exact vanilla firework RGB values and Extra Steps' `GenericColors` palette resolve automatically. Any custom RGB color is refused unless `compat.allowApproximateExternalColors = true`, in which case it shows an approximate-color warning and requires a manual player **Start** (never Auto-start or unattended rack insertion).

## Multiplayer and client/server behavior

* **Both sides required:** Install Immersive Wool on both clients and servers (`ModNetwork.VERSION = "3"`).
* **Authoritative server:** Clients send held-key intents (`SessionInputPacket`) and control actions (`SessionControlPacket`) only; the server runs the authoritative simulation at 20 Hz with an adaptive `3–6` tick playout buffer (`2 + ceil((latency + 49) / 50)`), preventing cheating or client-side desyncs from costing items.
* **Shared workshops:** One player controls an active station session at a time, while other players see who is in use. Any nearby player can **Resume** a `SEALED` session (starter and finisher are tracked separately).
* **Synced data & settings:** `EffectiveSettings` and `WoolData` (profiles, fiber sources, import mappings) sync automatically on join, `/reload`, and server config reloads.
