# Mantah Corp security doors

NeoForge 1.21.1 · Java 21 · Dome-Branch

| Door kit | Quick-placement opening, width × height | Kit ID |
|---|---:|---|
| Sliding Security Door | 2 × 3 | `mantahcorptech:sliding_security_door` |
| Containment Security Door | 4 × 4 | `mantahcorptech:containment_security_door` |
| Dome Entrance Door | 4 × 3 | `mantahcorptech:dome_entrance_door` |

## Build a door by hand

1. Build a complete rectangular frame of full solid blocks, including the floor edge, jambs, header and four corners. Leave an empty opening from 2 × 2 up to 20 × 20 blocks. The width and height are independent, and the frame may cross chunk borders.
2. Stand on the front side facing the frame. Hold the desired door kit in your main hand and crouch-use it on an inward-facing surface next to one of the opening's corners. Aim so the selected space is the air block inside the frame.
3. Use the same kit while crouching on an inward-facing surface at the diagonally opposite inside corner. The door fills the opening, installs a reader, and consumes the kit in survival. Select the first corner a second time to clear your selection.

All three kits can be made at a crafting table. Craft the sliding kit with facility panels, iron ingots, a Security Bulkhead and redstone. Upgrade it with facility panels, redstone and iron ingots for containment, or with facility panels, redstone and glass for a dome entrance. Blank keycards can be crafted from paper, an iron nugget and redstone. The door owner issues usable cards through the controller command.

For quick placement, use a kit without crouching at the lower-left corner. The fixed-size opening in the table must be empty and inside one chunk.

The leaves retract toward the sides. The reader is built into the bottom-left block and remains clickable with the door open. Blue indicates closed, green indicates travel or open, and red indicates lockdown. The stock metal-door and bass audio plays through the mod's door events with door-specific subtitles.

## Operation

Use the coordinates of any cell of the assembly for `<pos>` below. Door placement sets its owner. The owner and operators with permission level 2 can configure it, operate its override and dismantle it. Door commands work for loaded doors in the current dimension. They can be used from beyond interaction range.

| Action | Interaction or command |
|---|---|
| Ordinary access | Right-click the reader or leaf with your assigned keycard in the main hand |
| Issue a card | `/mctech door <pos> issue <player>` |
| Invalidate the door's issued cards | `/mctech door <pos> revoke_cards` |
| Manual override | Crouch and right-click with both hands empty, or right-click with the Command Tablet |
| Status | Crouch and right-click with the tablet or run `/mctech door <pos>` |
| Remote operation | `/mctech door <pos> open` or `/mctech door <pos> close` |
| Engage or release lockdown | `/mctech door <pos> lockdown true` or `false` |
| Permit owner's BRAD and BRAD-X | `/mctech door <pos> brad true` |
| Permit Jurassic Reborn dinosaurs | `/mctech door <pos> dinosaurs true` |
| Assign or clear an entrance's dome | `/mctech door <pos> dome <uuid>` or `dome clear` |

Cards are bound to one door and one player. Blank, transferred, revoked and other-door cards fail access checks. BRAD and dinosaur access are off by default. Eligible entities can trigger the reader logic by entering the door's block space. An entity-triggered opening requests automatic closure after four seconds. The command and tablet support operator-assisted passage where a robot's existing route avoids a closed door.

Lockdown immediately rejects opening requests, including manual override and entity access. It requests closure and resumes closing when the path clears. Releasing lockdown leaves the current closing request in effect. Entrance assignments use the existing dome UUID. Assigning requires control of both the door and the dome. Each entrance retains its own access policy and lockdown state. The assignment has no climate effects.

## Implementation and verification

`SecurityDoorBlock` handles fixed kits. `SecurityDoorItem`, `ModularDoorBlock` and `ModularDoorPart` validate the player-built frame and persist each part's link to its controller. `SecurityDoorController` saves per-door settings and schedules movement. The visible leaf and collision use the same block states. The server only updates columns whose coverage changes and checks for entities before adding collision. Custom movement waits for every aperture chunk to be available and resumes when the door parts load. Stationary doors have no periodic door ticker. Placement and movement require no chunk tickets.

`SecurityDoorCommands` exposes configuration and checks break permissions. `SecurityDoorSounds` registers audio events. Existing block and item registries, the command root, and the tablet block interaction provide the integration. Resources include directional models, original textures, item models, sound mappings, subtitles, and loot tables. `tools/build_security_doors.py` regenerates the visual assets. `tools/validate_project.py` checks resource references, and `tools/DoorCollisionChecks.java` checks collision.

The offline Gradle build passed. The Java collision harness passed 1,224 fixed-door cases and 34,276 custom-door cases. Static validation checked 412 JSON resources, including the door crafting recipes. The JAR check verified 346 door resources, ten integration classes and archive integrity. In-game placement, collision behavior around entities, client rendering, audio, reload and multiplayer interactions still need live testing.

## Limits

- Quick-placement kits fit within one chunk. Custom doors span chunks and require the full opening to be loaded during movement and dismantling.
- On odd-width openings one leaf is one block wider. The two leaves complete travel together.
- Existing dome blocks need a clear aperture before installation. Climate remains controlled by dome boundaries.
- Lockdown is per door. The existing park emergency panel continues to control its existing redstone connections.
- Mob access reacts to contact with the door cell. Existing BRAD and dinosaur navigation may route around a closed door.
- A physical obstruction can hold a locking door partly open until it clears. Lockdown still rejects new open requests.

## In-game acceptance checklist

1. Enable chunk borders with F3+G. For each kit, test both quick placement and a custom framed door. Try 5 × 7 for an odd width, 20 × 20 across chunk borders, and 21 × 20 to verify the maximum. Test an incomplete frame and an occupied opening. Place two assemblies with adjoining frames. Break a non-anchor section in survival and confirm one kit drops, the frame is left intact and the adjoining door still works.
2. Read the door status with the tablet. Issue Player B a card and test valid access, a blank card and a card from the adjoining door. Pass the valid card to Player C and verify it is denied. Revoke the cards and retry Player B's card. Test the owner's manual override and confirm an unprivileged player cannot open, configure, issue or dismantle.
3. Use a second client to watch the leaf travel in both directions. Check closed collision and the full passage once open. Stand a player and then a mob in the closing path. Confirm the leaf pauses, leaves the entity unharmed, and finishes when the passage clears.
4. Engage lockdown while the door is fully open, and again while obstructed. Try a valid card, manual override and the remote open command. Clear the obstruction and confirm the door closes. Release lockdown and open it normally.
5. Save and restart while one door is closed, one is open and one is in motion or obstructed. Verify its position, issued card, permissions and lockdown after reload. Walk away from one side of the largest door until that side unloads, then return and confirm travel resumes with both sides loaded. Repeat with two clients.
6. Link two entrances to different domes. Lock one entrance and change weather or sky settings inside one dome while using the other entrance. Confirm independent door policies and climate boundaries.
7. Test both owned BRAD types and one Jurassic Reborn dinosaur with the settings off and on. Bring each to the doorway, check contact-triggered access or owner-assisted passage, and verify automatic closure. Confirm the tablet's other modes and established drone, tracking and chip interactions still work.
