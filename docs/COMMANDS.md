# Commands

Immersive Wool registers one root command, `/immersivewool`, for diagnostics, inspection, datapack reloading, and opening the client practice screens. No subcommand creates items, advances production, or bypasses crafting/sessions.

## Command summary

| Command | Permission | Who can run | Effect |
| --- | --- | --- | --- |
| `/immersivewool report` | Level `2` (Op) | Operators & console | Prints harvest ownership, effective server settings, loaded data generation, recipe coverage/problems, Extra Steps status, and reverse-loop warnings. |
| `/immersivewool sources` | Level `2` (Op) | Operators & console | Lists every loaded `fiber_sources` definition, its priority/resolver, per-entity hook status, and any registered `SourceAdapterDeclaration`s. |
| `/immersivewool sessions` | Level `2` (Op) | Operators & console | Lists active spinning/weaving sessions (up to 32 shown) with session ID, controller name, coordinates, dimension, step, and pause/count-in state. |
| `/immersivewool reload` | Level `2` (Op) | Operators & console | Reloads Minecraft's pack repository and triggers a server resource/datapack reload (including Immersive Wool recipes and data definitions). |
| `/immersivewool inspect` | Level `0` (All) | Players only | Inspects the station you are looking at (within 6 blocks) or the item in your main hand. Operators see extra ledger internals (`id`, `recipe`, `generation`, `reserved`, `tool`, `wear`, `water`, `starter`/`finisher`). |
| `/immersivewool practice spinning` | Level `0` (All) | Players only | Opens the zero-cost **Carding and spinning** practice screen on your client. |
| `/immersivewool practice weaving` | Level `0` (All) | Players only | Opens the zero-cost **Weave and pack** practice screen on your client. |

## Subcommand details

### `/immersivewool report`
* **Permission:** Operator level `2` (`s.hasPermission(2)`).
* **Output includes:**
  * Resolved harvest owner status (`ACTIVE`, `COEXIST`, `EXTERNAL`, `DELEGATED`, or `CONFLICT`) and explanation.
  * Configured `acquisition.mode` and `compat.harvestOwner`.
  * Status of `recipes.replaceStringToWool` (`vanilla recipe active` vs `vanilla recipe routed through string weaving` vs missing replacement warning).
  * Effective `washTimeMultiplier`, `dryTimeMultiplier`, `dyeTimeMultiplier`, `activeBatchUnits`, `maxBonusPercent`, `maxAssistPermille`, `passiveProcessing`, `unraveling`, and `experience`.
  * Current `WoolData` generation number and counts of loaded `spinning_profiles`, `weaving_profiles`, `fiber_sources`, and `import_mappings` (plus up to 8 data problems).
  * Indexed recipe count, rejected/conflicting recipe count (up to 8 shown), and per-color chain coverage across all 16 vanilla colors.
  * Extra Steps detection status, `skipWoolProcess` config reading, import status, palette collision checks, and any detected reverse crafting loops (recipes turning vanilla wool, carpets, or string back into Immersive Wool fleece or yarn).

### `/immersivewool sources`
* **Permission:** Operator level `2`.
* **Output includes:** Every loaded `fiber_sources` entry (`id`, `priority`, drop count, `color_resolver`), followed by each explicit entity ID and harvest path status:
  * `implemented and tested (Sheep hooks)` — `minecraft:sheep` on `forge_shear` / `native_shear`
  * `implemented (loot modifier)` — entities inside `#immersive_wool:fiber_source_candidates` on `death_loot`
  * `implemented and tested (dragnlivestock adapter)` — `dragnlivestock` entities (`o_sheep`, `o_llama`, `o_goat`, `farm_goat`) via the built-in `dragnlivestock` `SourceAdapterDeclaration` (`4.x`, `native_shear` + `death_loot`)
  * `mapping defined; no hook for this entity (needs an adapter)` — non-sheep entities on shear paths without a registered Java adapter
  * `excluded` — entities listed in `#immersive_wool:fiber_source_exclusions`
  * Any `SourceAdapterDeclaration` entries registered through `ImmersiveWoolAPI.registerSourceAdapter(...)` (such as `adapter dragnlivestock: 4.x, paths [...], tested`).

### `/immersivewool sessions`
* **Permission:** Operator level `2`.
* **Return value:** Number of currently active sessions (`SessionManager.sessions().size()`).
* **Output includes:** Up to 32 active sessions showing `#<id> <controllerName> at <x, y, z> in <dimension>, step <step>` plus `(paused)` or `(count-in)` flags.

### `/immersivewool reload`
* **Permission:** Operator level `2`.
* **Effect:** Reloads the server's `PackRepository` and calls `MinecraftServer#reloadResources`, updating both Minecraft recipes and Immersive Wool's `WoolDataLoader` generation atomically (sealing any active sessions during the swap and re-syncing settings and data to connected clients).

### `/immersivewool inspect`
* **Permission:** Level `0` (all players; must be executed by a player entity, not server console).
* **Behavior:**
  1. Raycasts up to `6` blocks along your look vector. If looking at a station (`WashTubBlockEntity`, `DryingRackBlockEntity`, `SpinningWheelBlockEntity`, or `WeaversLoomBlockEntity`), prints its mode/tank/rate, active/sealed/held job status, or current blocker notice.
  2. Otherwise inspects your **main-hand item**: stage & color (if an Immersive Wool material), yarn grade (including newer-version unsupported grades), import mapping resolution & RGB hex preview (covering both **Extra Steps** materials and **DragN's Livestock Overhaul** `dragnlivestock:<color>_wool_staple` wool staples), or serialized ledger summary (for `Unfinished Textile Batch`).
  3. Players with permission level `2` also see internal ledger metadata (`id`, `recipe`, `generation`, `reserved`, `tool`, `wear`, `water`, `starter`, `finisher`).

### `/immersivewool practice <spinning|weaving>`
* **Permission:** Level `0` (all players; must be executed by a player entity).
* **Effect:** Sends `OpenScreenPacket` to open `PracticeScreen` for `spinning` or `weaving`. Runs locally using your current client controls and the server's approved assistance cap; produces no items, events, or advancements.
