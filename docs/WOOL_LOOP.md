# The Wool Loop and Stations

Immersive Wool expands sheep fleece into four material stages across all **16 vanilla dye colors** (`64` material items total), ending in ordinary vanilla wool blocks that work with every vanilla and modded recipe.

```
Sheep ──▶ Raw Fleece ──▶ Wet Fleece ──▶ Clean Fleece ──▶ Wool Yarn (4 per fleece) ──▶ Vanilla Wool (1 per 4 yarn + up to 25% bonus)
           (Wash)          (Dry)         (Card & Spin)      (Weave & Pack)
```

One **Raw Fleece** represents one **wool block**'s worth of base fiber (`1 Raw Fleece -> 1 Wet Fleece -> 1 Clean Fleece -> 4 Wool Yarn -> 1 Vanilla Wool` guaranteed).

## Stage 0: Gathering Raw Fleece

When `acquisition.mode` is `REPLACE_SUPPORTED` (default) and Immersive Wool owns sheep drops (see [Compatibility](COMPATIBILITY.md)):

- **Player shears and Forge shearing tools:** Replace dropped wool blocks with matching-color **Raw Fleece** (`1–3`, exact same count). Shears take normal durability, sound, and sheep shearing state remain vanilla.
- **Dispensers with shears:** Also drop **Raw Fleece** instead of wool blocks.
- **Sheep death drops:** Killing an adult unsheared sheep converts its wool drop into **Raw Fleece** while leaving mutton and any extra drops untouched.
- **Untouched cases:** Baby sheep, already-sheared sheep, chest/fishing/gift loot tables, and any dropped wool stack carrying NBT tags are never modified.

## Stage 1: Washing (Raw Fleece -> Wet Fleece)

![Sunlit weaver's patio featuring Weaver's Loom, Spinning Wheel, Drying Rack, Wash Tub, and dyed sheep](/screenshots/docs/immersive-wool/wool-workshop-stations.webp "Process raw sheep fleece cleanly through soaking Wash Tubs, Drying Racks, Spinning Wheels, and Looms.")

### Direct washing (no station required)

Hold **Raw Fleece** and right-click a reachable **water source block** (flowing water does not work):

- Normal right-click washes **1** Raw Fleece into **1** Wet Fleece.
- **Sneak + right-click** washes up to **4** Raw Fleece at once.
- A short `10`-tick (`0.5 s`) cooldown applies across all Raw Fleece items.
- The water source block is **never consumed**. World protection permissions (`mayInteract` / `mayUseItemAt`) are respected.

### Wool Wash Tub (`immersive_wool:wash_tub`)

For larger batches or dyeing, use a **Wool Wash Tub**:

- **Water tank:** Holds `4,000 mB` of water (`Fluids.WATER` only).
  - Right-click with a water bucket (or fluid container) to fill; right-click with an empty bucket to draw water out. Container transfers are whole-amount only (the tub must have enough room or water for the full container).
  - Water pipes/pumps can insert or drain from the **top** or any **side** face (never the bottom).
- **Wash mode** (default):
  - **Input:** Up to `16` Raw Fleece of one color (`activeBatchUnits` cap).
  - **Water cost:** `250 mB` per fleece (`4,000 mB` for a full batch of 16).
  - **Time:** `160` ticks (`8 seconds`) for the entire batch regardless of size (scaled by `processing.washTimeMultiplier`).
  - **Quick-insert:** Right-click the tub (without sneaking) while holding Raw Fleece to place it into the input slot.
  - **Start / Auto-start:** Press **Start Wash** in the GUI, or toggle **Auto: On** so batches begin automatically `2 seconds` (`40` ticks) after inputs settle (when `automation.passiveProcessing` is enabled).

For **Dye mode**, see [Craftsmanship and workshop](CRAFTSMANSHIP_AND_WORKSHOP.md#bulk-dyeing).

## Stage 2: Drying (Wet Fleece -> Clean Fleece)

Place Wet Fleece onto a **Fleece Drying Rack** (`immersive_wool:drying_rack`):

- **Four independent lanes:** Top bar (`Lane 1`, slot `0`) down to bottom bar (`Lane 4`, slot `3`). Each lane holds up to **16** matching Wet Fleece.
- **Quick interaction:**
  - Right-click a bar with Wet Fleece to hang it directly on that lane (or the first compatible lane).
  - Right-click with an empty hand (without sneaking) to collect finished Clean Fleece from the targeted lane (or all finished lanes).
- **Automatic settle start:** After you finish adding Wet Fleece to a lane, a `2`-second (`40`-tick) settle countdown starts (or starts immediately when a lane hits `16`). Once drying starts, no more items can merge into that lane — keeping partial progress honest.
- **Base drying work:** `600` work ticks (`30 seconds` at `x1.00` rate, scaled by `processing.dryTimeMultiplier`).

### Environmental drying rates

The rack checks the sky column above it every `20` ticks (`1 second`) and immediately whenever a neighboring block changes:

| Condition | Rate | Time for built-in 600 work | Notice shown in GUI |
| --- | --- | --- | --- |
| **Exposed & sunny daytime** (warm/temperate biome, clear sky) | `x1.25` | `24 s` | `Sunny and open: faster (x1.25)` |
| **Sheltered** (any roof above blocking rain, day or night) | `x1.00` | `30 s` | `Sheltered: steady drying (x1.00)` |
| **Exposed & sunny in a cold biome** | `x1.00` | `30 s` | `Cold but sunny: steady (x1.00)` |
| **Cold biome, sheltered or night** (`!warmEnoughToRain`) | `x0.75` | `40 s` | `Cold: slower drying (x0.75)` |
| **Rain or snow reaching an exposed rack** | `x0.00` | Paused | `Rain is reaching the fleece. Add a roof to continue.` |

> **Note:** Rain or snow pauses drying **without erasing any progress**. Place any solid block or roof above the rack to resume drying immediately at `x1.00` (or `x0.75` in cold biomes). Offline/unloaded chunk time never advances drying.

## Stage 3: Carding and Spinning (Clean Fleece -> Wool Yarn)

Use the **Spinning Wheel** (`immersive_wool:spinning_wheel`) with **Hand Carders** (`immersive_wool:hand_carders`) in the tool slot:

![Close-up of wooden Weaver's Loom treadles, spoked Spinning Wheel, and corded Drying Rack frame](/screenshots/docs/immersive-wool/spinning-wheel-and-loom.webp "Interactive wooden spinning and weaving stations track cadence cleanly in-world.")

- **Input:** `1–16` Clean Fleece of one color (`activeBatchUnits` cap).
- **Guaranteed output:** `4` **Wool Yarn** per fleece (`4–64` yarn), even at a score of `0`.
- **Duration:** About `18 seconds` nominal regardless of batch size:
  1. **Count-in (`2 s` / `40` ticks; `1.5 s` on resume):** Unscored countdown to get ready.
  2. **Carding (`80` held-work ticks = `4 s` of active combing):** Hold `Card / Feed` (`Space` by default, or hold left-click on the panel; press once to start/stop in `TOGGLE` mode). Idle time does not progress carding, and spinning never starts until carding finishes.
     - *Tip:* While in count-in or carding, scored work has not started yet — you can press **Cancel** for a 100% exact refund of your fleece and Hand Carders!
  3. **Spinning (`12 s` / `240` ticks):** Hold `Card / Feed` to raise strand tension (`+0.02` per tick) and release to ease off (`-0.016` per tick). Keep the needle inside the hatched target band as its center drifts smoothly (`±0.12` between seeded waypoints every `40` ticks).
     - The first `1 second` (`20` ticks) shows **Learning** and is **not scored**, giving you time to feel the tension.
     - Inside the band earns `100%` credit; outside the band falls linearly to `0` over one band-width (`0.32`).

Your mean spinning credit (`0–100`) sets the yarn stack's **Yarn Grade** (`Crude`, `Standard`, `Fine`, or `Masterwork`). See [Craftsmanship and workshop](CRAFTSMANSHIP_AND_WORKSHOP.md#yarn-grades) for grade cutoffs.

### Extra Spinning Wheel modes

Switch modes using the mode button while the wheel is idle:

- **Unravel mode (passive, `6 s` / `120` ticks, requires Hand Carders):**
  - `1` vanilla Wool (any color) -> `2` String
  - `3` matching vanilla Carpets -> `1` String
  - Deliberately lossy; awards no score, craftsmanship, XP, or completion events. Supports **Auto: On** if `automation.unraveling` is enabled.
- **Sort mode (passive, `2 s` / `40` ticks, requires Hand Carders):**
  - Only appears when an import mapping is loaded (such as Extra Steps' `crumbled_wool`), turning it `1:1` into Raw Fleece.

## Stage 4: Weaving and Packing (Wool Yarn -> Vanilla Wool)

Use the **Weaver's Loom** (`immersive_wool:weavers_loom`) with a **Weaver's Shuttle** (`immersive_wool:weavers_shuttle`) in the tool slot:

- **Input:** `4` to `64` matching Wool Yarn across the 4 yarn slots (`4` yarn per wool block, max `16` base wool blocks).
  - By default, all yarn in a batch must share both **color** and **grade**. Turn on **Mix grades: On** to combine multiple grades of the same color (using a weighted average without rounding down prematurely). Different colors never mix in one batch.
- **Guaranteed output:** `1` ordinary vanilla wool block per `4` yarn, plus up to **25% bonus wool** (`+0` to `+4` blocks on a `64`-yarn batch) based on your **Craftsmanship** score.
- **Duration (`~16 s` nominal):**
  1. **Count-in (`2 s` / `40` ticks; `1.5 s` on resume):** Unscored preparation.
  2. **Six weaving rows (`2 s` / `40` ticks per row):**
     - **Send the shuttle (ticks `3–20`, ideal `11 ± 2`):** The loom shows which side the shuttle waits on (left or right, alternating every row). Press `A` (Left) or `D` (Right) — or `W` in **One-key weaving** mode — when the needle enters the hatched window. Pressing the wrong side or missing the window leaves a visibly **loose row** (`0` shuttle credit), though packing still counts!
     - **Pack the row (ticks `21–38`, ideal `30 ± 2`):** Press `Space` (Pack) — or `W` in One-key mode — as the beater reaches the target marker.
     - **Perfect zone:** Within `±3` ticks of the ideal tick earns full `100%` credit, falling linearly to the window edge.
     - *Note:* Presses are detected on key-down only (`rising edge`), so holding a key down counts as at most one press and never auto-triggers future rows.
  3. **Folding finish (`2 s` / `40` ticks):** Unscored animation folding the finished cloth into wool blocks.

### String weaving at the loom

The Weaver's Loom also weaves **4 String -> 1 White Wool** as a fixed-yield passive job (`6 seconds` / `120` ticks, uses Weaver's Shuttle durability, never earns a score or bonus wool). By default, vanilla's `2×2` string-to-wool crafting recipe still works; servers can route it exclusively through the loom via `recipes.replaceStringToWool = true`.

## Tools, Durability, and Enchantments

Both **Hand Carders** and **Weaver's Shuttle** behave as ordinary damageable tools:

- **Durability:** `192` uses (`TOOL_DURABILITY = 192`).
- **Wear rate:** `1` durability per `4` material units, rounded up (`ceil(units / 4)`):
  - `1–4` units = `1` wear
  - `5–8` units = `2` wear
  - `9–12` units = `3` wear
  - `13–16` units = `4` wear
  *(For weaving, "units" is the base wool block count `N`, so weaving 64 yarn = 16 wool = 4 wear.)*
- **Pre-check:** A station checks that your tool has at least the job's nominal wear remaining before letting you press Start (`Tool worn` warning otherwise, suggesting a smaller batch).
- **Safe breakage:** Wear is applied via `ItemStack#hurt` **after** your finished items are committed. If the tool hits `0` durability on the final point, it breaks normally with a sound, and you still keep 100% of your finished batch.
- **Enchantments & repair:** Enchantability `15`; both **Unbreaking** and **Mending** work normally. Repair either tool at an anvil using any `#minecraft:planks`.

## Hands-on workstation workflow

- **Shearing sheep:** Preserves sheep color, modded drops, and free camera while scattering color-matched fleece tufts.
- **Wash Tub focus:** Fill water with a bucket, preview dye color and exact cost in the rim dye cup without committing (`Stage Dye` / clear anytime), press/submerge the wool bundle (wet fibers darken & clump, dye spreads cleanly), and lift finished fleece onto the drain rim.
- **Drying Rack focus & passive drying:** Click any vertical rail with wet fleece or inspect lanes in focus; drying runs passively in the background with wetness and water drips easing cleanly as fibers finish.
- **Spinning Wheel focus:** Overhead carding view combs 3×4 clumps straight and sweeps the rolag onto the distaff; off-shoulder 3/4 view lets you catch the leader, push the rim (wheel momentum carries motion), draw evenly, recover slack loops by easing feed, and rejoin slipped ends cleanly. Releasing safely lets the wheel coast to rest.
- **Weaver's Loom focus:** Front view opens the mounted Pattern Book (remembers last recipe and weave structure: `Tabby`, `Twill`, or `Herringbone`), seats yarn spools on top pegs, dresses warp in one sweep, parts alternating shed threads (auto-linked on Tabby; deliberate on Twill/Herringbone), passes the shuttle across (highlighting any short-pass gap for easy correction), packs with the beater reed, optionally Repeats plain rows, and rolls finished vanilla cloth off the beam.
