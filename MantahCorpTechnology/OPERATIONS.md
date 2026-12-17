# MC operations field guide

Use the same build on clients and server. This build adds wind to the dome packet and uses protocol 2. Replace the old mod JAR. Existing domes default to wind from north.

## Station setup

1. Place an MC Operations Monitor and MC Keyboard & Mouse within 16 blocks in the same dimension. Face the screen toward you. Leave two blocks of headroom over a nearby solid floor.
2. Use the MC Console Link Tool on the monitor, then the keyboard. Breaking either endpoint clears the link.
3. Use the keyboard with an empty hand. Choose Alpha, Bravo or Charlie, then Launch BRAD. Survival consumes a BRAD beacon from your inventory. Creative needs no beacon.
4. Select Tranq dinosaur and click the animal to confirm. Capture or Sedative gas sends a four-drone flight to a selected animal. Release ends that flight. Hold and Follow affect the selected squad's BRAD.
5. Use the monitor directly for the tracking map. Orange dots represent collared animals. Cyan marks your location.

Squads belong to the operator. Names group nearby units in the current dimension, with one BRAD and one flight per local squad. Only loaded entities within 128 blocks count. Distant or unloaded units may remain active. Target range is 80 blocks. Tranq requires a BRAD within 96 blocks with more than 10% charge. The BRAD moves into firing range and waits for line of sight.

### Shapeless recipes

| Item | Ingredients |
| --- | --- |
| Operations Monitor | Glass pane, iron ingot, redstone dust, glowstone dust |
| Keyboard & Mouse | Stone button, iron ingot, redstone dust |
| Console Link Tool | Amethyst shard, copper ingot, redstone dust |

## Tablet

Open the tablet in air. Choose a BRAD with the arrows or use All owned BRADs to assign the nearest charged unit to a tranquilizer target. Other group commands affect all selected units. Click Edit patrol to name and reorder a route. The target picker and route editor support multiple pages.

## Climate

The builder or an operator can use Dome climate or the station Climate button. Switch Panels between glass and artificial sky. Set the direction precipitation comes **from**, then click Apply. North is 0° or 360°, east 90°, south 180° and west 270°. The command equivalent is `/mctech dome wind 270`.

With Climate on, choose a manual preset and weather, or select Live weather with [Advanced Weather](https://modrinth.com/project/advanced-weather) installed. Live samples its public client API once per second while inside. Sandstorms select desert visuals and blizzards select arctic visuals. Clients without the API fall back to clear in Live mode. Manual weather is independent of the outside.

Weather is visual. Rain, snow and sand use local columns under installed dome panels. Missing panels leave gaps. No water blocks are placed and the controls do not change global weather or time. The Advanced Weather HUD reports the outside simulation.
