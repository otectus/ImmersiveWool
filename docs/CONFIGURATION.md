# Configuration

Immersive Wool uses two Forge TOML configuration files:

* **Server config (per-world):** `<world>/serverconfig/immersive_wool-server.toml` (`ModConfig.Type.SERVER`)
* **Client config (per-player):** `config/immersive_wool-client.toml` (`ModConfig.Type.CLIENT`)

> **Modpack default config tip:** Because `immersive_wool-server.toml` is a per-world `SERVER` config, place a pre-configured `immersive_wool-server.toml` inside `<instance>/defaultconfigs/` so Forge copies your pack defaults automatically into every newly created singleplayer or server world!

## Reload, sync, and snapshot behavior

* **Snapshotted per job:** When a job or drying rack lane starts, it copies every server setting it depends on (multipliers, `activeBatchUnits`, `maxBonusPercent`, approved timing assistance, and profile parameters). Editing the server config never mutates batches already in progress.
* **Client synchronization:** Forge syncs `immersive_wool-server.toml` at login, and Immersive Wool also pushes an `EffectiveSettings` snapshot (`SyncSettingsPacket`) at login, after datapack reloads, and after server config reloads so station previews, JEI tooltips, and Woolworker's Notes always match server costs.
* **Live reload:** Editing `immersive_wool-server.toml` while a world runs triggers `ModEvents::onConfigReload`, which re-resolves `compat.harvestOwner`, re-applies `recipes.replaceStringToWool` (updating clients' recipe managers if changed), and re-syncs `EffectiveSettings`.

---

## Server options (`immersive_wool-server.toml`)

### `[acquisition]`

| Key | Type / Allowed Values | Default | Effect |
| --- | --- | --- | --- |
| `acquisition.mode` | Enum: `REPLACE_SUPPORTED`, `COEXIST` | `REPLACE_SUPPORTED` | `REPLACE_SUPPORTED`: supported sheep harvests drop same-color Raw Fleece instead of wool (same count). `COEXIST`: Immersive Wool leaves sheep drops untouched; stations still process existing fleece, imports, dyeing, string weaving, and unravelling. Applies to new harvests only. |

### `[compat]`

| Key | Type / Allowed Values | Default | Effect |
| --- | --- | --- | --- |
| `compat.harvestOwner` | Enum: `AUTO`, `IMMERSIVE_WOOL`, `EXTERNAL` | `AUTO` | Controls sheep drop ownership. `AUTO` defers to Extra Steps if installed. `IMMERSIVE_WOOL` claims sheep drops even with Extra Steps installed **only** if Extra Steps' `Processing_Chains.skipWoolProcess` reads `true` (otherwise stays inactive with a `CONFLICT` report). `EXTERNAL` never converts drops. Check status with `/immersivewool report`. |
| `compat.extraStepsImports` | Boolean (`true` / `false`) | `true` | Enables one-way import of supported Extra Steps wool materials at the first applicable station (requires a loaded `import_mappings` entry). Harmless when Extra Steps is absent. |
| `compat.allowApproximateExternalColors` | Boolean (`true` / `false`) | `false` | Allows imported external materials with non-vanilla RGB colors to convert to the nearest vanilla color. Shows a warning and always requires a manual player **Start** (never runs via Auto-start or unattended rack lanes). |

### `[recipes]`

| Key | Type / Allowed Values | Default | Effect |
| --- | --- | --- | --- |
| `recipes.replaceStringToWool` | Boolean (`true` / `false`) | `false` | When `true`, removes `minecraft:white_wool_from_string` from the recipe manager so 4 string must be woven into white wool at the Weaver's Loom (`fixed` yield, no bonus). Ignored (with a warning) unless a valid `immersive_wool:weaving` recipe for `4 minecraft:string -> 1 minecraft:white_wool` (`yield_policy: "fixed"`) is loaded. |

### `[processing]`

All resulting durations after multipliers are clamped to `1..72000` ticks. Station slot counts, 4-lane rack layout, and the tub's `4,000 mB` tank size are fixed constants.

| Key | Type / Range | Default | Effect |
| --- | --- | --- | --- |
| `processing.washTimeMultiplier` | Double (`0.1` – `10.0`) | `1.0` | Multiplies washing recipe durations (built-in: `160` ticks = `8 s`). Snapshotted at Start. |
| `processing.dryTimeMultiplier` | Double (`0.1` – `10.0`) | `1.0` | Multiplies drying recipe required work (built-in: `600` work ticks = `30 s` at rate `1.0`). Snapshotted when a lane starts. |
| `processing.dyeTimeMultiplier` | Double (`0.1` – `10.0`) | `1.0` | Multiplies dyeing recipe durations (built-in: `120` ticks = `6 s`). Snapshotted at Start. |
| `processing.activeBatchUnits` | Integer (`1` – `16`) | `16` | Maximum material units one job may reserve (`1` unit = `1` fleece, `1` wool block, or `4` yarn). Also caps `max_batch_units` from recipes. |

### `[craftsmanship]`

| Key | Type / Range | Default | Effect |
| --- | --- | --- | --- |
| `craftsmanship.maxBonusPercent` | Integer (`0` – `25`) | `25` | Maximum extra wool percentage earned by a `Q = 100` weaving batch (`0` disables bonus wool entirely). Snapshotted at Start. |

### `[accessibility]`

| Key | Type / Range | Default | Effect |
| --- | --- | --- | --- |
| `accessibility.maxTimingAssist` | Double (`1.0` – `1.5`) | `1.5` | Server cap on timing/control assistance (`1.0` = none). Applies to both client requests and `IWoolAssistProvider` API modifiers. Full `100` score and bonus remain attainable. |
| `accessibility.allowRelaxedMode` | Boolean (`true` / `false`) | `true` | Allows players to enable **Relaxed mode** (requests the server's `maxTimingAssist` cap). Sessions remain player-operated. |

### `[automation]`

| Key | Type / Allowed Values | Default | Effect |
| --- | --- | --- | --- |
| `automation.passiveProcessing` | Boolean (`true` / `false`) | `true` | Allows a Wool Wash Tub with **Auto: On** to start valid wash or dye jobs automatically `40` ticks after inputs settle. |
| `automation.unraveling` | Boolean (`true` / `false`) | `true` | Allows a Spinning Wheel in **Unravel** mode with **Auto: On** to start unravelling automatically `40` ticks after inputs settle. |

### `[progression]`

| Key | Type / Range | Default | Effect |
| --- | --- | --- | --- |
| `progression.experience` | Integer (`0` – `100`) | `0` | Experience points dropped as an XP orb at the station when a scored spinning or artisan weaving session completes (`0` = none). |

### `[workshop]`

| Key | Type / Range | Default | Effect |
| --- | --- | --- | --- |
| `workshop.leaseIdleSeconds` | Integer (`15` – `3600`) | `120` | Seconds before an idle workstation focus lease automatically releases. |
| `workshop.maxStationDistance` | Double (`3.0` – `8.0`) | `5.5` | Maximum server reach distance in blocks while operating a focused station. |

### `[debug]`

| Key | Type / Allowed Values | Default | Effect |
| --- | --- | --- | --- |
| `debug.verbose` | Boolean (`true` / `false`) | `false` | Logs bounded diagnostic lines on session start/seal events (never per-tick logging). |

---

## Client options (`immersive_wool-client.toml`)

All client options are also editable in-game via **Woolworker's Notes -> Accessibility** (or **Mods -> Immersive Wool -> Config**). None of these options alter server calculations or loot/bonus caps.

### `[controls]`

| Key | Type / Allowed Values | Default | Effect |
| --- | --- | --- | --- |
| `controls.holdMode` | Enum: `HOLD`, `TOGGLE` | `HOLD` | `HOLD`: hold `Card / Feed` (`Space` or mouse) continuously. `TOGGLE`: press once to start carding/feeding, press again to release. |
| `controls.singleActionWeaving` | Boolean (`true` / `false`) | `false` | Enables One-key weaving: pressing `Work` (`W`) performs whichever shuttle or packing action is currently open. |
| `controls.mouseControls` | Boolean (`true` / `false`) | `true` | Allows mouse clicks as equivalents of session keys (left-click panel/buttons for main action, right-click loom panel to Pack). |

### `[assistance]`

| Key | Type / Range | Default | Effect |
| --- | --- | --- | --- |
| `assistance.requestedAssist` | Double (`1.0` – `1.5`) | `1.0` | Timing/control assistance requested from the server (`1.0` = none). Approved up to `accessibility.maxTimingAssist`. |
| `assistance.relaxedMode` | Boolean (`true` / `false`) | `false` | When `true` and allowed by the server (`accessibility.allowRelaxedMode`), requests `maxTimingAssist` automatically. |

### `[presentation]`

| Key | Type / Range | Default | Effect |
| --- | --- | --- | --- |
| `presentation.highContrast` | Boolean (`true` / `false`) | `false` | Switches station and session GUIs to high-contrast dark panels, bright text, and distinct borders. |
| `presentation.markerScale` | Double (`1.0` – `2.0`) | `1.0` | Multiplier for timing and target marker scale. |
| `presentation.reducedMotion` | Boolean (`true` / `false`) | `false` | Disables decorative wheel rotation, carder sweeping, shed/beater animations, and guide recipe cycling while preserving essential timing indicators. |
| `presentation.showHints` | Boolean (`true` / `false`) | `true` | Shows teaching prompts (`Combing the fibres straight`, `The shed is the opening...`) during sessions. |

### `[sound]`

| Key | Type / Range | Default | Effect |
| --- | --- | --- | --- |
| `sound.stationVolume` | Double (`0.0` – `1.0`) | `1.0` | Volume multiplier for in-world station sounds. |
| `sound.sessionVolume` | Double (`0.0` – `1.0`) | `1.0` | Volume multiplier for local spinning and weaving cues. Sound is never required to succeed. |

### `[focus]`

| Key | Type / Allowed Values | Default | Effect |
| --- | --- | --- | --- |
| `focus.focusCameraMode` | Enum: `CINEMATIC`, `REDUCED_MOTION`, `STATIONARY` | `CINEMATIC` | Camera framing when focusing a station (`CINEMATIC`: gentle glide; `REDUCED_MOTION`: snap without glide; `STATIONARY`: keep player camera). |
| `focus.handVisibility` | Enum: `HANDS_AND_TOOLS`, `TOOLS_ONLY` | `HANDS_AND_TOOLS` | Visible operator limbs in station focus. |
| `focus.showFocusHints` | Boolean (`true` / `false`) | `true` | Show contextual one-line action hints during station focus. |
| `focus.holdToRepeatWeaving` | Boolean (`true` / `false`) | `true` | Allow holding or toggling Repeat on the loom for established plain rows. |
| `focus.dragSensitivity` | Double (`0.25` – `3.0`) | `1.0` | Multiplier for drag/draw gestures in focus view. |
| `focus.cameraFovDampening` | Boolean (`true` / `false`) | `true` | Slightly calm FOV transitions inside station focus. |
| `focus.targetAssistMargin` | Double (`1.0` – `1.75`) | `1.0` | Interactive target hitbox generosity multiplier inside station focus. |
| `focus.lastWeavePattern` | String | `""` | Remembered last selected weaving pattern recipe ID. |
| `focus.lastWeaveStyle` | String | `"tabby"` | Remembered last selected weave style (`tabby`, `twill`, `herringbone`). |

### Related client files & keybinds

* **Key bindings:** Stored in Minecraft's standard `options.txt` under category `Immersive Wool` (`focus_*` hands-on workshop bindings plus legacy `Card / Feed`, `Shuttle Left/Right`, `Pack`, `Work`, `Help`).
* **Local session history:** Stored in `config/immersive_wool-history.json` (most recent `16` completed sessions, informational only).
