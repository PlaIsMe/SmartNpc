"""Check the NPC render wiring against local Mojang resource_pack samples. No game assets are copied."""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def read(path):
    return json.loads(re.sub(r"(?m)^\s*//.*$", "", path.read_text("utf-8-sig")))


def verify(resource_pack):
    rp = ROOT / "RP"
    npc = read(rp / "entity/npc.entity.json")["minecraft:client_entity"]["description"]
    bp = read(ROOT / "BP/entities/npc.json")["minecraft:entity"]["description"]
    assert bp["identifier"] == npc["identifier"]
    assert all(prop["client_sync"] for prop in bp["properties"].values())
    geometry = read(resource_pack / "models/entity/humanoid.custom.geo.json")[
        "minecraft:geometry"
    ][0]
    assert geometry["description"]["identifier"] == npc["geometry"]["default"]
    bones = {b["name"].lower() for b in geometry["bones"]}
    actions = read(rp / "animations/actions.json")["animations"]
    clips = dict(actions)
    for file in ["player", "humanoid"]:
        clips.update(
            read(resource_pack / ("animations/" + file + ".animation.json"))[
                "animations"
            ]
        )
    render = read(rp / "render_controllers/npc.json")["render_controllers"]
    assert set(npc["render_controllers"]) <= render.keys()
    active = set()
    for node in npc["scripts"]["animate"]:
        active.update([node] if isinstance(node, str) else node.keys())
    assert active == npc["animations"].keys()
    for alias in active:
        name = npc["animations"][alias]
        assert name in clips, name
        unknown = {b.lower() for b in clips[name].get("bones", {})} - bones
        assert not unknown, (alias, unknown)
    linked = {
        int(x) for x in re.findall(r"smart_npc:pose'\) == (\d+)", json.dumps(npc))
    }
    assert linked == set(range(16))
    print(
        len(active),
        "clip bindings including",
        len(actions),
        "NPC animations. All pose selectors and bone names resolve.",
    )


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
