# Notices and provenance

## Artwork

All textures are original pixel art generated deterministically by `art/wool_art.py` and `art/gui_art.py` (integer-pixel drawings and fixed hashes; no random state or borrowed art). `tools/generate_textures.py --write` exports them; `--check` verifies the PNGs match the
source. Block models under `src/main/resources/assets/immersive_wool/models/block` are hand-authored JSON (editable in
Blockbench). No texture, model or icon was copied from Minecraft, Extra Steps or any other mod.

## Sounds

All seven sounds are synthesised from first principles (filtered noise and damped sines with a fixed integer
generator) by `tools/generate_sounds.py` and encoded to OGG Vorbis with ffmpeg/libvorbis. No vanilla or third-party
audio is used.

## Design references

The design brief cites source snapshots of Immersive Smithing, Tanning, Brewing, Enchanting and Jewelry (the same
author's sister mods) and of Extra Steps (FireI3laze/Extra-Steps-Mod at commit 42c555e). Extra Steps was read for
behaviour only (item ids, its colour fields and palette, its `Processing_Chains.skipWoolProcess` setting and its
1:1 processing ratios). No Extra Steps code or asset is included; that snapshot carries no license file. The sixteen
Extra Steps palette values in `ExternalColors` are data needed to recognise its colours exactly.

## License

Immersive Wool is distributed under the GNU General Public License v3.0 (`LICENSE`).
