# FAQ and Troubleshooting

## Gameplay questions

### Why do sheep still drop vanilla wool instead of Raw Fleece?
Check two server config settings in `<world>/serverconfig/immersive_wool-server.toml` (or run `/immersivewool report` as an operator):
1. **`acquisition.mode`:** If set to `COEXIST`, Immersive Wool intentionally leaves all sheep drops untouched so you can use existing wool, imports, dyeing, string weaving, and unravelling alongside vanilla sheep. Set it to `REPLACE_SUPPORTED` to drop Raw Fleece.
2. **`compat.harvestOwner`:** With `AUTO` (default), if **Extra Steps** is installed, Immersive Wool delegates sheep conversion to Extra Steps. If `compat.harvestOwner` is `EXTERNAL`, conversion is off. To let Immersive Wool convert sheep while Extra Steps is installed, set `Processing_Chains.skipWoolProcess = true` in Extra Steps' config and `compat.harvestOwner = IMMERSIVE_WOOL` in Immersive Wool's config.

See [Compatibility](COMPATIBILITY.md) for the full ownership table.

### Do modded sheep (Genetic Animals, Livestock Overhaul, etc.) drop Raw Fleece?
**DragN's Livestock Overhaul (`dragnlivestock` 4.x)** has built-in support out of the box via `OSheepMixin`, `OLlamaMixin`, `OGoatMixin`, `FarmGoatMixin`, `DragnLivestockAdapter`, `fiber_sources/dragnlivestock.json` (covering `dragnlivestock:o_sheep`, `o_llama`, `o_goat`, and `farm_goat` across `native_shear` and `death_loot`), and `import_mappings/dragnlivestock.json` (`entry_color` importing `dragnlivestock:<color>_wool_staple` 1:1 into Raw Fleece). Other modded wool-bearing mobs (such as Genetic Animals) pass drops through untouched unless given a datapack `fiber_sources` definition (plus `#immersive_wool:fiber_source_candidates` for death loot, or a Java adapter calling `ImmersiveWoolAPI.convertHarvest` for custom shearing). Run `/immersivewool sources` to inspect every configured source and its hook status.

### Why didn't my small batch earn any bonus wool?
Bonus wool uses integer rounding: `floor(N × maxBonusPercent × max(0, Q - 50) / 5000)`. At the default `25%` cap and a perfect Craftsmanship score (`Q = 100`), that equals `floor(N / 4)`:
* Weaving `1–3` wool blocks (`4–12` yarn) can yield at most `+0` whole bonus blocks (`floor(3 / 4) = 0`), which is why the loom preview shows *"Too small for a whole bonus block"*.
* Weaving `4+` wool blocks (`16+` yarn) at `Q = 100` earns `+1` bonus wool per `4` base blocks (`+4` extra on a full `64`-yarn batch).

### Can I recover wool from yarn or old vanilla wool?
* **Wool Yarn -> String:** Craft `1` yarn of any color/grade into `1` string (shapeless crafting; loses color and grade).
* **Vanilla Wool / Carpet -> String:** Use the Spinning Wheel in **Unravel** mode (`1` wool -> `2` string; `3` matching carpets -> `1` string).
* **No reverse exploit:** There is deliberately no recipe turning vanilla wool or string back into fleece or graded yarn.

### Why did my Drying Rack stop drying?
Check the environment line at the top of the Drying Rack screen (or look at it with Jade):
* **Rain or snow reaching an exposed rack** sets the drying rate to `x0.00` (**Paused**). No drying progress is lost — place any solid block or roof directly above the rack to block precipitation and resume immediately at `x1.00` (or `x0.75` in cold biomes).
* **Cold biomes** dry slower (`x0.75` sheltered/night, `x1.00` exposed in daytime sun).
* **Unloaded chunks:** Chunks must be loaded for drying ticks to count; offline/unloaded time does not advance drying.

## Station notices and errors

### `"Carries extra data this station can't keep. Nothing was used."`
Stations refuse input items (or dyes) that carry unexpected NBT tags such as anvil custom names, lore, or unrelated mod data — except Immersive Wool's own `immersive_wool` grade tag on yarn (or recognized keys in an Extra Steps import mapping). Rename or strip extra NBT before inserting.

### `"Held safely: something it needs is missing."` (`HELD` state)
A saved job inside a station or **Unfinished Textile Batch** references a recipe, profile, item ID, or newer yarn grade/schema that is currently missing or unrecognized (for example, if a datapack or mod was temporarily removed). Immersive Wool preserves the raw ledger verbatim so nothing is deleted. Restore the missing datapack/mod and press **Recover** in the station screen (or run `/immersivewool inspect` while looking at the station to see `heldReason`).

### `"This yarn's grade comes from a newer version."`
Yarn carrying a `schema > 1` or an unrecognized `grade` string is kept safely untouched and refused by stations rather than silently downgraded to `Standard`.

### `"Not enough durability: X left, enough for Y units."`
Tool wear is `ceil(units / 4)`. Stations check before Start that your **Hand Carders** or **Weaver's Shuttle** have enough remaining durability for the whole batch. Either lower the batch size in the input slot, repair the tool with `#minecraft:planks` at an anvil, or swap in a fresh tool.

### `"Other colours or grades stay in the loom"`
By default (`Mix grades: Off`), the Weaver's Loom only pulls yarn matching the **first** non-empty slot's color and grade. Turn on **Mix grades: On** to combine multiple yarn grades of the same color. Different colors can never be combined in a single loom batch.

### Why doesn't JEI have a `[+]` recipe transfer button on stations?
JEI recipe transfer is intentionally omitted because automated transfers cannot respect yarn grades, tool durability checks, water tank costs, or active job reservations. Right-click a station while holding a valid input/tool for quick insertion, or feed via hoppers/pipes.

### I broke a station mid-job! Did I lose my fleece or yarn?
No. Breaking (or replacing/exploding) a station drops its public inventory slots plus one fire-resistant **Unfinished Textile Batch** (`immersive_wool:unfinished_textile_batch`) for every in-progress, sealed, held, or ready job. Right-click an **idle** station of the same type (or an empty lane on a Drying Rack) with that item to put the job straight back in at its exact progress.

## Controls and multiplayer

### Why did my session say `"Batch saved"` mid-spin or mid-weave?
Sessions seal safely whenever:
* You press `Esc` or close the station screen.
* You walk more than `8` blocks away, change dimensions, die, or disconnect.
* The chunk unloads, the server stops, or an operator reloads datapacks (`/reload` or `/immersivewool reload`).
Open the station and click **Resume** to continue from the exact step and score after a `1.5 s` count-in.

### Can another player finish my sealed session?
Yes. If you seal a batch (or hand someone an Unfinished Textile Batch), any nearby player can click **Resume** to finish it. The station notes `"Shared batch: started by someone else."` and records both starter and finisher separately. Only one player can control a station at a time; other players opening it while active see an observation view.

## Bug report checklist

Before reporting an issue, gather these details so it can be diagnosed quickly:

1. Minecraft version (`1.20.1`), Forge version, and Immersive Wool version (from `mods.toml` / jar filename).
2. Installed companion mods (especially JEI, Jade, Extra Steps, or custom datapacks).
3. Output of `/immersivewool report` (and `/immersivewool sources` or `/immersivewool inspect` while looking at the affected station/item).
4. Relevant lines from `logs/latest.log` or `logs/debug.log` (set `debug.verbose = true` in `immersive_wool-server.toml` if investigating session lifecycle or datapack reload generations).
5. Your world's `serverconfig/immersive_wool-server.toml` and client `config/immersive_wool-client.toml` if settings were changed.
