# Mantah Corp: Advanced Security

An original, unofficial Minecraft fan-made security/containment add-on for a Jurassic Reborn island build. It adds animated BRAD-X-style robotic security units, four-drone dinosaur containment/transport, sedative commands, scan reports, patrol programming and charging infrastructure.

**This is not affiliated with or endorsed by Universal, Amblin, or the Jurassic World franchise owners.** The models and textures in this project are original Minecraft assets inspired by the general concept of autonomous robotic security technology.

## Target profile

| Component | Target |
|---|---|
| Minecraft | 1.21.1 |
| Mod loader | NeoForge 21.1.267 |
| Java for building | JDK 21 |
| Jurassic Reborn | 1.4.2 (the JAR supplied for this project) |
| GeckoLib | NeoForge 1.21.1, 4.9.5 |
| Citadel | 2.7.1 (already present in the supplied modpack) |

The project is pinned to the user's `Dinosaur Park 1.0.0` profile. Jurassic Reborn is integrated through a small reflection bridge against the 1.4.2 `DinosaurEntity` methods; the Jurassic Reborn JAR itself is not modified, copied, or bundled.

## Build the installable JAR on Windows

1. Install a **Java 21 JDK** (not only a JRE). Confirm `java -version` and `javac -version` both report 21.
2. Extract this project ZIP to a normal folder, for example `C:\Minecraft\MantahCorpTechnology`.
3. Open PowerShell in that folder.
4. Run:

   ```powershell
   .\build.ps1
   ```

   The script downloads Gradle 9.2.1 into your local build-tools folder if needed, then runs the Gradle build. Gradle downloads the NeoForge and GeckoLib development dependencies on the first build, so an internet connection is needed for that first run.
5. When the build succeeds, install:

   ```text
   dist\mantahcorptech-0.1.0-alpha1.jar
   ```

   into the `mods` folder of your Modrinth `Dinosaur Park 1.0.0` instance.

If PowerShell blocks the script, run this once in that PowerShell window and then run the build script again:

```powershell
Set-ExecutionPolicy -Scope Process Bypass
```

### Linux / macOS build

With Java 21 JDK, `curl`, and `unzip` installed:

```bash
chmod +x ./build.sh
./build.sh
```

## In-game items and controls

All items appear in the **MANTAH CORP // Advanced Security** creative tab. Crafting recipes are included.

### BRAD-X Security Unit

1. Use a **BRAD-X Deployment Beacon** to deploy a unit. The deployed BRAD is assigned to the player who deployed it.
2. Hold the **MC Command Tablet** and right-click the BRAD:
   - Normal right-click: **Follow**.
   - Sneak + right-click: **Patrol** the programmed loop. If no route exists, it performs a small area patrol around its anchor.
   - Sprint + right-click: **Hold position**.
3. Program an underground patrol route by right-clicking the tunnel floor blocks in route order with the tablet while a BRAD is within 48 blocks. Each click records a waypoint (maximum 32). Sneak + tablet-use on a block clears the route. After programming, sneak + right-click the BRAD to start the route.
4. While patrolling, the BRAD periodically scans nearby Jurassic Reborn dinosaurs and alerts its owner when it detects a new target.
5. Hold the tablet and right-click a Jurassic Reborn dinosaur to request a detailed scan report. Sneak + right-click a dinosaur to order the nearest owned BRAD within 48 blocks to approach and tranquilize it with a visible particle dart trail.
6. Place a **BRAD-X Charging Dock**, then right-click the dock with the tablet. The nearest unassigned/owned BRAD within 64 blocks registers the dock and returns to it. It recharges there, then returns to follow mode. If the dock is broken while the BRAD is returning, the unit stops and reports the lost signal.

The BRAD has a compact, low-profile body intended for tunnel patrols. Keep tunnel floors clear and provide enough headroom for its model and pathfinding. Tight corners, doors, slabs and unusual modded blocks may still interrupt navigation; use waypoints on a clear traversable floor.

### Four-drone containment and transport

1. Hold the **Four-Drone Containment Controller** and right-click a Jurassic Reborn dinosaur.
2. Four animated quad-rotor drones deploy to the corners around the dinosaur and establish a subtle electric-shimmer perimeter.
3. Normal controller right-click on the same dinosaur again releases the squad and restores the dinosaur's original AI/gravity settings.
4. Sneak + controller right-click on the dinosaur deploys the squad with the **sedative-gas protocol** enabled. If a squad is already active, sneak + right-click sends the gas order to that squad.
5. Once the field is formed, use the controller on a destination block to send the transport destination. The dinosaur is moved in small collision-checked steps; if a wall or other collision blocks the direct path, choose a destination with a clear, direct corridor.

The perimeter is rendered as sparse particles to read as a transparent field, not as a solid Minecraft block wall. Containment is achieved by temporarily pausing the selected Jurassic Reborn dinosaur's AI and gravity while the four drones maintain formation; these original settings are restored on release or if a drone in the captured squad is lost. The transport routine moves the target entity itself and checks collision at each step. It is not a general-purpose barrier for arbitrary mobs or players. Very large dinosaurs need wide, clear routes and sufficient overhead clearance for the drones.

## Included features

- Original animated BRAD-X canine model with idle, walking, scanning and tranquilizer action animations.
- Original animated quad-rotor containment drone model with rotating propellers, gimbal and gas canister.
- Player ownership for BRAD units and containment squads.
- Ground pathfinding, follow/hold/patrol modes, 32 saved waypoint routes and periodic automatic dinosaur scans.
- Jurassic Reborn 1.4.2 species/growth/age/sleep/health scan report.
- Native Jurassic Reborn tranquilization call for BRAD and drone sedative commands.
- Four-corner drone formation, subtle perimeter particles, sedative cloud effect and collision-checked transport.
- Battery, low-power return, charging dock registration and recharge.
- Persistent NBT state for ownership, orders, route waypoints, battery, squad membership and target restore state.
- Recipes and English localization.

## Validation and testing status

The included `tools/validate_project.py` performs static resource checks: JSON syntax, animation-to-model bone references, texture/model file references and localization keys.

The project source and assets were prepared and statically checked in the authoring environment. **A NeoForge Gradle build and in-game test have not been completed in that environment**, because it did not have Gradle installed or access to the required dependency repositories. Run `build.ps1` or `build.sh` to perform the actual compile. Test in a copy of your world first, especially the first deployment, sedative command, capture release and transport collision handling.

## For a Modrinth project page

- Suggested project title: `Mantah Corp: Advanced Security`
- Suggested slug: `mantah-corp-advanced-security`
- Game version: `1.21.1`
- Loader: `NeoForge`
- Required dependencies: Jurassic Reborn 1.4.2, GeckoLib NeoForge 1.21.1 4.9.5, and Citadel 2.7.1 (the latter two are in the supplied modpack already).
- Suggested release channel for the first user test: **Alpha**.
- Upload only the built `mantahcorptech-0.1.0-alpha1.jar`, not the source ZIP.
