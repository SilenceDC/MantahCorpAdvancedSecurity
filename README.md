# Mantah Corp: Advanced Security

Minecraft 1.21.1 · NeoForge 21.1.267 · Java 21

This repository contains the Mantah Corp Technology mod build targeting the supplied Dinosaur Park modpack.

## Build and download

1. Open the **Actions** tab.
2. Select **Build Mantah Corp Mod**.
3. Choose **Run workflow** and run it from `main` (source parts are maintained in `source-parts/`).
4. Open the completed run and download the artifact named `mantahcorptech-0.1.0-alpha1`.
5. Extract the artifact ZIP. Inside is `mantahcorptech-0.1.0-alpha1.jar`.

The workflow reassembles the compressed source archive, validates the resources, builds with Gradle 9.2.1 / Java 21, and uploads the compiled JAR.

Do not upload the source chunks or the Actions artifact ZIP to Modrinth as a mod. Upload only the compiled `.jar`.

## Target dependencies

- Minecraft 1.21.1
- NeoForge 21.1.267
- Jurassic Reborn 1.4.2
- GeckoLib NeoForge 4.9.5
