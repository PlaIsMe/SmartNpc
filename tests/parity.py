"""Compare the standalone data files with Smart NPC 26.4.1 in local Git history."""

import gzip
import io
import json
import re
import subprocess
from pathlib import Path

import nbtlib

ROOT = Path(__file__).resolve().parents[1]
REV = "9b6b82f0c78d6ecb0470d1ab29ba1fadcecea3ca"
DATA = "common/src/main/resources/data/smart_npc/"
SRC = "common/src/main/java/com/pla/smart_npc/"


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)


def baseline():
    entries = git("ls-tree", "-r", REV).decode().splitlines()
    paths = {entry.split("\t")[1]: entry.split("\t")[0].split()[2] for entry in entries}
    selected = [
        p for p in paths if p.endswith((".java", ".blueprint", ".json", ".png"))
    ]
    stream = io.BytesIO(
        subprocess.run(
            ["git", "cat-file", "--batch"],
            cwd=ROOT,
            check=True,
            input="".join(paths[p] + "\n" for p in selected).encode(),
            stdout=subprocess.PIPE,
        ).stdout
    )
    files = {}
    for path in selected:
        data = stream.read(int(stream.readline().split()[-1]))
        assert stream.read(1) == b"\n"
        files[path] = data
    return files


def load(name):
    source = (ROOT / "BP/scripts/data" / (name + ".js")).read_text("utf8")
    return json.loads(source.split("=", 1)[1].strip().rstrip(";"))


def main():
    files = baseline()
    roster = (
        files[SRC + "config/SmartNpcNamesConfig.java"]
        .decode()
        .split("DEFAULT_PLAYER_NPC_NAMES = List.of(", 1)[1]
        .split(");", 1)[0]
    )
    assert [r.split("|") for r in re.findall('"([^"]+)"', roster)] == load("roster")
    assert json.loads(files[DATA + "generated_inventory/minecraft.json"])[
        "items"
    ] == load("supplies")
    assert json.loads(files[DATA + "mobs_equipment/minecraft.json"]) == load(
        "equipment"
    )
    chat = load("chat")
    source_chat = {
        k: v
        for k, v in files.items()
        if k.startswith(DATA + "chat/") and k.endswith(".json")
    }
    assert {
        DATA + "chat/" + lang + "/" + name + ".json": lines
        for lang, pool in chat.items()
        for name, lines in pool.items()
    } == {k: json.loads(v) for k, v in source_chat.items()}
    plans = load("plans")
    assert set(plans) == {Path(k).stem for k in files if k.endswith(".blueprint")}
    for name, plan in plans.items():
        root = nbtlib.File.parse(
            io.BytesIO(gzip.decompress(files[DATA + "builds/" + name + ".blueprint"]))
        )
        assert root["version"] == 1
        assert [plan[k] for k in "whd"] == [root["size_" + k] for k in "xyz"]
        assert plan["palette"] == [
            [
                entry["Name"].removeprefix("minecraft:"),
                dict(entry.get("Properties", {})),
            ]
            for entry in root["palette"]
        ]
        packed = root["blocks"].astype(">i4").tobytes()
        assert len(plan["cells"]) == plan["w"] * plan["h"] * plan["d"]
        assert all(
            ord(ch) - 65 == int.from_bytes(packed[i * 2 : i * 2 + 2], "big")
            for i, ch in enumerate(plan["cells"])
        )
    for src, dest in [
        ("gui/smart_npc_logo", "RP/pack_icon"),
        ("item/inventory_viewer", "RP/textures/items/inspector"),
        ("item/player_npc_spawn_egg", "RP/textures/items/npc_egg"),
    ]:
        assert (
            files["common/src/main/resources/assets/smart_npc/textures/" + src + ".png"]
            == (ROOT / (dest + ".png")).read_bytes()
        )
    goals = set(
        re.findall(
            r"new (\w+Goal)\(", files[SRC + "entity/PlayerNpcEntity.java"].decode()
        )
    )
    print(
        "Baseline",
        REV,
        "Java files",
        sum(p.endswith(".java") for p in files),
        "goal constructor names",
        len(goals),
    )
    print(
        "Matched roster, equipment, inventory pools, icons,",
        len(source_chat),
        "chat files,",
        len(plans),
        "blueprints and",
        sum(len(v["cells"]) for v in plans.values()),
        "cells",
    )


if __name__ == "__main__":
    main()
