# Getting Started with Immersive Wool

**Immersive Wool** turns sheep wool into a hands-on five-step craft: **Shear -> Wash -> Dry -> Card and Spin -> Weave and Pack**. Instead of dropping finished blocks straight from a sheep, supported sheep drop **Raw Fleece** in the sheep's color. You wash it clean, air-dry it on a rack, card and spin it into graded **Wool Yarn**, and weave that yarn into **ordinary vanilla wool** — earning up to **25% extra wool** for skilled work while poor play never costs you base material.

All stations and tools are crafted early from wood, sticks, cobblestone, and flint — no wool, string, leather, or iron required.

## Requirements

| Requirement | Value | Side |
| --- | --- | --- |
| Minecraft | `1.20.1` (`[1.20.1,1.20.2)`) | Client & Server |
| Forge | `47` or newer (tested on `47.4.23`) | Client & Server |
| Java | Java 17 | Client & Server |
| Mandatory dependencies | None | — |
| Optional integrations | **JEI** (`[15.0,)`, tested `15.20.0.135`), **Jade** (`[11,)`, tested `11.13.3`), **DragN's Livestock Overhaul** (`dragnlivestock` `4.x`), and **Guide Tome** (`guidetome`) | Client & Server (`Jade`, `dragnlivestock`, and `guidetome` work on both) |

Install Immersive Wool on **both** the client and the dedicated server. Both sides enforce matching network protocol version `3`.

## Crafting the workshop

Every crafting recipe uses early-game materials: planks (`#minecraft:planks`), sticks (`minecraft:stick`), cobblestone (`minecraft:cobblestone`), flint (`minecraft:flint`), and paper (`minecraft:paper`).

### Stations

#### Wool Wash Tub (`immersive_wool:wash_tub`)

```
[Planks] [     ] [Planks]
[Planks] [     ] [Planks]
[Planks] [Planks] [Planks]
```

*7 planks in a U-shape.* Holds 4,000 mB of water for batch washing and dyeing.

#### Fleece Drying Rack (`immersive_wool:drying_rack`)

```
[Stick] [Stick] [Stick]
[Stick] [     ] [Stick]
[Stick] [     ] [Stick]
```

*7 sticks.* Holds four independent drying lanes of up to 16 wet fleece each.

#### Spinning Wheel (`immersive_wool:spinning_wheel`)

```
[Planks] [Planks]      [Planks]
[Stick ] [Planks]      [Stick ]
[Planks] [Cobblestone] [Planks]
```

*6 planks, 2 sticks, 1 cobblestone.* Spins clean fleece into graded Wool Yarn (and unravels wool/carpets into string).

#### Weaver's Loom (`immersive_wool:weavers_loom`)

```
[Planks] [Planks] [Planks]
[Stick ] [      ] [Stick ]
[Planks] [Planks] [Planks]
```

*6 planks, 2 sticks.* Weaves Wool Yarn into vanilla colored wool (plus up to 25% craftsmanship bonus) or weaves string into white wool.

### Tools and guide

| Item | Pattern | Ingredients |
| --- | --- | --- |
| **Hand Carders** (`immersive_wool:hand_carders`) | `FF` / `PP` (2×2) | 2 Flint over 2 Planks |
| **Weaver's Shuttle** (`immersive_wool:weavers_shuttle`) | `PS` / `SP` (2×2) | 2 Planks, 2 Sticks (diagonal) |
| **Woolworker's Notes** (`immersive_wool:woolworkers_notes`) | Shapeless | 1 Paper + 1 Stick |

> **Tip:** You receive one free copy of **Woolworker's Notes** automatically the first time you pick up any Raw Fleece or craft/pick up any of the four stations (`immersive_wool:notes` advancement). Every station screen also has a **`?`** button in the top-right corner that opens the same guide directly to that station's page!

## Controls at a glance

All workshop and focus controls are rebindable in **Options -> Controls -> Key Binds** under the **Immersive Wool** category (and reachable from the **Accessibility** button inside Woolworker's Notes). Right-click any station to enter hands-on focus (`Sneak + empty hand` opens the classic menu fallback; `G` switches inside focus; `V` cycles `Cinematic` / `Reduced Motion` / `Stationary` view; `Tab` moves to an adjacent station):

| Control | Default Key | Where used | Notes |
| --- | --- | --- | --- |
| **Primary Action** | `Space` / Click | All stations | Seat materials, brush carders, push wheel rim, catch/rejoin end, throw shuttle, dunk wool, hang/take rack lane. |
| **Secondary Action** | `R` | Wheel / Loom / Tub / Rack | Roll aligned rolag onto distaff, pull beater / roll cloth, lift bundle to drain rim, take all ready lanes. |
| **Draw Out / Shed / Lane Up** | `W` / Drag | Wheel / Loom / Rack | Draw drafting strand outward (wheel), lift/close heddle shed (loom), or select upper rack lane. |
| **Feed In / Beater / Lane Down** | `S` / Drag | Wheel / Loom / Tub / Rack | Ease thread toward bobbin, pull beater reed forward, submerge wool in tub, or select lower rack lane. |
| **Left / Right Stroke** | `A` / `D` / Drag | Wheel / Loom | Adjust wheel draw sideways or pass the shuttle left/right across the shed. |
| **Swap / Stage Dye** | `Q` | Wheel / Loom / Tub | Rest/pick up carders, swap contrasting accent shuttle, or stage/clear rim dye cup preview. |
| **Pattern Book** | `B` / Click ledge | Weaver's Loom | Open the physical Pattern Book to pick recipe, `Tabby`/`Twill`/`Herringbone` weave, and grade mixing. |
| **Repeat Plain Rows** | `F` | Spinning / Loom | Hold or toggle to hold drafting hand cleanly or repeat straightforward plain loom passes (pauses for swaps or gaps). |
| **Help / Camera / Exit** | `H`, `V`, `G`, `Tab`, `Esc` | Any station focus | Open Woolworker's Notes (`H`), cycle view mode (`V`), open classic menu (`G`), switch adjacent station (`Tab`), or save and leave immediately (`Esc`). |

Legacy container-screen bindings (`Card/Feed`, `Shuttle Left/Right`, `Pack`, `Work`, `Help`) remain active whenever you open the classic `Sneak + empty hand` menu. See [Accessibility and controls](ACCESSIBILITY_AND_CONTROLS.md) for camera, hand visibility, and sensitivity options.

## First 10 Minutes: your first bed

Follow these steps to go from empty hands to your first bed:

![Classic Weaver's Loom menu interface alongside JEI showing yarn slots, shuttle slot, and toggle controls](/screenshots/docs/immersive-wool/weavers-loom-classic-screen.webp "Classic Sneak-click Weaver's Loom screen for accessibility or quick pattern weaving.")

1. **Gather fleece (3 Raw Fleece of one color).**
   Craft shears (or hunt a sheep if you don't have iron yet). Supported sheep drop **Raw Fleece** in the same color and count as vanilla wool (`1–3` when sheared, `1` on death). Picking up Raw Fleece triggers the root advancement and awards **Woolworker's Notes**.
2. **Craft your tools and stations.**
   Make **Hand Carders**, a **Weaver's Shuttle**, a **Fleece Drying Rack**, a **Spinning Wheel**, and a **Weaver's Loom**. *(For your very first 3 fleece, you don't even need a Wash Tub yet — you can wash fleece directly at any water source block!)*
3. **Wash your Raw Fleece.**
   - **Quick start (no tub needed):** Hold your Raw Fleece and right-click a **water source block** (not flowing water). Sneak-right-click to wash up to **4** at once! The water block stays intact, and you receive **Wet Fleece**.
   - **Workshop batching:** Place a **Wool Wash Tub**, fill it with water buckets (`1,000 mB` per bucket, `250 mB` per fleece), insert Raw Fleece, and press **Start Wash** (`8 s` for any batch up to 16).
4. **Dry on the Fleece Drying Rack.**
   Right-click the Drying Rack while holding Wet Fleece (or open its GUI and place the fleece into one of the four lanes). Two seconds after you stop adding items to a lane, it begins drying automatically (`~30 s` sheltered; `~24 s` in open sunlight; pauses without losing progress if rain or snow hits an uncovered rack). Take the **Clean Fleece** once finished.
5. **Card and spin at the Spinning Wheel.**
   Place your **3 Clean Fleece** into the top input slot and **Hand Carders** into the tool slot, then press **Start**.
   - Wait out the short 2-second count-in.
   - **Carding (4 s of active work):** Hold `Space` (or hold left-click on the panel) until the fibers comb straight.
   - **Spinning (12 s):** Hold `Space` to raise tension and release to let it ease back down, keeping the needle inside the moving hatched target band.
   - Even if you score low, you always get **12 Wool Yarn** (`4` per fleece). Higher scores give better grades (`Crude`, `Standard`, `Fine`, `Masterwork`).
6. **Weave at the Weaver's Loom.**
   Place your **12 Wool Yarn** into the yarn slots and a **Weaver's Shuttle** into the tool slot, then press **Start**.
   - Across **6 rows** (~16 seconds total), send the shuttle from whichever side it waits on (`A` for left, `D` for right, or `W` in One-key mode), then press `Space` (`Pack`) when the moving marker hits the highlighted target window.
   - Collect at least **3 vanilla Wool** blocks from the output slots (up to **+25% extra wool** on larger, high-craftsmanship batches!).
7. **Craft your bed.**
   Combine 3 matching vanilla wool blocks over 3 planks at a crafting table as usual to earn the **Homespun** advancement.

## Advancements

Immersive Wool adds a dedicated **Immersive Wool** advancement tab with 9 advancements:

| Advancement | Parent | How to unlock | Reward / Notes |
| --- | --- | --- | --- |
| **Immersive Wool** | *(Root)* | Pick up any `#immersive_wool:raw_fleece` item | Unlocks the advancement tab |
| **Woolworker's Notes** | Immersive Wool | Pick up any item in `#immersive_wool:grants_notes` (raw fleece or any of the 4 stations) | Grants `immersive_wool:woolworkers_notes` |
| **Scrubbed Up** | Immersive Wool | Wash raw fleece via water source block or Wool Wash Tub | — |
| **Air Dried** | Scrubbed Up | Obtain any `#immersive_wool:clean_fleece` item | — |
| **Spin Cycle** | Air Dried | Complete a spinning session at a Spinning Wheel | — |
| **Even Strand** *(Goal)* | Spin Cycle | Spin **Masterwork** yarn (spinning score `90+`) | — |
| **Warp and Weft** | Spin Cycle | Complete an artisan weaving session at a Weaver's Loom | — |
| **Something Extra** *(Goal)* | Warp and Weft | Earn at least `1` bonus wool block from craftsmanship | — |
| **Homespun** | Warp and Weft | Craft or obtain any bed (`#minecraft:beds`) | Completes the first-bed loop |

## Next steps

- Read [The wool loop and stations](WOOL_LOOP.md) for full details on every station, environmental drying multiplier, and tool durability.
- Read [Craftsmanship and workshop](CRAFTSMANSHIP_AND_WORKSHOP.md) to master the craftsmanship bonus formula, bulk dyeing, unravelling, and hopper automation.
