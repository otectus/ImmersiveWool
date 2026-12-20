# Immersive Wool

Sheep fleece becomes a small, satisfying textile craft. Fleece soaks in a tub, bundles dry on a rack, fibres draw
into yarn at a wheel and woven wool grows on a loom. The finished building material is **ordinary vanilla wool** in
the right colour, usable everywhere wool already is.

**Shear -> wash -> dry -> card and spin -> weave and pack.** Washing and drying work in batches; spinning and weaving
are the two moments of skill. Every completed batch returns its advertised base output. Good craftsmanship earns a
modest bonus of up to 25 % extra wool; poor play never costs material.

## Platform

| | |
|---|---|
| Minecraft | 1.20.1 |
| Loader | Forge 47 (built and tested against 47.4.23; versions live in `gradle.properties`) |
| Java | 17 |
| Sides | Install on both client and dedicated server |
| Dependencies | None required. JEI and Jade are optional. |

The Forge 1.20.1 baseline was chosen to match the sister mods (Immersive Tanning, Brewing, Smithing, Enchanting,
Jewelry); the design brief did not name a platform. It is not a multi-loader project.

## The loop

| Step | Where | What happens |
|---|---|---|
| Shear | Any sheep | Supported sheep drop same-colour **Raw Fleece** instead of wool, same count (shears, dispensers and death drops). |
| Wash | Water source or **Wool Wash Tub** | Use raw fleece on a water source block (one per use, sneak for four), or batch up to 16 in the tub: 250 mB each, 8 s per batch. |
| Dry | **Fleece Drying Rack** | Four lanes of up to 16. Sheltered racks dry steadily day and night (30 s at rate 1.0); sun helps, cold slows, rain on an open rack pauses it. |
| Card and spin | **Spinning Wheel** + Hand Carders | One 18 s session for 1-16 clean fleece: comb the fibres, then keep the strand in the band. Each fleece makes **4 yarn**; the session sets the yarn grade (Crude, Standard, Fine, Masterwork). |
| Weave and pack | **Weaver's Loom** + Weaver's Shuttle | One 16 s session for up to 64 yarn: send the shuttle, pack each row. Every 4 yarn make **1 vanilla wool** guaranteed; craftsmanship can add up to 25 % more per batch. |

### Your first bed

1. Get three raw fleece of one colour (shear a sheep, or hunt one).
2. Wash them in water (sneak-use for several at once) or in a tub.
3. Dry them on a rack.
4. Spin all three at once: twelve yarn.
5. Weave all twelve: at least three wool.
6. Craft a bed the usual way.

Every station and tool is made from wood, sticks, cobblestone and flint: no wool, string, leather or iron.

| Item | Recipe |
|---|---|
| Wool Wash Tub | planks in a U (`P P / P P / PPP`) |
| Fleece Drying Rack | sticks (`SSS / S S / S S`) |
| Spinning Wheel | `PPP / SPS / PCP` (planks, sticks, cobblestone) |
| Weaver's Loom | `PPP / S S / PPP` (planks, sticks) |
| Hand Carders | `FF / PP` (flint, planks) |
| Weaver's Shuttle | `PS / SP` (planks, sticks) |
| Woolworker's Notes | paper + stick (shapeless) |

The **Woolworker's Notes** are given once when you first pick up fleece or a station (an advancement reward), and
every station has a **?** button that opens the same guide: first bed with the live station recipes, controls with
your actual key bindings, free practice of both skills, bonus examples, automation and compatibility.

## More of the workshop

- **Dyeing** (Wash Tub, Dye mode): clean fleece, yarn or vanilla wool in bulk. One dye per 8 units (a unit is one
  fleece, one wool block or four yarn) and 125 mB of water per unit; yarn keeps its grade. Vanilla dye recipes still work.
- **String**: one yarn crafts into one string (colour and grade are lost). The vanilla 4 string -> white wool recipe
  stays unless the server routes it through string weaving at the loom (fixed yield, never a bonus).
- **Unravelling** (Spinning Wheel, Unravel mode): one vanilla wool -> two string, three matching carpets -> one string.
  Deliberately lossy; no score, experience or bonus.
- **Recovery**: breaking or emptying a station never deletes work. Each unfinished job becomes one **Unfinished
  Textile Batch**; use it on an idle station of the same kind to continue exactly where it stopped.

## Automation

Hoppers and pipes feed inputs from the top, tools from the sides and take finished items from the bottom; the tub
takes water from its top and sides. Automation never touches work in progress, never starts spinning or weaving, and
never earns a score. A Wash Tub (and a Spinning Wheel in Unravel mode) with **Auto** on starts a batch by itself once
its inputs settle, if the server allows it. Comparators read output fullness by default, or the job state (0 idle,
1 waiting, 7 working or saved, 15 output ready) when switched. Details: [Craftsmanship & Workshop](docs/CRAFTSMANSHIP_AND_WORKSHOP.md#automation-and-redstone-comparators).

Existing sheep farms keep working: with harvest conversion active they collect raw fleece, which then needs the
workshop.

## Compatibility

- Immersive Smithing, Tanning, Brewing, Enchanting and Jewelry: coexistence only; no dependency in either direction.
- **Extra Steps**: when installed, harvest conversion is delegated to it by default, and its wool materials can be
  imported one way (experimental; no verified Extra Steps release has been tested). See
  [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).
- JEI shows every station recipe with batch, water, wear and bonus limits; Jade shows station state.

## Limitations

- Forge 1.20.1 only.
- Only vanilla sheep are supported harvest sources out of the box; other wool-bearing mobs need a datapack source
  definition and, for shearing, an adapter.
- In COEXIST mode a vanilla world has no source of raw fleece: the workshop then works on existing fleece, imports,
  dyeing, string weaving and unravelling.
- JEI recipe transfer (the [+] button) is not offered.
- Imported custom (non-vanilla) colours are unsupported unless the server allows approximate colours.

## Documentation

Start with **[Getting started](docs/GETTING_STARTED.md)**. The full index is in [docs/README.md](docs/README.md).

| Players | Servers and pack makers | Reference |
| --- | --- | --- |
| [Getting started](docs/GETTING_STARTED.md) | [Commands](docs/COMMANDS.md) | [Java API](docs/API.md) |
| [The wool loop and stations](docs/WOOL_LOOP.md) | [Configuration](docs/CONFIGURATION.md) | [Changelog](CHANGELOG.md) |
| [Craftsmanship and workshop](docs/CRAFTSMANSHIP_AND_WORKSHOP.md) | [Compatibility](docs/COMPATIBILITY.md) | [Notices](NOTICE.md) |
| [Accessibility and controls](docs/ACCESSIBILITY_AND_CONTROLS.md) | [Pack authors](docs/PACK_AUTHORS.md) | |
| [FAQ and troubleshooting](docs/FAQ.md) | | |

## Building

Java 17; versions live only in `gradle.properties`.

- `./gradlew build` - reobfuscated jar `build/libs/immersive-wool-0.1.1.jar`, after the JUnit tests
- `./gradlew runGameTestServer` - headless GameTests (exits non-zero on failure)
- `./gradlew runClient -PsmokeTest` - scripted client smoke test with screenshots
- `python3 tools/generate_data.py --check`, `tools/generate_textures.py --check`, `tools/generate_sounds.py --check`

## License

GPL-3.0 (see [LICENSE](LICENSE)). All textures, models and sounds are original; see [NOTICE.md](NOTICE.md).
