#!/usr/bin/env python3
"""Regenerate the original security-door models and pixel-art textures."""
import json
import math
import struct
import zlib
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mantahcorptech"
DATA = ASSETS.parent.parent / "data/mantahcorptech"
DOORS = {
    "sliding_security_door": (2, 3, (111, 130, 143)),
    "containment_security_door": (4, 4, (98, 109, 119)),
    "dome_entrance_door": (4, 3, (117, 129, 129)),
}
DIRECTIONS = {"north": 0, "east": 90, "south": 180, "west": 270}
STATUS = {"idle": (43, 149, 247), "open": (80, 246, 139), "locked": (255, 66, 75)}


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, separators=(",", ":")) + "\n", encoding="utf-8")


def png(path, width, height, pixel):
    def chunk(kind, payload):
        return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload))

    rows = bytearray()
    for y in range(height):
        rows.append(0)
        for x in range(width):
            rows.extend(pixel(x, y))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b""))


def shade(rgb, amount):
    return (*[max(0, min(255, v + amount)) for v in rgb], 255)


def plating(x, y, width, height, base, design):
    center = width / 2
    dx = abs(x + 0.5 - center)
    dy = abs(y + 0.5 - height / 2)
    grain = (13 * x + 7 * y + x * y % 19) % 7 - 3
    if dx <= 1 or y in (0, height - 1) or x in (0, width - 1):
        return shade(base, -69)
    if min(x, width - 1 - x) <= 2 or min(y, height - 1 - y) <= 2:
        return shade(base, 42 if y < height // 2 else -17)
    if design == "sliding_security_door":
        if abs(dy - dx * 1.15) <= 4:
            return shade(base, -36 + grain)
        if dx <= 4 and dy < 13:
            return shade(base, 29 + grain)
    elif design == "containment_security_door":
        distance = math.hypot(dx, dy)
        if distance < 14:
            return shade(base, 38 if 10 <= distance < 12 else -47 if distance > 7 else -20)
        if abs(dy - dx) <= 5 or dy < 3:
            return shade(base, -41 + grain)
        if 19 <= dx <= 27 and 22 <= dy <= 26:
            return shade((145, 119, 62) if (x + y) % 8 < 4 else (48, 49, 50), grain)
    else:
        if dy < 5 or 11 < dy < 13:
            return shade(base, -30 + grain)
        if dx < 19 and 13 < dy < 20:
            return shade((63, 117, 128), -16 if x % 4 == 0 else grain)
    if x % 16 in (2, 13) and y % 16 in (3, 12):
        return shade(base, -32)
    return shade(base, (8 if y % 16 < 2 else -7 if y % 16 == 15 else 2) + grain)


def reader_pixel(x, y, color, unlocked):
    if x in (0, 15) or y in (0, 31):
        return (47, 57, 68, 255)
    if x in (1, 14) or y in (1, 30):
        return (154, 174, 193, 255)
    ring = 12 <= y <= 17 and x in (5, 10) and (not unlocked or x == 5 or y <= 14)
    ring |= y in (10, 11) and 6 <= x <= 9
    body = 16 <= y <= 23 and 4 <= x <= 11
    return shade(color, 72 if ring or body else -55 if x % 4 == 0 or y % 4 == 0 else -28)


def texture(name):
    return "mantahcorptech:block/security_doors/" + name


def model(name):
    return {"model": texture(name)}


def cuboid(start, end, front, front_uv, side="metal"):
    u, v, right, bottom = front_uv
    return {"from": start, "to": end, "faces": {
        "north": {"texture": "#" + front, "uv": [right, v, u, bottom]},
        "south": {"texture": "#" + front, "uv": [u, v, right, bottom]},
        **{face: {"texture": "#" + side, "uv": [1, 1, 4, 15]}
           for face in ("east", "west", "up", "down")},
    }}


def make_door(name, width, height, base):
    png(ASSETS / f"textures/block/security_doors/{name}.png", width * 16, height * 16,
        lambda x, y: plating(x, y, width * 16, height * 16, base, name))
    model_dir = ASSETS / "models/block/security_doors"
    textures = {"metal": texture("metal"), "face": texture(name), "particle": texture("metal")}
    multipart = []
    for row in range(height):
        for column in range(width):
            for travel in range(9):
                remaining = min(16, 16 * (width // 2 - min(column, width - 1 - column)) - travel * width)
                if remaining <= 0:
                    continue
                panel_left = column < width // 2
                left = 0 if panel_left else 16 - remaining
                shift = travel * width * (1 if panel_left else -1)
                u = (column * 16 + left + shift) / width
                v = (height - 1 - row) * 16 / height
                part = f"{name}_{column}_{row}_{travel}"
                element = cuboid([left, 0, 6], [left + remaining, 16, 10], "face",
                                 [u, v, u + remaining / width, v + 16 / height])
                write_json(model_dir / f"{part}.json", {"textures": textures, "elements": [element]})
                for facing, rotation in DIRECTIONS.items():
                    multipart.append({"when": {"facing": facing, "column": str(column),
                                              "row": str(row), "travel": str(travel)},
                                      "apply": {**model(part), "y": rotation}})
    for facing, rotation in DIRECTIONS.items():
        for condition, trim in (({"column": "0"}, "jamb_left"),
                                ({"column": str(width - 1)}, "jamb_right"),
                                ({"row": str(height - 1)}, "head_track")):
            multipart.append({"when": {"facing": facing, **condition},
                              "apply": {**model(trim), "y": rotation}})
        for status, steps in (("locked", None), ("idle", "0"), ("open", "1|2|3|4|5|6|7|8")):
            when = {"facing": facing, "column": "0", "row": "0", "locked": str(status == "locked").lower()}
            if steps is not None:
                when["travel"] = steps
            multipart.append({"when": when, "apply": {**model("reader_" + status), "y": rotation}})
    write_json(ASSETS / f"blockstates/{name}.json", {"multipart": multipart})
    preview = cuboid([1, 0, 6], [15, 16, 10], "face", [0, 0, 16, 16])
    write_json(ASSETS / f"models/item/{name}.json",
               {"parent": "minecraft:block/block", "textures": textures, "elements": [preview]})
    write_json(DATA / f"loot_table/blocks/{name}.json", {
        "type": "minecraft:block", "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}],
                                             "entries": [{"type": "minecraft:item", "name": "mantahcorptech:" + name}]}],
    })


def make_modular():
    model_dir = ASSETS / "models/block/security_doors"
    block_id = "modular_security_door"
    write_json(model_dir / "modular_empty.json", {"textures": {"particle": texture("metal")}})
    multipart = [{"apply": model("modular_empty")}]
    loot = []
    for style, name in enumerate(DOORS):
        loot.append({"type": "minecraft:item", "name": "mantahcorptech:" + name,
                     "conditions": [{"condition": "minecraft:block_state_property", "block": "mantahcorptech:" + block_id,
                                     "properties": {"style": str(style)}}]})
        tex = {"face": texture(name), "metal": texture("metal"), "particle": texture("metal")}
        for right in (False, True):
            for fill in range(1, 17):
                left = 16 - fill if right else 0
                part = f"modular_{style}_{int(right)}_{fill}"
                element = cuboid([left, 0, 6], [left + fill, 16, 10], "face",
                                 [left, 4, left + fill, 12])
                write_json(model_dir / f"{part}.json", {"textures": tex, "elements": [element]})
                for facing, rotation in DIRECTIONS.items():
                    multipart.append({"when": {"style": str(style), "right": str(right).lower(),
                                              "fill": str(fill), "facing": facing},
                                      "apply": {**model(part), "y": rotation}})
    for facing, rotation in DIRECTIONS.items():
        for indicator, status in enumerate(STATUS):
            multipart.append({"when": {"facing": facing, "root": "true", "indicator": str(indicator)},
                              "apply": {**model("reader_" + status), "y": rotation}})
    write_json(ASSETS / f"blockstates/{block_id}.json", {"multipart": multipart})
    write_json(DATA / f"loot_table/blocks/{block_id}.json", {
        "type": "minecraft:block", "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}],
                                             "entries": loot}],
    })


def main():
    png(ASSETS / "textures/block/security_doors/metal.png", 16, 16,
        lambda x, y: shade((77, 89, 104), 15 if x in (2, 13) else -15 if x % 4 == 0 else 0))
    for trim, start, end in (("jamb_left", [0, 0, 3], [0.75, 16, 13]),
                             ("jamb_right", [15.25, 0, 3], [16, 16, 13]),
                             ("head_track", [0, 15.25, 2.75], [16, 16, 13.25])):
        write_json(ASSETS / f"models/block/security_doors/{trim}.json", {
            "textures": {"metal": texture("metal"), "particle": texture("metal")},
            "elements": [cuboid(start, end, "metal", [0, 0, 16, 16])],
        })
    for status, color in STATUS.items():
        name = "reader_" + status
        png(ASSETS / f"textures/block/security_doors/{name}.png", 16, 32,
            lambda x, y: reader_pixel(x, y, color, status == "open"))
        write_json(ASSETS / f"models/block/security_doors/{name}.json", {
            "textures": {"screen": texture(name), "metal": texture("metal"), "particle": texture("metal")},
            "elements": [cuboid([0, 3, 4], [3, 13, 12], "screen", [0, 0, 16, 16])],
        })
    for name, options in DOORS.items():
        make_door(name, *options)
    make_modular()
    png(ASSETS / "textures/item/security_keycard.png", 16, 16,
        lambda x, y: (0, 0, 0, 0) if not (2 <= x <= 13 and 4 <= y <= 11)
        else (37, 61, 93, 255) if x in (2, 13) or y in (4, 11)
        else (238, 198, 104, 255) if 4 <= x <= 6 and 7 <= y <= 9
        else (53, 161, 225, 255) if y == 6 else (161, 193, 215, 255))
    write_json(ASSETS / "models/item/security_keycard.json",
               {"parent": "minecraft:item/generated", "textures": {"layer0": "mantahcorptech:item/security_keycard"}})


if __name__ == "__main__":
    main()
