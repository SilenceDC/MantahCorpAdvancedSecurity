# MC operations field guide

Use the same build on clients and server. The wall display uses network protocol 4. Replace the old mod JAR. Existing domes default to wind from north.

## Station setup

1. Build a rectangular display using 1 to 10 MC Operations Monitor blocks across and 1 to 10 high. Face every tile toward the keyboard. Place the keyboard within 16 blocks of the monitor tile you link. Leave two blocks of headroom over a nearby solid floor for BRAD deployment.
2. Use the MC Console Link Tool on the monitor, then the keyboard. Breaking either endpoint clears the link.
3. Use the keyboard with an empty hand to focus the wall. Click the controls with your mouse. Press either Shift key to leave. Choose Alpha, Bravo or Charlie, then launch a BRAD or BRAD-X. Survival consumes the corresponding beacon from your inventory. Creative needs no beacon.
4. Select Tranq dinosaur and click the animal to confirm. Capture or Sedative gas sends a four-drone flight to a selected animal. Release ends that flight. Hold and Follow affect the selected squad's BRAD.
5. Use Animal telemetry to read live health and pin an in-dome animal to the overhead display. Right-click a monitor tile for the tracking map. Orange dots represent collared animals. Cyan marks your location.

Squads belong to the operator. Names group nearby units in the current dimension, with one BRAD and one flight per local squad. Only loaded entities within 128 blocks count. Distant or unloaded units may remain active. Target range is 80 blocks. Tranq requires a BRAD-X within 96 blocks with more than 10% charge. The BRAD moves into firing range and waits for line of sight.

### Shapeless recipes

| Item | Ingredients |
| --- | --- |
| Operations Monitor | Glass pane, iron ingot, redstone dust, glowstone dust |
| Keyboard & Mouse | Stone button, iron ingot, redstone dust |
| Console Link Tool | Amethyst shard, copper ingot, redstone dust |

## Tablet

Open the tablet in air. Choose a BRAD with the arrows or use All owned BRADs to assign the nearest charged unit to a tranquilizer target. Other group commands affect all selected units. Click Edit patrol to name and reorder a route. The target picker and route editor support multiple pages.

## Climate

The builder or an operator can use Dome climate or the station Climate button. Switch Panels between glass and the projected Minecraft sky. The projection preserves the vanilla sun, moon and stars. The flat cloud layer darkens during simulated weather. Set the direction precipitation comes **from**, then click Apply. North is 0° or 360°, east 90°, south 180° and west 270°. The command equivalent is `/mctech dome wind 270`.

With Climate on, choose a manual preset and weather, or select Live weather with [Advanced Weather](https://modrinth.com/project/advanced-weather) installed. Live samples its public client API once per second while inside. Sandstorms select desert visuals and blizzards select arctic visuals. Clients without the API fall back to clear in Live mode. Manual weather is independent of the outside.

Weather is visual. Rain, snow and sand use local columns under installed dome panels. Missing panels leave gaps. No water blocks are placed and the controls do not change global weather or time. The Advanced Weather HUD reports the outside simulation.

## Running several domes

- Build each dome at its own centre with `/mctech dome build [radius] [height]`. Up to 16 non-overlapping domes can share the Overworld. The construction crew handles one job at a time.
- Use `/mctech dome name <name>` to name the dome at your position or the nearest dome. `/mctech dome status` shows every name, UUID, location and status.
- Pick a dome with **Next dome** on the tablet or monitor to manage its climate. Use `/mctech dome at <uuid> <order>` for explicit command targeting, including before repairs or removal.
- Collared dinosaurs that cross a completed dome boundary while loaded generate an alert to the builder and operators. The cumulative count is saved and visible in each dome's climate view.
- Standard BRADs handle patrols, scans and docking. The BRAD-X keeps tranquilizers and higher health. Both are available from the operations wall.

## Facility blocks

| Item | Shapeless recipe |
| --- | --- |
| Facility wall panel | Iron ingot and smooth stone |
| Hazard floor panel | Iron ingot and yellow dye |
| Service light | Iron ingot and glowstone dust |
| Security bulkhead | Iron door, redstone dust and iron ingot |
| Standard BRAD beacon | Iron ingot, redstone dust and copper ingot |

A redstone signal opens the bulkhead. Wire the emergency panel through a redstone inverter if you want its alarm signal to close powered bulkheads. Place door blocks manually at the entrances you want to control.

## Upright BRAD-X

BRAD-X now has a separate upright biped model inspired by the supplied reference: raised reptilian head, ribbed neck, layered chest and thigh armour, long articulated arms, fingers and clawed feet. Its idle, walk, run, scan and tranquilizer animations use this new skeleton. The standard BRAD retains its quadruped model and original animations.

BRAD-X is 2.75 blocks tall and requires three blocks of clear headroom for deployment and navigation. Existing `brad_x` entities retain their identity and orders, but their new height also applies to saved units; move any units parked under low ceilings into a taller space before upgrading. Eyes remain subdued white normally and switch to red during tranquilizer firing, with no antenna. The tranquilizer effect originates at the raised mouth.

The original model source is `tools/build_brad_x.py`; run it with Python 3 to regenerate the elite geometry and animation files. This is a Minecraft cuboid interpretation, not an imported Sketchfab asset. Resource validation and Gradle build pass; in-game animation and doorway clearance still require a play test.
