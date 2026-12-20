# Immersive Wool documentation

## For players

Read these roughly in order when starting out; each page stands on its own as a reference afterwards.

| Page | What it covers |
| --- | --- |
| [Getting started](GETTING_STARTED.md) | Installing, requirements, station & tool recipes, controls, First 10 Minutes walkthrough, and advancements |
| [The wool loop and stations](WOOL_LOOP.md) | Shearing raw fleece, direct water washing, Wool Wash Tub, Fleece Drying Rack, Spinning Wheel, Weaver's Loom, and tools |
| [Craftsmanship and workshop](CRAFTSMANSHIP_AND_WORKSHOP.md) | Yarn grades, up to 25% bonus wool formula, bulk dyeing, string & unravelling, batch recovery, automation, and JEI/Jade |
| [Accessibility and controls](ACCESSIBILITY_AND_CONTROLS.md) | Rebindable keys, Hold vs Toggle, One-Key weaving, mouse controls, timing assistance, Relaxed mode, visual/audio options, and Practice |
| [FAQ and troubleshooting](FAQ.md) | Answers for sheep drops, rain-paused racks, held/sealed batches, custom colors, JEI transfer, and bug reports |

## For server owners and pack makers

| Page | What it covers |
| --- | --- |
| [Commands](COMMANDS.md) | `/immersivewool` operator diagnostics (`report`, `sources`, `sessions`, `reload`) and player `inspect` / `practice` commands |
| [Configuration](CONFIGURATION.md) | `defaultconfigs/` behavior, snapshot/sync rules, and every server (`immersive_wool-server.toml`) and client (`immersive_wool-client.toml`) option |
| [Compatibility](COMPATIBILITY.md) | `harvestOwner` and `acquisition.mode`, Extra Steps imports, JEI, Jade, sister mods, multiplayer sync, and known limits |
| [Pack authors](PACK_AUTHORS.md) | All 6 recipe types, spinning/weaving profiles, fiber sources, import mappings, tags, inline JSON examples, and migration notes |

## Reference

| Page | What it covers |
| --- | --- |
| [Java API](API.md) | `ImmersiveWoolAPI` (`API_VERSION = 1`), `WoolSpunEvent`, `TextileWovenEvent`, recipe gates, assist providers, and harvest adapters |
