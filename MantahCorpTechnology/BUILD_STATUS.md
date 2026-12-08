# Build status — Mantah Corp: Advanced Security

## Source validation completed

- Target is Minecraft 1.21.1, NeoForge 21.1.267, Java 21, Jurassic Reborn 1.4.2, and GeckoLib 4.9.5.
- `tools/validate_project.py` passes: JSON resources, model/animation bone references, textures, language keys, metadata placeholders, and source entrypoints were checked.
- The supplied Jurassic Reborn 1.4.2 JAR was inspected. Its metadata declares mod id `jurassicreborn`, version `1.4.2`; `DinosaurEntity` exposes `isSleeping()`, `setSleeping(boolean)`, and `tranquilize(int)`, which the integration bridge calls reflectively.
- The Gradle build uses NeoForge's `net.neoforged.gradle.userdev` plugin `7.1.38` and Gradle `9.2.1`, matching the official 1.21.1 NeoGradle MDK configuration.

## What is not verified

A compiled mod JAR and an in-game launch test have **not** been completed. The authoring runtime has Java 21 but does not have Gradle installed or a Gradle distribution cached. DNS lookups for `services.gradle.org`, `plugins.gradle.org`, `maven.neoforged.net`, and `api.modrinth.com` failed during the attempted build, so the build tool and required development dependencies could not be downloaded.

The `build.ps1` and `build.sh` scripts now prefer a system Gradle 9.2.1 if present, otherwise download that version. The GitHub Actions workflow in `.github/workflows/build.yml` builds the project and uploads the resulting JAR as an Actions artifact on pushes to `main`, pull requests, or manual dispatch. This workflow has not yet been run in this environment.

Do not upload this source ZIP to Modrinth as a mod file. Upload only `dist/mantahcorptech-0.1.0-alpha1.jar` after a successful Gradle build and in-game smoke test.

## Legacy security feature removal (Dome-Branch)

Status of the removal of the Security Monitor, Drone Control Station and Security Camera features and the camera-based escape alerts:

- **Implemented:** code, resources, language keys and validator changes are pushed to `Dome-Branch`.
- **Compiled:** not yet confirmed by a CI build of the final commit.
- **Tested in-game:** no.
- **Confirmed working:** no. The legacy-world migration test in `TEST_CHECKLIST.md` has not been run, so it is not known whether old blocks and items disappear cleanly on this NeoForge version.

The design and audit are in `CLIMATE_DOME_DESIGN.md`, section 3.1.
