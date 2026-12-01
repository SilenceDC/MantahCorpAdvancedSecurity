# Mantah Corp: Advanced Security

Minecraft 1.21.1 · NeoForge 21.1.267 · Java 21

This repository builds the Mantah Corp Technology add-on for the Dinosaur Park modpack. The source archive is uploaded separately as `MantahCorpAdvancedSecurity_BuildReady_Source.zip`.

## Build

The GitHub Actions workflow extracts the source archive, builds it with Gradle 9.2.1, and uploads the compiled mod JAR as a workflow artifact.

After the archive has been uploaded to the repository root, open **Actions → Build Mantah Corp Mod** and download the artifact named `mantahcorptech-0.1.0-alpha1`.

Do not upload the source ZIP to Modrinth as a mod. Upload only the compiled `.jar`.

## Target dependencies

- Minecraft 1.21.1
- NeoForge 21.1.267
- Jurassic Reborn 1.4.2
- GeckoLib NeoForge 4.9.5
