# Mantah Corp Climate Dome System: Technical Design (Draft 2, revised with owner decisions)

Minecraft 1.21.1, NeoForge 21.1.267, Java 21, GeckoLib 4.9.5.
Baseline: `main` @ `c10632bd793ebb084855bb5f0d290661e97ad620`. Work branch: `Dome-Branch` (the only branch used for Climate Dome work; `main` is never modified).

**Status of this document:** design for review. Commits to this branch so far are documentation only: no Java code, assets, textures, models or existing functionality were changed. Nothing below is Implemented, Compiled, Tested in-game or Confirmed working. Where a statement relies on knowledge that could not be verified against the actual build, it is marked *(to verify)*.

## 0. Changes made to Draft 2 in this revision

Draft 2 is preserved in full. These are the only edits, made to apply the owner's decisions and to fix inconsistencies. Nothing was silently dropped.

| # | Change | Where |
|---|--------|-------|
| 1 | Work branch is `Dome-Branch`. `feature/climate-domes` is not used. The "branch does not exist / no write access" statements are removed (the owner resolved the GitHub 403 and created the branch). | Header, section 2 |
| 2 | Old Security Monitor, Control Station and Security Camera features are to be **removed**, not just hidden. This replaces the Draft 2 "hide from creative tab" approach. | Sections 2, 3.1, 4, 13, 15 |
| 3 | Phase numbering fixed. Draft 2 mixed "phase 0" and "phase 1" for housekeeping. Housekeeping is now phase 0, the sky prototype is phase 1 (the gate), and later phases shift accordingly. | Sections 12, 13, 14 |
| 4 | CI trigger facts corrected against the actual `build.yml` (pull requests run the build; pushes to `Dome-Branch` alone do not). | Section 3.2 |
| 5 | Construction budget, one-dome-first, no global weather/time changes, performance rules, no unverified compatibility claims and cosmetic-by-default effects are restated as explicit decisions. | Section 2 |
| 6 | **Owner decisions recorded (revision 2):** removing the camera system and camera-based escape detection is accepted provided the dome has its own independent escape detection; leftover monitors, control stations and cameras in existing worlds become air on load, with no placeholder blocks; the migration must not crash or corrupt chunks. | Sections 2, 3.1, 9 |
| 7 | Section 3.1 replaced: the legacy-removal dependency audit is now complete for the Java sources and resources listed there, with findings, a migration design and an implementation plan. Nothing has been removed or implemented. | Section 3.1 |
| 8 | Correction: the three legacy items are currently listed in the creative tab (`ModItems`), not hidden. | Section 3.1 |
| 9 | `onRemove` signature note: the existing `SecurityCameraBlock` already overrides `onRemove(BlockState, Level, BlockPos, BlockState, boolean)` in this project's source, so the signature is present for this target. Runtime behaviour for explosions and pistons is still to be tested. | Section 8 |

## 1. Status vocabulary

Every feature in later status reports carries exactly one of these labels:

| Label | Meaning |
|-------|---------|
| Implemented | Code written and pushed. Nothing else is implied. |
| Compiled | CI built a JAR from it. Says nothing about runtime behaviour. |
| Tested in-game | You (or I, if I ever get a runnable client) ran it and recorded what happened. |
| Confirmed working | Passed the written test case on the agreed test matrix, with results recorded. |

The development sandbox has no network and no Minecraft client, so "Compiled" is reachable through CI. "Tested in-game" and above depend on the owner running the checklists and sending results. A successful compilation never counts as a working feature. A JAR from an earlier build is never presented as a new build.

## 2. Decisions taken as given

- Branch from `main`; develop only on `Dome-Branch`. Do not use or create `feature/climate-domes`. Do not modify `main`. Do not merge the PR without the owner's approval.
- **Legacy security features (Security Monitor, Control Station, Security Camera):** removed, not hidden. Removing the Security Camera system and its camera-based escape detection is accepted, provided the dome system implements its own independent dinosaur escape detection. Leftover blocks of these types in existing worlds turn into air when the world loads, with no inert placeholder blocks left behind, and the migration must not crash a world or corrupt chunks. No new feature depends on the old camera system: dome observation, escape detection and the tablet all use the dome system (section 3.1, section 9).
- Existing dinosaur tracking, collars, BRADs, drones, radar/tracking map and Command Tablet functionality remain completely unaffected. BRAD and drone behaviour is not modified by this feature.
- **Global weather and time are never modified.** Climate exists only inside the dome. Outside and above the dome the sky, global weather, time and biome stay vanilla.
- **Cosmetic by default.** The first release is cosmetic: sky, fog, clouds, weather and ambience. Climate effects on players and dinosaurs have no gameplay effect by default.
- **One fully functional dome first**, with an architecture (data keyed by id) that can be extended to multiple domes later.
- **Construction budget:** configurable, starting at approximately 50 to 100 blocks per tick (not 1,000). Performance is measured before any increase.
- **Performance:** no unnecessary continuous world scans or expensive per-tick or entity operations.
- **Compatibility:** no claim of VulkanMod or shader-pack compatibility until actually tested.
- **Localized sky prototype is a strict development gate.** No dome generation (or other later-phase code) begins until the interior/exterior climate transition has been demonstrated in-game.
- Observation display is an optional dome feature, not a return of the old monitors.
- 3D model work comes after the climate system is stable and does not delay it.
- The removal of unrelated working systems is out of scope. Changes stay isolated.

## 3. Audit findings that shape the design

Read in full during the audit: CommandTabletScreen, CommandTabletItem, ModCommands, ModBlocks, ModItems, MantahCorpTechnology, ClientRegistration, PaddockSavedData, PaddockEscapeMonitor, TrackingScreen, TrackingTagItem, JurassicRebornBridge, BradEntity, CaptureDroneEntity, build.gradle, neoforge.mods.toml, build.yml, validate_project.py. Additionally read for the legacy-removal audit (section 3.1): the four block classes, SecurityCameraScreen, SecurityMonitorScreen, ControlStationScreen, ContainmentControllerItem, PaddockPerimeterToolItem, BradBeaconItem, DinosaurSelectionScreen, ModEntityEvents, `en_us.json`, and the repository's block/item models, blockstates, loot tables and several recipes.

### Tablet and commands

- The tablet is one vanilla `Screen`, fixed 500x310 panel, no tabs, widgets rebuilt by `clearWidgets(); init()`. The panel is full, so climate needs its own screen reached from the header, the same way TrackingScreen is reached.
- The tablet controls everything through `/mctech ...` commands sent with `connection.sendCommand`. There is no networking layer: no payloads, no `RegisterPayloadHandlersEvent` use.
- No `/mctech` subcommand has `.requires(...)`; ownership is checked per entity inside handlers. Climate commands need real permission checks.
- There are no mixins and no mixin config.

### Persistence

`PaddockSavedData` is a per-level `SavedData` with Factory and NBT load/save. Domes follow the same pattern in a separate file so nothing existing can be corrupted.

### Tracking and observation data

- A collar is a name marker `[MC TRACKED]|mode|originalName` in the entity's synced custom name. TrackingScreen queries loaded client entities within 96 blocks once per second, only while open.
- JurassicRebornBridge is reflection-only. `scanReport` reads species (`getDinosaur().getFormattedName()`), growth stage, age, sleeping state and health. Health and max health are vanilla `LivingEntity` values, which the server syncs to clients. Species, growth and age come from Jurassic Reborn methods called reflectively; whether they return data on the client side is unverified because Jurassic Reborn is not a compile dependency.

### Existing systems the dome must not disturb

- `PaddockEscapeMonitor` runs every 100 ticks per registered Security Camera block and needs those blocks as sensors. It is part of the legacy removal (section 3.1). The dome supplies its own escape detection (section 9) with no dependency on it.
- `CaptureDroneEntity` moves captured dinosaurs with `setPos` after `noCollision` checks; BRAD navigation uses ground pathfinding with a low hitbox. Dome shell, entrances and airlocks must leave passable, collision-free openings or these systems stall at the door.
- BRAD and drone entities do their work server-side; the dome adds no per-tick work to them and does not touch their classes.

### 3.1 Legacy security feature removal: audit, migration design and plan

**Owner decisions (recorded):**

1. Removing the Security Camera system and its camera-based escape detection is accepted, provided the Climate Dome system implements its own independent dinosaur escape detection.
2. Dinosaur tracking, collars, BRADs, drones and the tablet must remain completely unaffected.
3. The dome architecture must not introduce any dependency on the old camera system.
4. Leftover Security Monitor, Control Station and Security Camera blocks turn into **air** when an existing world loads. No inert placeholder blocks.
5. The migration must be handled safely: existing worlds keep loading with no crashes or corrupted chunks.
6. The dependency audit is completed before any removal code is written; unrelated working systems are not removed or rewritten; changes stay isolated and are tested carefully.

**Terminology assumption.** The code contains no "keyboard" block. The closest match is the Security Control Station (`security_control_station`, item name "Mantah Corp Drone Control Station"), which opens a mouse-operated drone control grid linked to a monitor. This design treats "keyboard" as that block. Confirmation requested (open question 2).

**Scope: what is removed**

| Item | Where it lives |
|------|----------------|
| Blocks and items `security_monitor`, `security_control_station`, `security_camera` | `ModBlocks`, `ModItems` (registrations and creative-tab entries; the three items are currently visible in the tab, not hidden) |
| Block classes | `SecurityMonitorBlock`, `SecurityControlBlock`, `SecurityCameraBlock` |
| Screens | `SecurityMonitorScreen`, `ControlStationScreen`, `SecurityCameraScreen` |
| Camera-based escape alerts | `PaddockEscapeMonitor` (whole class) |
| Camera registry | `PaddockSavedData`: `cameras` set, `registerCamera`, `unregisterCamera`, `getCameras`, `findPaddockForCamera`, and the `cameras` entries in `load` and `save` |
| Resources | blockstates, block models and item models for the three blocks; loot table and recipe for `security_camera`; six language keys |
| Validator | `validate_project.py` currently requires the `security_camera` block and item language keys |

**Not removed (outside the owner's list):** the Park Emergency Control Panel (`emergency_control_panel`, independent redstone lockdown block), the BRAD charging dock, and the Paddock Perimeter Tool and its saved paddock polygons (see open question 1).

**Dependency audit findings**

| System | Finding |
|--------|---------|
| `BradEntity` | Uses `ModBlocks.BRAD_DOCK` only. No reference to the monitor, control station, camera, `PaddockSavedData` or `PaddockEscapeMonitor`. No dependency. |
| `CaptureDroneEntity` | No `ModBlocks` or security references. No dependency. |
| Command Tablet (`CommandTabletItem`, `CommandTabletScreen`) | The item uses only `ModBlocks.BRAD_DOCK`. The screen only opens `TrackingScreen` and `DinosaurSelectionScreen` and sends `/mctech` commands. No monitor, control station or camera references. No dependency. |
| `ModCommands` | No references to the removed classes. The commands `recalldrones` and `dronegoto`, which the Control Station screen also sends, are used by the tablet and **stay**. |
| Tracking and collars (`TrackingScreen`, `TrackingTagItem`) | Use only the name marker and `JurassicRebornBridge`. No dependency. The code has no separate radar class; the radar/tracking map is `TrackingScreen`. |
| `ContainmentControllerItem`, `DinosaurSelectionScreen`, `BradBeaconItem` | No references to removed classes or blocks. |
| `ClientRegistration`, `MantahCorpTechnology`, `ModEntityEvents` | `ClientRegistration` registers only the BRAD and drone renderers; none reference removed classes. The `MantahCorpTechnology` constructor registers the blocks/items registries only, with no block entity registrations. |
| Control Station functions | Its two actions, "recall all drones" and "send squads to a position", are already available on the tablet ("Recall drones", "Move drones to aimed block"). Removing it loses no unique capability. |
| Security Monitor | Read-only telemetry of BRADs and drones in range. It writes nothing. |
| Security Camera | `SecurityCameraScreen` is read-only. The camera registry in `PaddockSavedData` is read and written only by the camera block, `PaddockEscapeMonitor` and the paddock lookup used by the monitor. |
| Block entities and block states | No `BlockEntity` classes or registrations exist for the removed blocks, and they have no block-state properties. No block-entity migration is needed. |
| Recipes | Of the removed content only `security_camera` has a recipe. The recipes read (command tablet, BRAD dock, emergency panel, perimeter tool) use vanilla ingredients only. Recipes for the beacon, controller and tracking tag have not been opened yet. |
| Textures and models | The only mod-owned block texture is `brad_dock.png`, used by the retained dock. The retained emergency panel model uses a vanilla texture. No texture is shared with the removed blocks. |
| CI | `build.yml` runs `validate_project.py`, which requires the `security_camera` language keys, so the validator must change in the same commit as the language file or CI fails. |
| **Paddock Perimeter Tool (logical dependency found)** | `PaddockSavedData` paddock polygons are written only by this tool and read only by the camera escape monitor. After removal the tool would define boundaries nothing reads, and its activation message tells the player that security cameras can detect escapes. This is not touched by the removal. Decision requested (open question 1). |

**Audit status.** Complete for all Java sources under `com.mantahcorp.technology`. Not yet read: `README.md`, `CHANGELOG.md`, `BUILD_STATUS.md`, `TEST_CHECKLIST.md` (they will need wording updates), the nested `MantahCorpTechnology/.github` directory, the three recipes named above, and the three removed blocks' own blockstate and model files (they are deleted, not depended on). These are checked when the removal change is prepared. `JurassicRebornBridge` was read in the earlier audit, not re-read for this one.

**Persistent data that mentions the removed features**

1. Chunk block palettes containing `mantahcorptech:security_monitor`, `security_control_station` or `security_camera`.
2. Item stacks of those three items: player inventories, chests, ender chests, item frames and dropped items.
3. The `mantahcorp_paddock_security` saved data: a `cameras` list of positions.
4. Nothing else: no block entities, and BRAD/drone data contain only a dock position (the dock is retained).

**Migration design: blocks become air, no placeholders**

- **Preferred, "unregister" (Option A).** Remove the three block and item registrations and all their resources, so nothing of them remains in the game. Minecraft and NeoForge are expected to read unknown block ids in chunk data as air and unknown item stacks as empty, with warnings in the log. **This behaviour is expected but not verified for this NeoForge version.** The legacy-world test (case 10) is the proof; until it passes, nothing is called safe or working.
- **Fallback only if the test fails or a registry warning blocks world loading, "self-erasing shim" (Option B).** Keep the three registrations for one release with no tab entry, recipe, GUI or behaviour, and add a server-side chunk-load hook that replaces any of them with air. To stay cheap it checks each chunk section's palette first and scans blocks only in sections that contain a legacy state, and replaces without neighbour updates or drops. Registrations are removed in the following release. This would keep registry entries for one release, so it is used only if Option A fails and only with the owner's approval.
- **Saved data.** `PaddockSavedData.load` ignores the legacy `cameras` key and `save` stops writing it. The paddock polygons are untouched. This loss is permanent once a world is saved, so the owner backs up any world before testing, and rollback is "revert the change and restore the backup".
- **Rule:** Option A first, test, and Option B only on a recorded failure.

**Implementation plan (not started; waits for the owner's approval of this plan)**

Isolated, separately revertible commits on `Dome-Branch`, none touching BRAD, drone, tablet, tracking or collar code:

- **R1.** Delete `PaddockEscapeMonitor`; remove the camera registry from `PaddockSavedData` (ignoring the legacy key on load).
- **R2.** Remove the three block classes, three screens, three item registrations, three block registrations and their tab entries from `ModBlocks` and `ModItems`.
- **R3.** Remove the matching blockstates, block models, item models, `security_camera` loot table and recipe, and the six language keys; update `validate_project.py` in the same commit.
- **R4.** Update `README.md`, `CHANGELOG.md`, `BUILD_STATUS.md` and `TEST_CHECKLIST.md` after reading them.

Files that must not change in this work: `BradEntity`, `CaptureDroneEntity`, `ModEntities`, `ModEntityEvents`, `ModCommands`, `CommandTabletItem`, `CommandTabletScreen`, `TrackingScreen`, `TrackingTagItem`, `ContainmentControllerItem`, `DinosaurSelectionScreen`, `BradBeaconItem`, `ClientRegistration`, `MantahCorpTechnology`, `JurassicRebornBridge`, the BRAD dock and emergency panel blocks and their resources.

After R1 to R3, CI can reach "Compiled" at best. "Tested in-game" requires the owner to run case 10.

**Sequencing consequence.** Once the removal ships, no automatic escape alerts exist anywhere until dome-native detection ships (section 9, phase 4), and afterwards alerts cover dome interiors only. Existing paddocks outside domes get none unless a later decision adds it. The owner accepted this. Open question 3 offers delaying the camera removal until dome detection ships.

**Open questions**

1. The Paddock Perimeter Tool and saved paddock polygons lose their only consumer. Default: leave them untouched for now and fix the tool's wording later. Alternatives: remove them, or repurpose them. Which?
2. Confirm that "keyboard" means the Security Control Station block.
3. Default: remove the camera system in phase 0 as planned, accepting the gap until dome detection ships. Alternative: delay the removal until dome detection is ready.

### 3.2 Build and CI (verified against the repository)

- NeoGradle userdev 7.1.38, Gradle 9.2.1, Java 21, GeckoLib 4.9.5 from the Modrinth maven.
- `MantahCorpTechnology.java` on `main` still calls `GeckoLib.initialize()`. The CI workflow runs `sed -i '/GeckoLib/d'` on that file before building, which deletes **every line containing "GeckoLib"** in that file, then fails if `GeckoLib.initialize` remains. A local build of the raw source therefore differs from CI. The CI step is left as-is and mirrored locally. Rule for this project: do not add new lines containing "GeckoLib" to `MantahCorpTechnology.java`, because CI would delete them. Fixing the underlying issue properly is a separate decision for the owner.
- **Workflow triggers (`.github/workflows/build.yml`):** `pull_request` runs when changed paths include `MantahCorpTechnology/**` or the workflow file. `push` runs only for `main` and three older named branches (`security-stations-and-performance`, `lightweight-park-security-systems`, `paddock-escape-alerts-release`), also path-filtered. `workflow_dispatch` is enabled. So `Dome-Branch` gets CI builds through its draft PR (and by manual dispatch), but a plain push to `Dome-Branch` with no open PR does not trigger a build. The workflow is not edited without the owner's approval.
- The workflow validates resources with `validate_project.py` and then builds `mantahcorptech-0.1.0-alpha1.jar`, uploaded as an artifact (30-day retention). Because the version string is fixed, every build produces the same file name. Reports therefore cite the CI run and commit SHA for a JAR, never the file name alone, so an old JAR cannot be mistaken for a new one.
- `validate_project.py` checks lang keys, texture references and bone names. It is extended for new content and updated for the legacy removal.
- `BUILD_STATUS.md` says an in-game launch was never completed. That may be stale, but it means no in-game test of the existing mod is on record, so a baseline in-game check is needed before attributing any bug to new code.

## 4. Architecture

New packages, none touching existing classes except the listed registration points:

- `dome`: `DomeData`, `DomeSavedData`, `DomeManager` (server), shape maths shared by client and server.
- `dome.climate`: `ClimatePreset`, `ClimateSettings`, resolved `ClimateState`.
- `dome.build`: `DomeShape`, `DomeBuildPlan`, `BuildJob`, `BuildJournal`.
- `dome.block`: custom shell blocks and airlock doors (section 8).
- `network`: S2C state payloads.
- `client.climate`: `ClientDomeCache`, `ClimateBlend`, sky/fog/cloud/weather hooks, ambient sound.
- `client.observation`: holographic panels.
- `client.ClimateControlScreen`: tablet screen.

Existing files that change (small): `ModBlocks`, `ModItems` (add dome items; remove the three legacy items and blocks per section 3.1), `MantahCorpTechnology` (register new registries and payloads), `ModCommands` (new dome branch), `CommandTabletScreen` (header tabs), `ClientRegistration`, `en_us.json`, `validate_project.py`. The legacy removal additionally touches the classes and resources listed in section 3.1.

## 5. Data model and persistence

Per-dimension `DomeSavedData`, id `mantahcorp_climate_domes`, with a `dataVersion` integer for later migrations. It is independent of `PaddockSavedData`. Per dome:

- `id` (UUID), `name`, `owner` (UUID), `centre` (base-centre BlockPos), `radius`, `height`.
- `status`: PLANNED | BUILDING | PAUSED | READY | FAILED.
- `active` (climate on/off), `observation` (on/off).
- `preset` plus settings: temperature offset, humidity, cloud density, cloud speed, precipitation intensity, fog density, sky tint, light level, lightning rate. Each is clamped on load and on set.
- `changedAt` (game time of the last climate change), `previousPreset` (for transitions).
- Integrity: `expectedShellBlocks`, `missingShellBlocks`, and a per-chunk damage map (chunk position to missing count). Individual missing positions are recorded only up to a cap of 4,096; beyond it, repair works from the chunk map (section 8).

Rules: domes may not overlap; Overworld only in the first release (the sky hooks target that dimension); one dome per dimension in the first release (cap of 1). Domes are stored by id, so the cap can be raised later without a data migration.

## 6. Geometry

A dome is a spherical cap/ellipsoid sitting on a foundation ring: base radius R, height H, with H between 8 and R (hemisphere is the maximum). Interior test for a point p relative to the centre:

`(x/Ri)^2 + (z/Ri)^2 + (y/Hi)^2 <= 1 and y >= 0`, where `Ri = R - 1` and `Hi = H - 1`.

The same function runs on the client for rendering and on the server for gameplay, so they cannot disagree.

Suggested limits to start from: R 16 to 64 (default 32), H 10 to R (default 24). The shell is one block thick plus rib thickening, roughly 2 pi R^2 positions before ribs: about 6,400 at R=32 and about 25,700 at R=64. Both are manageable with a per-tick budget.

## 7. Rendering design (the hard part)

### 7.1 How a localized sky can work

Minecraft draws the sky as a camera-relative background, once per frame, using whatever the level reports for sky colour, fog, clouds, rain and time. It has no notion of regions. A localized sky is therefore a function of the camera position: each frame the client computes a blend weight `w` in [0,1] from the camera position against the cached domes, and every sky-related input is interpolated between vanilla and the dome's resolved climate by `w`.

- `w = 0` outside and above the dome, always. `w` rises only as the camera crosses the shell or airlock threshold and reaches 1 a few blocks inside.
- Smoothing: a time-based ease (about 1 to 2 seconds) on top of the geometric weight, so walking in and out never snaps, and a preset change inside the dome cross-fades over several seconds using `changedAt`.
- **Non-negotiable guarantee:** with `w = 0` every hook returns immediately and takes the vanilla path with no changed value. This is what keeps the outside sky completely normal, and it is the first thing the prototype must prove. Global weather and time are never written to.

### 7.2 Layer A: drive the inputs vanilla already reads

Blend sky colour, fog colour and fog start/end, cloud colour, rain and thunder level, sun/star brightness, sky angle (for a locked time of day, e.g. permanent midday for Desert), and lightmap sky light. This layer uses no custom geometry and no GL calls, so it is renderer-agnostic and is the part most likely to survive shader packs and alternative renderers (not claimed until tested).

### 7.3 Layer B: custom drawing inside the dome

- **Precipitation.** Vanilla draws rain and snow only where the heightmap shows open sky above the column. A glass dome blocks that, so vanilla will draw nothing under it regardless of settings *(to verify in-game)*. Dome rain and snow therefore need our own renderer: instanced quads/streaks distributed in a volume around the camera, clipped to the dome interior, with intensity, wind and speed from the climate.
- **Clouds.** Vanilla clouds sit at a fixed world height and would be visible through the shell. Inside the dome, vanilla clouds are suppressed and a dome-specific layer is drawn below the dome ceiling, clipped to the interior, with its own colour, density and drift.
- **Lightning and thunder.** Sky flash (a Layer A brightness pulse), plus real `LightningBolt` entities spawned server-side inside the dome as visual-only by default so they cannot start fires or kill animals (configurable).
- **Haze and dust.** Heat shimmer and dust for Desert, mist for Tropical/Rainforest, as fog-density modulation plus sparse particles, not as dense particle clouds.
- **Sound.** Rain, wind and thunder ambience, volume scaled by `w`.

### 7.4 Hooks, and why the prototype comes first

NeoForge exposes overridable `renderSky`, `renderClouds`, `renderSnowAndRain`, `tickRain` and `adjustLightmapColors` on `DimensionSpecialEffects` (confirmed in the 1.21.x NeoForge javadocs), plus fog-colour and render-stage events. Two risks: those methods are per-dimension, so using them means decorating the Overworld effects object, which can conflict with other mods that replace it (sky/cloud mods such as Cirrus); and some inputs (raw sky colour, cloud colour) may have no event, in which case a small mixin would be the fallback. Mixins work without a refmap on NeoForge 1.21.1 because runtime names are Mojang's, but they add conflict risk with Sodium-class mods.

Order of preference: (1) events and the effects-decorator delegating to the previous effects object; (2) mixins only for inputs that have no other way in. The prototype tests each input individually and records which hook worked.

### 7.5 VulkanMod and shader packs

From current listings: the original VulkanMod is Fabric/Quilt; unofficial NeoForge ports exist ("VulkanMod NeoForge" 0.5.x and "VulkanMod Reforged" 0.3.x alpha, both for 1.21.1). Their own notes say mods that make direct OpenGL calls may crash, and shader support is still in development.

Design rules that follow: no direct GL calls; no custom core GLSL shaders; custom drawing only through vanilla `RenderSystem`, `Tesselator`/`BufferBuilder`, `RenderType` and vanilla `ShaderInstance`s. Iris and shader packs generally replace sky/cloud/weather programs, so Layer B may be bypassed or look different under a pack; Layer A should carry over. **No compatibility with any renderer or shader pack is claimed until it is tested;** the matrix is in section 12. A config switch disables Layer B for troubleshooting.

### 7.6 Visible limits

- From outside, you look through the glass and see the normal sky, not the dome's sky. That follows from "outside stays normal"; an interior backdrop would be a later option.
- Per-dome grass and leaf tinting is not planned: it needs chunk-tint hooks and mass re-meshing.

## 8. Dome generation

**Why native.** No known NeoForge 1.21.1 mod generates climate-dome shells, and general-purpose builders (WorldEdit-style) would add a heavy dependency without helping with preview, rollback or integrity.

**Custom blocks, because integrity needs them.** To report dome integrity without scanning the world, the shell uses mod blocks that notify the dome manager when removed through `onRemove`, which is expected to also cover explosions and pistons *(to verify in-game)*. The existing `SecurityCameraBlock` already overrides `onRemove(BlockState, Level, BlockPos, BlockState, boolean)` in this project's source, so the signature is present for this target; the existing camera block is itself being removed, and the dome shell does not reuse it. Planned blocks: structural frame (reinforced metal look), dome panel (translucent glass look), foundation ring, airlock frame. Textures are generated procedurally and checked by `validate_project.py`; visual quality can only be judged by the owner in-game.

**Algorithm.** A `DomeBuildPlan` enumerates shell positions from the shape function (no big list in memory), tags each as panel, rib, foundation or entrance, and a `BuildJob` places a fixed number of blocks per tick in chunk-column order. **The default is 50 to 100 blocks per tick** (configurable, with a hard cap), measured and tuned in testing before any increase. At that rate the bare shell takes roughly 3 to 6 seconds at radius 32 and 13 to 26 seconds at radius 64, with ribs and foundation adding some. If a needed chunk is not loaded, the job pauses and resumes rather than force-loading chunks.

**Safety and rollback.**

- The journal records each position's previous `BlockState` in per-chunk segments, not as one growing history. A segment is written when its chunk's work completes, when the job pauses, and through the level's own save cycle, so a restart finds the journal and the blocks on disk in step. On resume the job re-checks every position against the plan and the journal instead of trusting either.
- Cancel and failure run the journal in reverse, chunk by chunk, under the same per-tick budget.
- Terrain policy. Air, fluids and replaceable plants are replaced freely. Natural terrain (stone, dirt, sand, ores, logs, leaves) is replaced only if the preview listed it and the owner confirmed, and only up to a cap (default 3,000 blocks); beyond the cap the build refuses until the dome is moved or the cap is raised in config.
- Never replaced: blocks with block entities, bedrock, fences, walls and gates (including Jurassic Reborn ones, matched by block tag), and blocks placed by this mod outside the dome. Shell positions that hold such a block are left alone and reported as unsealed in the preview.
- Rollback restores only what the journal recorded; it never touches blocks the build did not place.

**Repair.** Damage is tracked per chunk as well as per position. A repair regenerates the plan only for chunks with a non-zero damage count and places the missing shell blocks through the same budgeted job, so it works however many positions are missing, including past the 4,096 recorded-position cap, and it never scans undamaged chunks. Shell blocks use push reaction `BLOCK` so pistons cannot move them *(to verify)*; player damage, explosions and pistons are covered by the tests in section 12.

**Preview.** A client-side wireframe (latitude rings and meridians drawn with the vanilla lines render type, cheap and renderer-safe) with live radius, height and position, plus a one-off server conflict report taken on request from a bounded sample, never continuously: terrain blocks that would be replaced (against the cap), protected blocks that would be left in place, and block entities that would be skipped.

**Entrances and airlocks.** Default two entrances, each a vestibule with two door sets. Openings are at least 3 wide by 4 tall so BRADs and drone-transported dinosaurs can pass. Doors open on entity proximity using scheduled ticks (event-driven, nothing polls while idle) and have no collision when open. The climate blend ramps across the vestibule, so the airlock is the transition zone. Functional doors are the riskiest geometry item; the fallback is open vestibules for the first release, with doors added once pathing is verified in-game.

## 9. Dinosaur observation mode and dome escape detection

**Data (all real):** health and max health from the synced entity; name or collar name from the custom name; species, growth stage, age and sleeping state from the Jurassic Reborn bridge, shown as "unavailable" if the reflective call returns nothing; tracking state from the collar marker. The ID code is derived from the entity UUID (for example `MC-A3F9C2`): stable, real, not simulated. Injury is a flag computed from real health (below a threshold, or a sudden drop seen client-side). Nothing is invented.

**Escape detection (independent of the old camera system).** Server-side, every 100 ticks, only for domes with observation or alerts enabled: one entity query over the dome volume plus a margin; any dinosaur that was inside and is now outside raises an alert. It reads and writes only `DomeSavedData` and the dome geometry. It does **not** reference the Security Camera, Security Monitor or Control Station registrations, `PaddockEscapeMonitor`, the camera registry in `PaddockSavedData` or paddock polygons, and it must keep working after those are removed (section 3.1). The dome detection starts as dome-interior only; it is not a general park perimeter system.

**Rendering:** for each dinosaur inside the dome, compute where the line from the dome centre to the animal meets the inner shell, and draw a holographic panel there, facing inward, with a leader line and a reticle on the animal, using vanilla font and render types. Caps: nearest 12 animals, data refresh about 5 times a second, drawn only when `w > 0.5` and observation is on. The panels are drawn in the world; the glass blocks themselves are untouched, so with observation off the dome is a plain transparent enclosure. Overlap is resolved with a simple vertical spacing pass. Readability at long range and overlap are open tuning items. This does not revive the old monitors.

## 10. Multiplayer, permissions and the tablet

**Sync.** Server to client: a compact dome list on login and dimension change, a single-dome update on any change, a removal message. Transitions are driven client-side from `changedAt` plus the synced target, so no per-tick packets and late joiners see the right state. Client to server: tablet actions reuse the existing `/mctech dome ...` command route, with `.requires(...)` checks, so existing behaviour and conventions stay intact.

**Permissions:** operators (permission level 2) create, generate, cancel and delete a dome; the dome's owner controls its climate and observation settings; everyone else sees read-only status.

**Tablet.** Two small header tabs, BRAD and CLIMATE CONTROL; nothing existing moves or changes behaviour. The climate screen uses the same 500x310 panel and colours. Layout: dome list and status on the left; six preset buttons, sliders for the environmental settings, and Active and Observation toggles in the centre; live readouts (temperature, humidity, integrity, build progress) on the right; a construction wizard sub-screen (aim at a block for location, radius and height steppers, Preview, Confirm, Cancel/Rollback, progress bar).

Temperature and humidity are derived simulation values (preset, settings and a slow drift) shown on the tablet and used for ambience. The first release is cosmetic only: no freezing, heat, damage or other effect on players or dinosaurs. Gameplay effects would need their own design and testing later and would be off by default.

## 11. Performance rules

- No continuous world scans. Integrity is event-driven; build and preview are bounded one-offs.
- Server work only for domes that are active and have a player inside or nearby; idle dome cost is zero ticks.
- Client hooks cost O(number of domes) per frame (a handful of distance checks) and exit immediately at `w = 0`.
- Construction budget starts at 50 to 100 blocks per tick and is increased only after measurement.
- Particles and precipitation quads are capped and scale down with the game's particle setting.
- Observation panels capped (12), data at 5 Hz.
- A debug overlay shows `w`, active hook paths and per-frame microseconds spent in our hooks, so performance claims are measured, not asserted.
- No new per-tick or per-entity work is added to BRADs or drones.

## 12. Test plan

First, a baseline on the owner's actual setup: the unmodified `main` build with Jurassic Reborn and the NeoForge VulkanMod install (BRAD follow and patrol, drone squad, tracking map, dock). No in-game test of the current mod is on record, and plain vanilla rendering is not representative of that setup, so every rendering result is recorded on this configuration first.

Matrix: row 1 is the real setup (Jurassic Reborn plus the NeoForge VulkanMod port in use). Then: vanilla renderer; Iris with at least two shader packs; with and without Jurassic Reborn; singleplayer, then a dedicated server with two clients. Compatibility is recorded only from these results.

Core cases:

1. Walk in and out through the airlock: sky, fog, clouds and weather blend smoothly both ways.
2. Stand directly above and beside the dome: sky is vanilla, no dome rain or fog visible.
3. Global weather and time unchanged by any dome action (`/weather`, `/time` and F3 stay as set).
4. Second client sees the same dome state; relogging and server restart preserve config and climate.
5. Generate, cancel at 50 percent, confirm rollback restores terrain; kill the server mid-build, restart, confirm resumable or reversible.
6. Break shell blocks by hand, with an explosion and with pistons: pistons cannot move them, the integrity count drops, and repair restores them, including with more than 4,096 positions missing.
7. BRAD patrol and follow through an entrance; drone squad transports a dinosaur through an entrance.
8. Observation on and off; values match the actual entity (for example hit a dinosaur and watch HP change). Dome escape alert fires when a dinosaur leaves the dome, with no camera blocks anywhere in the world.
9. Frame times with 4 BRADs, 8 drones and the dome active, compared with the same scene outside the dome.
10. **Legacy-world migration (phase 0).** Using a backed-up test world saved with the current `main` build that contains Security Monitors, Control Stations and Security Cameras:
    - in chunks that are loaded and in chunks that are far away and loaded only later;
    - with the three items in a player inventory, a chest, an ender chest, an item frame and as a dropped item;
    - with a camera registered inside an active paddock.

    After loading with the new build: the world loads without a crash or a blocking prompt; the removed blocks are air; relogging, a server restart and flying through all affected chunks produce no crash and no corrupted chunks; the log is checked and any new errors are recorded as they appear; a second save and reload behave the same; BRAD follow/patrol/dock, drone squads, collars, the tracking map and the tablet behave as in the baseline; the Emergency Control Panel and the BRAD dock still work. Result recorded with one of the four status labels.

A results template is provided so each case ends with one of the four status labels.

## 13. Phase plan and exit criteria

**Gate after phase 1.** No climate-engine, generation, observation or tablet code is written until the sky prototype passes three checks on the owner's real setup, recorded in-game: (a) the interior sky, fog and clouds visibly differ from the outside; (b) the exterior, including directly above the dome, is identical to vanilla; (c) walking in and out blends smoothly in both directions. If a check fails, the next step is a redesign of the hook, not more features.

0. **Housekeeping.** Documentation commits and draft PR. Legacy security-feature removal per section 3.1 (R1 to R4), only after the owner approves the plan. Baseline in-game check on the real setup. Exit: CI green, baseline recorded, legacy-world migration test (case 10) passed and recorded.
1. **Sky prototype (the gate).** A debug command applies a hardcoded climate to a virtual dome (no blocks), tests each hook input separately, and includes the debug overlay. Exit: checks (a), (b) and (c) above pass in-game on the real setup. This is a validation build, not a release.
2. **Climate engine.** Presets, settings, transitions, precipitation, clouds, lightning, sound, sync payloads, persistence. Cosmetic only. Exit: test cases 1 to 4.
3. **Generation.** Blocks, plan, job at 50 to 100 blocks per tick, chunk journal, terrain policy, preview, repair, entrances. Exit: test cases 5 to 7.
4. **Observation and dome escape detection.** Exit: test case 8.
5. **Tablet.** Climate screen and commands with permissions. Exit: controls verified in multiplayer.
6. **Stabilise.** Performance pass, compatibility matrix, documented shader limits. Exit: test case 9 and the matrix recorded.
7. **Models (later, separate plan).** Inspect existing models first, previews before integration, rollback copies kept, BRAD stays beige/cream and grey, no BRAD-X styling.

Each phase is a separate, reviewable set of commits. The owner approves before moving from one phase to the next. The PR is never merged without the owner's approval.

## 14. Risks, most serious first

| Risk | Why | Mitigation |
|------|-----|------------|
| Sky hooks conflict with other sky mods or do not expose an input | Per-dimension hooks; some inputs have no event | Prototype each input, decorator design, mixin fallback, per-hook config switch |
| Shader packs or VulkanMod ignore or break Layer B | Packs replace programs; VulkanMod rejects raw GL | Layer A first, vanilla-API-only drawing, documented limits, no claims until tested |
| Legacy removal corrupts or crashes existing worlds | Unregistered block ids in chunk data and item stacks; behaviour for this NeoForge version is not yet verified | Backed-up test world, case 10, Option A first with Option B fallback, isolated commits, no claims until tested |
| Existing paddocks lose escape alerts when cameras go | The camera monitor is the only escape detector; dome detection arrives later and covers domes only | Owner accepted; sequencing option in section 3.1 |
| Vanilla draws no rain under the dome *(to verify)* | Heightmap check | Own precipitation renderer already in plan |
| Airlock doors block BRAD, drones or dinosaurs | Pathing and `noCollision` checks | Wide, collision-free openings; open vestibule fallback |
| Jurassic Reborn data unavailable client-side | Reflection, no compile dependency | Show "unavailable", never invent values |
| No in-game test of the current mod on record | Stale or absent baseline | Baseline run in phase 0 |
| CI file name is identical across builds | Fixed version string | Report the CI run and commit SHA with every JAR |
| Cannot run the game from the dev environment | No client in the sandbox | Checklists, debug overlay, status labels, owner's test results |

## 15. Decisions and open points

1. Domes: one fully working dome per dimension at first; the data model is keyed by id so more can be enabled later.
2. Permissions: operators create, generate, cancel and delete; the owner controls climate and observation.
3. Escape alerts: the camera-based system is removed (accepted); dome-native detection is independent of it and covers domes only.
4. Shell blocks: custom blocks, tested for player damage, explosions and pistons.
5. GeckoLib line: left as is; the CI `sed` step is mirrored.
6. Entity effects: cosmetic only by default.
7. Dimensions: Overworld only.
8. Construction budget: 50 to 100 blocks per tick to start.
9. Legacy security features: removed; leftover blocks become air on world load; no placeholder blocks; safe migration verified by case 10 before it is called working.
10. Resolved: GitHub connector write access (Contents and Pull requests) was granted by the owner and `Dome-Branch` was created from `main` @ `c10632b`.
11. Open: section 3.1 questions (Paddock Perimeter Tool and polygons, meaning of "keyboard", sequencing of the camera removal). Defaults apply if unanswered, and nothing is removed until the owner approves the plan.
