# Accessibility and Controls

Immersive Wool's spinning and weaving sessions are designed to be comfortable across different input setups, timing preferences, and visual/audio needs. Every accessibility setting is purely presentation or timing comfort — **you can always earn a full 100 score and the maximum 25% bonus wool** regardless of which accessibility mode you choose.

## Opening the Accessibility screen

You can reach the **Accessibility** screen in three ways:
1. Open **Woolworker's Notes** (or click the **`?`** button on any station) and click **Accessibility** in the top-right corner.
2. From a live spinning or weaving session, press **`H`** (Help and pause) to pause the session safely, then click **Accessibility** inside the guide. When you return, the session resumes cleanly after a brief count-in.
3. From Minecraft's **Mods -> Immersive Wool -> Config** menu (or by editing `config/immersive_wool-client.toml`).

## Key bindings

Rebind any key under **Options -> Controls -> Key Binds -> Immersive Wool** (or click **Key Binds...** right inside the Accessibility screen):

| Keybind | Default | Context | Action |
| --- | --- | --- | --- |
| **Card / Feed (hold)** | `Space` | Spinning Wheel session | Hold to card fibers, then hold to feed/raise tension and release to ease off (or press to toggle in `TOGGLE` mode). |
| **Send shuttle from the left** | `A` | Weaver's Loom session | Send shuttle from the left side when prompted. |
| **Send shuttle from the right** | `D` | Weaver's Loom session | Send shuttle from the right side when prompted. |
| **Pack the row** | `Space` | Weaver's Loom session | Beat the row into place at the marker. |
| **Work (reduced input)** | `W` | Weaver's Loom session | Single-key weaving action (performs whichever shuttle or pack window is open). |
| **Help and pause** | `H` | Any station GUI | Opens Woolworker's Notes; pauses an active session. |
| **Focus: Primary Action** (`focus_primary`) | `Space` | Station focus | Seat materials, brush carders, push wheel rim, catch/rejoin end, throw shuttle, dunk wool, hang/take rack lane. |
| **Focus: Secondary Action** (`focus_secondary`) | `R` | Station focus | Roll aligned rolag onto distaff, pull beater / roll cloth, lift bundle to drain rim, take all ready lanes. |
| **Focus: Draw Out / Shed / Lane Up** (`focus_out`) | `W` | Station focus | Draw drafting strand outward, lift/close heddle shed, or select upper rack lane. |
| **Focus: Feed In / Beater / Lane Down** (`focus_in`) | `S` | Station focus | Ease thread toward bobbin, pull beater reed forward, submerge wool, or select lower rack lane. |
| **Focus: Left Stroke** (`focus_left`) | `A` | Station focus | Adjust wheel draw left or throw shuttle from the left. |
| **Focus: Right Stroke** (`focus_right`) | `D` | Station focus | Adjust wheel draw right or throw shuttle from the right. |
| **Focus: Repeat Plain Rows** (`focus_repeat`) | `F` | Station focus | Hold or toggle repeat for straightforward plain loom passes or steady wheel drafting. |
| **Focus: Swap / Stage Dye** (`focus_swap`) | `Q` | Station focus | Rest/pick up carders, swap contrasting accent shuttle, or stage/clear rim dye cup preview. |
| **Focus: Pattern Book** (`focus_book`) | `B` | Weaver's Loom focus | Open the Pattern Book drawer (`Tabby`/`Twill`/`Herringbone` weave and grade mixing). |
| **Focus: Switch Station** (`focus_switch_station`) | `Tab` | Station focus | Hop to an adjacent workshop station. |
| **Focus: Cycle Camera Mode** (`focus_camera_mode`) | `V` | Station focus | Cycle `Cinematic` / `Reduced Motion` / `Stationary` view mode. |
| **Focus: Classic Menu** (`focus_classic_menu`) | `G` | Station focus | Open the classic container screen directly from focus. |

> **Conflict contexts:** Spinning, weaving, and station focus keybinds use separate Forge conflict contexts (`SPINNING`, `WEAVING`, `FOCUS_CONTEXT`), so shared keys like `Space`, `A`, `D`, and `W` never cause keybind conflict warnings. Note that losing window focus automatically releases held controls so tension never runs away if you alt-tab.

## Input and control options

| Setting (`immersive_wool-client.toml`) | Default | Options | What it does |
| --- | --- | --- | --- |
| **Card/Feed** (`controls.holdMode`) | `HOLD` | `HOLD` / `TOGGLE` | In `HOLD` mode, keep `Card / Feed` held to comb or raise tension. In `TOGGLE` mode, press once to start carding/feeding and press again to stop — no sustained holding needed. |
| **One-key weaving** (`controls.singleActionWeaving`) | `false` (`Off`) | `On` / `Off` | Uses a single `Work` key (`W`, or left-click the `Work` button) for both sending the shuttle in the correct direction and packing the row. Timing windows and max score stay identical. |
| **Mouse controls** (`controls.mouseControls`) | `true` (`On`) | `On` / `Off` | Enables large clickable controls: click/hold anywhere on the Spinning Wheel panel for `Card / Feed`, click the loom's `Left`/`Pack`/`Right` (or `Work`) buttons, or **right-click** inside the loom panel to `Pack`. Keyboard controls always remain active. |

## Timing assistance and Relaxed mode

Immersive Wool separates client requests from the server's cap so multiplayer servers stay balanced while players get generous comfort options:

| Setting | Client (`immersive_wool-client.toml`) | Server Cap (`immersive_wool-server.toml`) | Effect |
| --- | --- | --- | --- |
| **Requested assist** (`assistance.requestedAssist`) | `1.0` (`1.00–1.50`) | `accessibility.maxTimingAssist` (default `1.5`) | Broadens the spinning target band (`×a`) and falloff (`×a`), slows tension rise/fall (`÷a`) and band drift (`×a` waypoint interval), and widens weaving windows and perfect zones (`×a`). |
| **Relaxed mode** (`assistance.relaxedMode`) | `false` (`Off`) | `accessibility.allowRelaxedMode` (default `true`) | Automatically requests the server's maximum allowed `maxTimingAssist` without adjusting sliders manually. |

* **How approval works:** Whenever you open a station or close the Accessibility screen, your client sends its assistance request to the server. At Start, the server takes `min(max(requestedAssist, API_providers), maxTimingAssist)` and snapshots it into the job.
* **No penalty:** Assistance never reduces yarn yield, yarn grade caps, weaving score caps (`100`), or the `25%` bonus wool cap. When assist > `1.00`, sessions display `Assist x1.xx` at the bottom of the panel. The Accessibility screen also displays the server's current `maxTimingAssist` cap and whether `Relaxed mode` is allowed.

## Visual, motion, and audio options

| Setting (`immersive_wool-client.toml`) | Default | Range / Type | What it does |
| --- | --- | --- | --- |
| **High contrast** (`presentation.highContrast`) | `false` | `On` / `Off` | Uses dark, high-contrast panel/slot/button artwork and bright text; timing zones use distinct hatched patterns and icons rather than relying solely on color. |
| **Marker size** (`presentation.markerScale`) | `1.0` | `1.0–2.0` | Scales timing/target markers (`x1.0` to `x2.0`). |
| **Reduced motion** (`presentation.reducedMotion`) | `false` | `On` / `Off` | Stops decorative spinning wheel/treadle rotation, carder sweeping, shed separation, beater travel animations, and recipe ingredient cycling in the guide. Essential timing markers (`needle`, `target band`, cloth/shuttle state) stay clear and responsive. |
| **Hints** (`presentation.showHints`) | `true` | `On` / `Off` | Displays teaching explanations (`Combing the fibres straight`, `The shed is the opening between the threads...`) during sessions. |
| **Station sounds** (`sound.stationVolume`) | `1.0` | `0.0–1.0` | Volume multiplier (`0%–100%`) for in-world station sounds (water sloshing, fleece rustling, wood clicks, finished chime). |
| **Session cues** (`sound.sessionVolume`) | `1.0` | `0.0–1.0` | Volume multiplier (`0%–100%`) for local spinning and weaving audio cues. Audio cues are optional — all gameplay cues are also drawn visually with text labels. |

## Free Practice mode and Result History

* **Practice mode:** Open **Woolworker's Notes** (or run `/immersivewool practice spinning` or `/immersivewool practice weaving`) and click **Practise spinning** or **Practise weaving**. Practice runs the exact real simulation, current client control settings (`TOGGLE`, `One-key weaving`, `Mouse controls`), and server-approved assistance at zero material/tool cost — producing no items, events, or advancements.
* **Local Result History:** Your last `16` completed spinning and weaving scores are stored locally in `config/immersive_wool-history.json` and viewable on the **Your results** tab inside Woolworker's Notes.

## Hands-On Focus Camera & Controls

| Option | Default | Effect |
| --- | --- | --- |
| **Workshop View** (`focus.focusCameraMode`) | `CINEMATIC` | `CINEMATIC` glides smoothly into task shots; `REDUCED_MOTION` snaps without gliding; `STATIONARY` keeps your player view untouched with the exact same interactions. Tight rooms fall back cleanly to compact/player view without hiding walls. |
| **Workshop Hands** (`focus.handVisibility`) | `HANDS_AND_TOOLS` | Show first-person workstation-aligned working & supporting hands (`HANDS_AND_TOOLS`), or hide bare hands while keeping tools/materials (`TOOLS_ONLY`). |
| **Focus Hints** (`focus.showFocusHints`) | `true` | Displays subtle one-line action hints and hover labels in focus. Turn `Off` to read every state purely from the fleece, slack bow, slipped end, shed opening, and dye color. |
| **Repeat Plain Rows** (`focus.holdToRepeatWeaving`) | `true` | Allows holding or toggling `Repeat` (`F`) on established plain loom rows (automatically pauses for accent shuttle swaps, short-pass gaps, or final roll-up). |
| **Drag Sensitivity / Target Generosity** | `1.0` / `1.0` | Scales carding/draw drag sensitivity (`0.25–3.0`) and expands interactive station target hitboxes (`1.0–1.75`). |
| **Keyboard-only & Classic Menu** | Always supported | Every focus gesture has remappable keys (`Space`, `R`, `W/A/S/D`, `Q`, `B`, `F`, `Tab`, `V`, `G`); `Sneak + empty hand` or `G` opens the classic container menu anytime. |
