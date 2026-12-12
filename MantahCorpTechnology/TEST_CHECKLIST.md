# First in-game test checklist

Use a copy of the world for the first test session.

## Startup

- [ ] The instance launches with NeoForge 21.1.267.
- [ ] Mantah Corp: Advanced Security appears in the Mods list.
- [ ] The MANTAH CORP creative tab appears and all four items render with textures.
- [ ] No GeckoLib, entity registration, model, or missing-texture errors appear in `latest.log`.

## BRAD-X tunnel testing

- [ ] Deploy one BRAD-X in a clear 2-block-or-higher tunnel entrance.
- [ ] Right-click the BRAD with the MC Command Tablet; verify Follow mode.
- [ ] Sneak + right-click the BRAD; verify Patrol mode.
- [ ] Mark at least three tunnel floor blocks with the tablet in route order.
- [ ] Sneak + right-click the BRAD again; verify it follows the programmed loop.
- [ ] Verify it navigates corners/branches that have enough room and reports a new nearby dinosaur scan.
- [ ] Right-click a Jurassic Reborn dinosaur with the tablet; verify scan details.
- [ ] Sneak + right-click a dinosaur with the tablet; verify the BRAD approaches, emits its firing effect and invokes Jurassic Reborn tranquilization.
- [ ] Place a BRAD Charging Dock, register it with the tablet, and verify return/recharge/follow behaviour.

## Four-drone containment

- [ ] Right-click a Jurassic Reborn dinosaur with the Four-Drone Containment Controller.
- [ ] Verify exactly four drones deploy and converge on four corners.
- [ ] Verify the subtle electric perimeter appears and the dinosaur is held in place.
- [ ] Sneak + right-click the dinosaur with the controller; verify the sedative cloud and sleep state.
- [ ] Right-click the dinosaur normally with the controller; verify the drones disappear and the dinosaur's original AI/gravity settings return.
- [ ] Deploy again, then use the controller on a nearby destination block with a clear direct corridor; verify slow transport.
- [ ] Try a blocked direct corridor; verify the target stops and the operator receives a blocked-path notice.
- [ ] Remove one drone during containment; verify the remaining squad releases the target safely.
- [ ] Save and reload a test world with both a BRAD patrol route and an active containment group; verify saved state recovers.

## Legacy-world migration (removed Security Monitor / Control Station / Security Camera)

Purpose: prove that an existing world containing the removed blocks and items loads safely with the new build, and that the old blocks become air with no placeholders. **Nothing here has been run yet.** Results are recorded with one status label each (Implemented / Compiled / Tested in-game / Confirmed working).

**Stop rule:** if the world crashes, shows a blocking prompt, loses unrelated blocks or entities, or the old blocks do not turn into air, stop, keep the logs and the untouched backup, and report the result. Do not apply any fallback.

### Prepare the test world with the OLD build (`main` at c10632b)

1. Copy a world and keep an untouched backup of that copy (for example `world-legacy-backup`). Never test on the only copy.
2. In one chunk near spawn place several Security Monitors, Drone Control Stations and Security Cameras.
3. In a chunk far away (several hundred blocks), place a few of each, then travel away and save so those chunks are **not loaded** when you reopen the world.
4. Create an active paddock with the Paddock Perimeter Tool (3 or more corners, then activate) and place at least one Security Camera inside or next to it.
5. Put one of each of the three items in your hotbar, inventory, a chest, your ender chest and an item frame, and drop one on the ground.
6. Place control items and blocks that must survive: MC Command Tablet, BRAD-X Charging Dock, Park Emergency Control Panel, Paddock Perimeter Tool, a tracking collar on a dinosaur if Jurassic Reborn is present, a deployed BRAD with a dock, and a drone squad.
7. Save and quit. Copy the world folder again as `world-before-new-build`.

### Load it with the NEW build

8. Install the JAR built by CI for the pull request. Write down the Actions run number and commit SHA of that build. Do not reuse an older JAR.
9. Open the world. Record: does it load, is there any crash, any "missing registry entries"-style prompt or confirmation screen.
10. Near spawn: the old blocks are gone (air). No placeholder blocks, no broken or purple-black blocks, no holes or damage to neighbouring blocks.
11. Fly or teleport to the far chunks: same result when those chunks load for the first time.
12. The three old items are gone from the hotbar, inventory, chest, ender chest, item frame and ground, and no other item or slot changed.
13. Search `logs/latest.log` for errors and warnings. Record every new line that mentions `mantahcorptech`, unknown/missing blocks or items, or palette or chunk errors, exactly as printed.
14. Save, quit, reopen, and restart the client once more: the second load must be clean and identical.
15. Repeat steps 9 to 14 on a dedicated server with one client (a copy of the same legacy world).

### Things that must still work

- [ ] BRAD follow, hold, patrol, dock and recharge.
- [ ] Four-drone containment and transport.
- [ ] Collars and the tracking map; dinosaur selection screen.
- [ ] MC Command Tablet screens and buttons, including Recall drones and Move drones to aimed block.
- [ ] Park Emergency Control Panel.
- [ ] Paddock Perimeter Tool still marks and saves boundaries; its activation message says camera-based escape detection has been removed.
- [ ] The creative tab shows no Security Monitor, Control Station or Security Camera, and no missing-model or missing-language entries appear.

### Saved camera data (optional check)

With an NBT viewer, open `data/mantahcorp_paddock_security.dat` in the world after the new build has saved it. The `cameras` list should still be present, unchanged, next to `paddocks`.

## Bug report bundle

If anything fails, include:

1. `logs/latest.log` from that run.
2. The exact action from this checklist that failed.
3. Whether it happened in single-player or on a dedicated server.
4. The dinosaur species and approximate size for any containment/transport issue.
