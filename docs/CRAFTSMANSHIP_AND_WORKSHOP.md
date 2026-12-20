# Craftsmanship, Workshop Extras, and Automation

Immersive Wool guarantees your base output on every completed batch: poor spinning or weaving never destroys fleece or yarn. Skillful work adds up to **25% extra vanilla wool** at the Weaver's Loom, while bulk dyeing, unravelling, batch recovery, and hopper automation round out the workshop.

## Yarn grades

When you finish a **Carding and spinning** session at the Spinning Wheel, your score (`0–100`) stamps a **Yarn Grade** onto the resulting Wool Yarn stack:

| Yarn Grade | Spinning Score | Representative Score (`gradeScore`) | Tooltip Color |
| --- | --- | --- | --- |
| **Crude** | `0–34` | `20` | Gray |
| **Standard** | `35–69` | `50` | White |
| **Fine** | `70–89` | `80` | Aqua |
| **Masterwork** | `90–100` | `100` | Gold |

* Only the grade name (`crude`, `standard`, `fine`, `masterwork`) is written to the item's `immersive_wool` NBT compound; exact spinning scores are shown on the result screen and saved to your local client history (`config/immersive_wool-history.json`, last 16 sessions).
* A yarn stack with no `immersive_wool` tag is treated as **Standard** (`50`).
* Stacks carrying an unknown grade or newer schema version are never downgraded — stations hold them safely without consuming them.

## Craftsmanship (`Q`) and the bonus wool formula

At the Weaver's Loom, your **Yarn Grade (`1/3` weight)** and your **Weaving Score `W` (`2/3` weight)** combine into an integer **Craftsmanship score `Q`** (`0–100`), calculated without floating-point rounding:

```text
Q         = floor((sum(yarnCount × gradeScore) + 2 × W × totalYarn) / (3 × totalYarn))
bonusWool = floor(N × maxBonusPercent × max(0, Q - 50) / 5000)
```

With the default `craftsmanship.maxBonusPercent = 25`, the bonus simplifies to:

```text
bonusWool = floor(N × max(0, Q - 50) / 200)
```

Where `N` is the guaranteed base wool blocks (`totalYarn / 4`).

### Bonus examples (full 64-yarn batch -> `N = 16` base wool)

| Craftsmanship (`Q`) | Guaranteed Wool | Bonus Wool (`25%` cap) | Total Output |
| --- | --- | --- | --- |
| `0–50` | `16` | `+0` | `16` |
| `60` | `16` | `+0` (`16 × 10 / 200 = 0.8 -> 0`) | `16` |
| `70` | `16` | `+1` | `17` |
| `85` | `16` | `+2` | `18` |
| `100` | `16` | `+4` (`+25%`) | `20` |

### Key takeaways

* **Batch size matters for rounding:** At `Q = 100` (`25%` bonus), every `4` base wool blocks (`16` yarn = `4` fleece) adds `+1` bonus wool. A small batch of `3` fleece (`N = 3`) cannot reach a full bonus block (`floor(3 × 50 / 200) = 0`), whereas a batch of `4`, `8`, `12`, or `16` fleece yields `+1`, `+2`, `+3`, or `+4` extra blocks at `Q = 100`. Splitting a batch never increases your bonus.
* **Mixing grades:** By default (`Mix grades: Off`), the Weaver's Loom weaves only one color and one grade per job (other stacks stay untouched in the slots). Toggle **Mix grades: On** to combine multiple grades of the same color; the loom computes the exact count-weighted average across all reserved yarn without premature rounding.
* **No NBT on output:** Finished wool is pure, ordinary vanilla wool (`minecraft:<color>_wool`) with zero custom NBT, so it stacks freely with any other vanilla wool.

## Bulk dyeing

Switch the **Wool Wash Tub** to **Dye** mode (while idle) to recolor textiles in bulk:

| Input material | Unit size | Water per unit | Dye per 8 units | Time per batch | Notes |
| --- | --- | --- | --- | --- | --- |
| **Clean Fleece** | `1` fleece | `125 mB` | `1` dye (`ceil(units / 8)`) | `6 s` (`120` ticks) | Raw and Wet fleece cannot be dyed; wash & dry first. |
| **Wool Yarn** | `4` yarn | `125 mB` | `1` dye (`ceil(units / 8)`) | `6 s` (`120` ticks) | **Preserves Yarn Grade** (`preserve_grade: true`). |
| **Vanilla Wool** | `1` block | `125 mB` | `1` dye (`ceil(units / 8)`) | `6 s` (`120` ticks) | Bulk-dyes up to `16` blocks using `1–2` dye. |

* Recoloring a material to its **own current color** is refused before spending water or dye.
* Standard vanilla crafting-table wool dyeing still works as usual.

## String and unravelling

* **Yarn to String:** Craft `1` Wool Yarn of any color in any crafting grid into `1` `minecraft:string` (shapeless; color and grade are discarded).
* **Unravelling (Spinning Wheel -> Unravel mode):** Insert **Hand Carders** and choose Unravel mode (`6 s` / `120` ticks, wear `ceil(units / 4)`):
  * `1` Vanilla Wool (any color) -> `2` `minecraft:string`
  * `3` matching Vanilla Carpets -> `1` `minecraft:string`
  * Unravelling is deliberately lossy (no score, no XP, no bonus, no completion API event). It supports **Auto: On** when `automation.unraveling = true`.
* **String to White Wool:** `4` `minecraft:string` weaves into `1` `minecraft:white_wool` at the Weaver's Loom (`6 s`, passive, fixed yield, never earns a bonus). By default, the vanilla `2×2` string-to-wool recipe also remains enabled unless `recipes.replaceStringToWool = true`.

## Session safety, sealing, and batch recovery

Immersive Wool protects all materials inside a server-side job ledger so neither server restarts nor disconnects lose work:

1. **Exact Cancel before scored work:** At the Spinning Wheel (during count-in or the entire **Carding** phase) or Weaver's Loom (during count-in), pressing **Cancel** refunds 100% of your reserved materials and tool immediately.
2. **Sealing on interruption:** Closing the GUI (`Esc`), walking more than `8` blocks away, dying, logging out, changing dimensions, unloading the chunk, stopping the server, or reloading datapacks **seals** an active session (`Saved`) at its exact step and score. You — or another player nearby — can open the station and click **Resume** to pick up cleanly after a brief `1.5 s` count-in.
3. **Unfinished Textile Batch (`immersive_wool:unfinished_textile_batch`):**
   * Pressing **Bundle up** on a running tub/passive job, sealed active job, held job, or individual Drying Rack lane packs the job ledger (materials, reserved water/dye, tool, and progress) into one unstackable, fire-resistant **Unfinished Textile Batch**.
   * Breaking or replacing any non-empty station (by hand, explosion, or command) drops its public slots plus one **Unfinished Textile Batch** per job — never deleting progress.
   * Right-click an **idle** station of the matching kind (or an empty lane on a Drying Rack) with the Unfinished Textile Batch to reinstall it and continue where it stopped.
4. **Held safely (`HELD`) & Ready (`READY`):**
   * If a saved batch uses a missing datapack recipe/profile or an unsupported newer schema/grade, it becomes **Held safely** without losing items; once support returns, click **Recover**.
   * If output slots are too full at completion, undelivered items remain safely owed (`READY`) — press **Take**, sneak-right-click an empty-handed Wash Tub, or empty the output slots to receive them automatically.

## Automation and redstone comparators

All four stations expose standard Forge item/fluid capabilities (`IFluidHandler` / `IItemHandler`) with side-specific access:

| Station | Top (`UP`) | Sides (`NORTH/SOUTH/EAST/WEST`) | Bottom (`DOWN`) | Auto-start (`Auto: On`) |
| --- | --- | --- | --- | --- |
| **Wool Wash Tub** | Insert mode-valid material & dye; insert/drain water | Insert/drain water | Extract outputs (`slots 2–3`) | Yes (`40` ticks after settle; gated by `automation.passiveProcessing`, except approximate imports) |
| **Fleece Drying Rack** | Insert dryable Wet Fleece into empty or matching loading lanes | — | Extract finished (`LANE_DONE`) lanes only | Always starts automatically `40` ticks after lane settles (or immediately at `16`) |
| **Spinning Wheel** | Insert mode-valid input while idle | Insert `#immersive_wool:carding_tools` while idle | Extract outputs (`slots 2–3`) | Only in **Unravel** mode (`40` ticks after settle; gated by `automation.unraveling`) |
| **Weaver's Loom** | Insert yarn or string while idle | Insert `#immersive_wool:weaving_tools` while idle | Extract outputs (`slots 5–6`) | Never (active weaving requires a player; fixed string weaving is manual Start) |

> **Important automation guarantees:** Hoppers and pipes can **never** extract reserved work-in-progress materials, extract tools, start active spinning/weaving sessions, or score craftsmanship.

### Comparator signals

Every station includes a **Signal** toggle button in the bottom-right corner switching between two comparator modes:

* **`Signal: fill` (default):** Outputs `0–15` based on output slot fullness (for the Drying Rack, reads finished lanes: `0` -> `0`, `1` -> `3`, `2` -> `7`, `3` -> `11`, `4` -> `15`).
* **`Signal: job`:** Outputs exact job state:
  * `0` = Idle (empty)
  * `1` = Waiting (staged input, loading rack lane, or `HELD`)
  * `7` = Working or `SEALED` (paused/saved)
  * `15` = Output ready (`READY` or `LANE_DONE`)

## In-game guide, JEI, and Jade

![Illustrated Woolworker's Notes dark-theme guide displaying station recipes and First bed workflow steps](/screenshots/docs/immersive-wool/woolworkers-notes-guidebook.webp "Open Woolworker's Notes for illustrated station recipes, tips, and practice toggles.")

* **Woolworker's Notes (`?` button or item):** Features 11 clickable pages (`First bed`, `Materials`, `Washing`, `Drying`, `Spinning`, `Weaving`, `Bonus wool`, `Dye & string`, `Automation`, `Compatibility`, `Your results`), live crafting grids read from the active recipe manager, your current server bonus cap and `harvestOwner` status, mouse/Page Up/Page Down/Home/End scrolling, and direct buttons to open **Accessibility** and **Practice**.
* **JEI (optional):** Adds 6 recipe categories (`Washing`, `Drying`, `Carding and spinning`, `Weaving`, `Batch dyeing`, `Unravelling`) reflecting live server multipliers and bonus caps, plus info pages for direct washing, Hand Carders, Weaver's Shuttle, Unfinished Textile Batch, String, and loaded imports. *(Note: JEI `[+]` recipe transfer is intentionally omitted because transfers cannot respect yarn grades or reservations.)*
* **Jade (optional):** Shows tub water and mode, drying rack rate and per-lane progress/rain warnings, active wheel/loom job status, current player controller name, and exact blocker reasons.
