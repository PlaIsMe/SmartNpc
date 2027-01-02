"""Build a reproducible .mcaddon containing a behavior and a resource .mcpack."""

import argparse
import json
from io import BytesIO
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "delivery/SmartNPC.mcaddon"


def pack_files(name):
    for path in sorted((ROOT / name).rglob("*")):
        if path.is_file() and path.suffix in {".png", ".js", ".json", ".lang"}:
            if path.suffix == ".json":
                json.loads(path.read_text("utf8"))
            yield path.relative_to(ROOT / name).as_posix(), path.read_bytes()
    if name == "BP":
        for filename in ["LICENSE.md", "NOTICE.md"]:
            yield filename, (ROOT / filename).read_bytes()


def read_packs(output=OUTPUT):
    with ZipFile(output) as addon:
        assert addon.testzip() is None
        for name in ("BP", "RP"):
            with ZipFile(BytesIO(addon.read("SmartNPC_" + name + ".mcpack"))) as pack:
                assert pack.testzip() is None
                yield name, pack


def build(output=OUTPUT):
    output.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(output, "w") as addon:
        for name in ("RP", "BP"):
            stream = BytesIO()
            with ZipFile(stream, "w") as pack:
                for path, data in pack_files(name):
                    pack.writestr(ZipInfo(path), data, compress_type=ZIP_DEFLATED)
            addon.writestr(ZipInfo("SmartNPC_" + name + ".mcpack"), stream.getvalue())
    manifests = {}
    for name, pack in read_packs(output):
        manifests[name] = json.loads(pack.read("manifest.json"))
        assert dict(pack_files(name)) == {k: pack.read(k) for k in pack.namelist()}
        if name == "BP":
            assert manifests[name]["modules"][1]["entry"] in pack.namelist()
    dep = manifests["BP"]["dependencies"][0]
    for field in ("uuid", "version"):
        assert dep[field] == manifests["RP"]["header"][field]
    print(output, output.stat().st_size)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output-directory", type=Path, default=OUTPUT.parent)
    args = parser.parse_args()
    build(args.output_directory.resolve() / OUTPUT.name)
