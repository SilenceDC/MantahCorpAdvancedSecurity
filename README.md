# Mantah Corp: Advanced Security

Minecraft 1.21.1 · NeoForge 21.1.267 · Java 21

This repository contains the GitHub Actions build for the Mantah Corp Technology mod targeting the supplied Dinosaur Park modpack.

## One-time source upload

1. Download the source archive: [MantahCorpAdvancedSecurity_BuildReady_Source.zip](https://github.com/SilenceDC/MantahCorpAdvancedSecurity).
2. In this repository, select **Add file → Upload files**.
3. Upload `MantahCorpAdvancedSecurity_BuildReady_Source.zip` to the repository root and commit it to `main`.

That upload automatically starts the build workflow.

## Download the compiled JAR

1. Open the **Actions** tab.
2. Select the latest **Build Mantah Corp Mod** run.
3. When it succeeds, download the artifact named `mantahcorptech-0.1.0-alpha1`.
4. Extract the artifact ZIP. Inside is `mantahcorptech-0.1.0-alpha1.jar`.

Do not upload the source ZIP or the Actions artifact ZIP to Modrinth as a mod. Upload only the compiled `.jar`.

## Target dependencies

- Minecraft 1.21.1
- NeoForge 21.1.267
- Jurassic Reborn 1.4.2
- GeckoLib NeoForge 4.9.5
