# Changelog

## Unreleased (Dome-Branch)

### Removed

- Removed the **Security Monitor**, **Drone Control Station** (the "keyboard") and **Security Camera** blocks and items, their screens, recipe, loot table and resources. Their functions that were useful are still available on the MC Command Tablet (recall drones, send drones to the aimed block) through the shared `/mctech` commands, which are unchanged.
- Removed the camera-based **paddock escape alerts** (`PaddockEscapeMonitor`). **Escape alerts are not available in this build.** Dome-native escape detection, independent of cameras, is planned as part of the Climate Dome work and is required before a final release.

### Changed

- Paddock Perimeter Tool: boundaries are still saved exactly as before, but the activation message no longer says cameras detect escapes. It now states that camera-based escape detection has been removed and the boundary does not currently trigger alerts.
- `tools/validate_project.py` no longer expects the Security Camera language keys and now fails if the removed legacy resources or references reappear.

### Existing worlds and saved data (read before updating a world)

- Back up a world before opening it with this build.
- Intended behaviour: any Security Monitor, Control Station or Security Camera blocks left in an existing world disappear (become air) and the three items disappear from inventories, chests, ender chests, item frames and dropped items. **This depends on how Minecraft/NeoForge treats unregistered block and item ids and has not been tested yet.** See the legacy-world migration section of `TEST_CHECKLIST.md`.
- Removing items and blocks is permanent for the player: nothing converts them into another item.
- The list of Security Camera positions stored in the paddock save data (`mantahcorp_paddock_security.dat`, key `cameras`) is no longer used. It is not deleted: it is read as opaque data and written back unchanged, so no saved information is discarded and an older build can still read it.
- Paddock boundaries created with the Paddock Perimeter Tool are kept unchanged.

## 0.1.0-alpha1 — Initial island-security test build

- Added animated BRAD-X ground security unit with owner assignment, follow, hold, area patrol and saved waypoint patrol routes.
- Added patrol-time dinosaur detection and Jurassic Reborn scan reports.
- Added BRAD tranquilizer command with a visible dart trail, using Jurassic Reborn 1.4.2's native tranquilization method.
- Added four individually rendered quad-rotor drones for dinosaur containment.
- Added subtle particle perimeter, sedative gas command and collision-checked dinosaur transport.
- Added squad-integrity release behaviour and target AI/gravity restoration.
- Added BRAD battery, low-power return, charging dock registration and recharge.
- Added original models, textures, animations, recipes, language entries and Modrinth project icon.
