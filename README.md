# Mantah Corp: Advanced Security

Minecraft 1.21.1 · NeoForge 21.1.267 · Java 21

This repository contains the build workflow for the Mantah Corp Technology add-on targeting the supplied Dinosaur Park modpack.

## Build the JAR

1. Open the **Actions** tab.
2. Select **Build Mantah Corp Mod**.
3. Choose **Run workflow** and run it from `main`.
4. Open the completed run and download the artifact named `mantahcorptech-0.1.0-alpha1`.
5. Extract the artifact ZIP. Inside is `mantahcorptech-0.1.0-alpha1.jar`.

The workflow decodes the committed compact source bundle, validates JSON resources, builds with Gradle 9.2.1 / Java 21 and uploads the compiled JAR.

Do not upload the source archive or Actions artifact ZIP to Modrinth as a mod. Upload only the compiled `.jar`.

## Target dependencies

- Minecraft 1.21.1
- NeoForge 21.1.267
- Jurassic Reborn 1.4.2
- GeckoLib NeoForge 4.9.5
