#!/usr/bin/env python3
"""Static source/resource validation for Mantah Corp: Advanced Security."""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources"
ASSET = RES / "assets/mantahcorptech"
errors: list[str] = []


def load_json(path: Path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:
        errors.append(f"Invalid JSON {path.relative_to(ROOT)}: {exc}")
        return None


json_files = sorted(RES.rglob("*.json"))
json_data = {p: load_json(p) for p in json_files}

# Validate the geometry model and ensure every animation only targets an existing bone.
for model_name, animation_name in [
    ("brad.geo.json", "brad.animation.json"),
    ("brad_x.geo.json", "brad_x.animation.json"),
    ("containment_drone.geo.json", "containment_drone.animation.json"),
]:
    model_path = ASSET / "geo" / model_name
    animation_path = ASSET / "animations" / animation_name
    model = json_data.get(model_path)
    animation = json_data.get(animation_path)
    if not isinstance(model, dict) or not isinstance(animation, dict):
        continue
    geometries = model.get("minecraft:geometry", [])
    if not geometries:
        errors.append(f"No minecraft:geometry array in {model_path.relative_to(ROOT)}")
        continue
    bones = geometries[0].get("bones", [])
    bone_names = {b.get("name") for b in bones}
    if model_name == "brad_x.geo.json":
        required = {"left_arm", "right_arm", "left_forearm", "right_forearm",
                    "left_thigh", "right_thigh", "left_shin", "right_shin", "neck"}
        if not required <= bone_names or "front_left_leg" in bone_names:
            errors.append("BRAD-X must have an upright biped skeleton separate from standard BRAD")
    if model_name == "brad_x.geo.json":
        if "antenna" in bone_names or not {"eyes_red", "eyes_white", "jaw"} <= bone_names:
            errors.append("BRAD requires independent eye sets, a movable jaw and no antenna")
        for clip in animation.get("animations", {}).values():
            if {"eyes_white", "eyes_red"} & clip.get("bones", {}).keys():
                errors.append("BRAD eye visibility must be controlled by the synced firing flag")
    for bone in bones:
        if "parent" in bone and bone["parent"] not in bone_names:
            errors.append(f"Missing parent for {bone['name']}")
        for cube in bone.get("cubes", []):
            if isinstance(cube.get("uv"), dict):
                atlas = geometries[0]["description"]
                for face in cube["uv"].values():
                    u, v = face["uv"]
                    w, h = face["uv_size"]
                    if min(u, v) < 0 or u+w > atlas["texture_width"] or v+h > atlas["texture_height"]:
                        errors.append(f"Face UV outside atlas in {model_name} bone {bone['name']}")
            if isinstance(cube.get("uv"), list) and len(cube.get("size", [])) == 3:
                u, v = cube["uv"]
                w, h, d = cube["size"]
                atlas = geometries[0]["description"]
                if min(u, v) < 0 or u + 2 * (w + d) > atlas["texture_width"] or v + d + h > atlas["texture_height"]:
                    errors.append(f"UV outside atlas in {model_name} bone {bone['name']}")
    for animation_key, animation_body in animation.get("animations", {}).items():
        for bone_name in animation_body.get("bones", {}):
            if bone_name not in bone_names:
                errors.append(f"Animation {animation_key} references missing bone '{bone_name}'")
    for bone in bones:
        for cube in bone.get("cubes", []):
            origin = cube.get("origin", [])
            size = cube.get("size", [])
            if len(origin) != 3 or len(size) != 3 or any(float(v) <= 0 for v in size):
                errors.append(f"Invalid cube geometry in {model_path.relative_to(ROOT)} bone {bone.get('name')}")

# Verify every model texture reference resolves to a PNG in the resource tree.
for path, data in json_data.items():
    if not isinstance(data, dict):
        continue
    for key in ("textures", "texture"):
        ref = data.get(key)
        if isinstance(ref, str):
            normalized = ref.removeprefix("minecraft:").removeprefix("mantahcorptech:")
            if ":" in ref:
                candidate = ASSET / "textures" / (normalized + ("" if normalized.endswith(".png") else ".png"))
                if not candidate.exists():
                    errors.append(f"Missing texture {candidate.relative_to(ROOT)} referenced by {path.relative_to(ROOT)}")
        elif isinstance(ref, dict):
            for value in ref.values():
                if isinstance(value, str) and value.startswith("mantahcorptech:"):
                    rel = value.split(":", 1)[1]
                    candidate = ASSET / "textures" / (rel + ("" if rel.endswith(".png") else ".png"))
                    if not candidate.exists():
                        errors.append(f"Missing texture {candidate.relative_to(ROOT)} referenced by {path.relative_to(ROOT)}")

# Validate all block/item localization entries used by this project.
lang_path = ASSET / "lang/en_us.json"
lang = json_data.get(lang_path) or {}
expected_lang_keys = [
    "itemGroup.mantahcorptech.main",
    "item.mantahcorptech.brad_x_deployment_beacon",
    "item.mantahcorptech.mc_command_tablet",
    "item.mantahcorptech.containment_controller",
    "block.mantahcorptech.brad_charging_dock",
    "entity.mantahcorptech.brad_x",
    "entity.mantahcorptech.capture_drone",
    "item.mantahcorptech.dinosaur_tracking_tag",
    "block.mantahcorptech.emergency_control_panel",
    "item.mantahcorptech.emergency_control_panel",
    "item.mantahcorptech.paddock_perimeter_tool",
]
for key in expected_lang_keys:
    if key not in lang:
        errors.append(f"Missing localization key: {key}")

# The Security Monitor, Control Station and Security Camera features were removed.
# Guard against any of their resources or registrations coming back by accident.
legacy_ids = ("security_monitor", "security_control_station", "security_camera")
for path in RES.rglob("*"):
    if path.is_file() and any(legacy in path.name for legacy in legacy_ids):
        errors.append(f"Removed legacy resource still present: {path.relative_to(ROOT)}")
for key in lang:
    if any(legacy in key for legacy in legacy_ids):
        errors.append(f"Removed legacy localization key still present: {key}")

# Verify the version-pinned mod metadata has no unknown placeholders.
door_ids = ("sliding_security_door", "containment_security_door", "dome_entrance_door")
for door_id in (*door_ids, "modular_security_door"):
    blockstate = json_data.get(ASSET / f"blockstates/{door_id}.json", {})
    parts = blockstate.get("multipart", [])
    if not parts:
        errors.append(f"Missing animation blockstates for {door_id}")
    for part in parts:
        model_name = part["apply"]["model"].removeprefix("mantahcorptech:")
        if ASSET / f"models/{model_name}.json" not in json_data:
            errors.append(f"Missing door model {model_name}")
    loot = json_data.get(RES / f"data/mantahcorptech/loot_table/blocks/{door_id}.json")
    if not loot:
        errors.append(f"Missing loot for {door_id}")
    if door_id in door_ids and not json_data.get(ASSET / f"models/item/{door_id}.json"):
        errors.append(f"Missing inventory model for {door_id}")
    if f"block.mantahcorptech.{door_id}" not in lang:
        errors.append(f"Missing door name for {door_id}")

if not json_data.get(ASSET / "models/item/security_keycard.json"):
    errors.append("Missing keycard inventory model")
if "item.mantahcorptech.security_keycard" not in lang:
    errors.append("Missing keycard name")

for item in (*door_ids, "security_keycard"):
    recipe = json_data.get(RES / f"data/mantahcorptech/recipe/{item}.json", {})
    if recipe.get("result", {}).get("id") != f"mantahcorptech:{item}":
        errors.append(f"Missing or invalid door crafting recipe for {item}")

sounds = json_data.get(ASSET / "sounds.json", {})
for event in ("open", "close", "denied"):
    entry = sounds.get(f"security_door.{event}", {})
    if not entry.get("sounds") or entry.get("subtitle") not in lang:
        errors.append(f"Missing sound or subtitle for security_door.{event}")
    for sound in entry.get("sounds", []):
        if sound.get("type") != "event" or not sound.get("name", "").startswith("minecraft:"):
            errors.append(f"Expected a vanilla event reference for security_door.{event}")

toml_path = RES / "META-INF/neoforge.mods.toml"
toml = toml_path.read_text(encoding="utf-8") if toml_path.exists() else ""
for placeholder in ("mod_id", "mod_name", "mod_version", "neo_version", "minecraft_version"):
    if f"${{{placeholder}}}" not in toml:
        errors.append(f"neoforge.mods.toml is missing expected property placeholder ${{{placeholder}}}")

# Basic source-integrity checks for the integration entrypoints.
required_source_files = [
    ROOT / "build.gradle",
    ROOT / "settings.gradle",
    ROOT / "src/main/java/com/mantahcorp/technology/MantahCorpTechnology.java",
    ROOT / "src/main/java/com/mantahcorp/technology/entity/BradEntity.java",
    ROOT / "src/main/java/com/mantahcorp/technology/entity/CaptureDroneEntity.java",
    ROOT / "src/main/java/com/mantahcorp/technology/util/JurassicRebornBridge.java",
]
for path in required_source_files:
    if not path.exists():
        errors.append(f"Missing required source file: {path.relative_to(ROOT)}")

# Keep accidental API/package regressions easy to spot.
for path in (ROOT / "src/main/java").rglob("*.java"):
    source = path.read_text(encoding="utf-8")
    if "this.navigation" in source:
        errors.append(f"Private navigation field access remains in {path.relative_to(ROOT)}")
    if "com.geckolib." in source:
        errors.append(f"Unexpected GeckoLib package prefix in {path.relative_to(ROOT)}")
    if "ModBlocks.SECURITY_" in source or "ModItems.SECURITY_" in source or "PaddockEscapeMonitor" in source:
        errors.append(f"Reference to a removed legacy security feature in {path.relative_to(ROOT)}")

if errors:
    print("STATIC VALIDATION FAILED")
    for error in errors:
        print(f" - {error}")
    sys.exit(1)

print(f"Static validation passed: {len(json_files)} JSON resources, model/animation bone references, textures, language keys, legacy-removal guard, metadata placeholders and source entrypoints checked.")
