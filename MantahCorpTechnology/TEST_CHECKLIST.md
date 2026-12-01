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

## Bug report bundle

If anything fails, include:

1. `logs/latest.log` from that run.
2. The exact action from this checklist that failed.
3. Whether it happened in single-player or on a dedicated server.
4. The dinosaur species and approximate size for any containment/transport issue.
