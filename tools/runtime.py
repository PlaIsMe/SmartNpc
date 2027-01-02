"""Run in a dedicated, disposable official BDS installation, never a live world."""

import json
import os
import subprocess
import sys
import threading
import time
import uuid
from pathlib import Path

from build import ROOT, build, read_packs


def test(server, suite=True, restart=False):
    key = "smart_test_" + uuid.uuid4().hex[:10]
    folder = server / "worlds" / key
    folder.mkdir(parents=True)
    props = server / "server.properties"
    original = props.read_bytes()
    port = 41000 + os.getpid() % 10000
    for pack, archive in read_packs():
        for path in archive.namelist():
            kind = "behavior" if pack == "BP" else "resource"
            target = folder / (kind + "_packs") / pack / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(archive.read(path))
            if path == "manifest.json":
                h = json.loads(target.read_text("utf8"))["header"]
                (folder / ("world_" + kind + "_packs.json")).write_text(
                    json.dumps([{"pack_id": h["uuid"], "version": h["version"]}])
                )
    scripts = folder / "behavior_packs/BP/scripts"
    if suite:
        (scripts / "runtime.js").write_bytes((ROOT / "tests/runtime.js").read_bytes())
        with (scripts / "main.js").open("a") as f:
            f.write('\nimport "./runtime.js";\n')
    lines = []
    proc = None
    try:
        props.write_text(f"""level-name={key}
allow-cheats=true
allow-list=true
online-mode=true
enable-lan-visibility=false
server-port={port}
server-portv6={port + 1}
content-log-file-enabled=true
content-log-console-output-enabled=true
view-distance=5
tick-distance=4
max-threads=3
level-seed=1234
player-idle-timeout=0
pause-when-empty-seconds=-1
""")

        def launch():
            return subprocess.Popen(
                [
                    str(
                        server
                        / (
                            "bedrock_server.exe"
                            if os.name == "nt"
                            else "bedrock_server"
                        )
                    )
                ],
                cwd=server,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                stdin=subprocess.PIPE,
                text=True,
                encoding="utf8",
                errors="replace",
            )

        def log():
            for line in proc.stdout:
                lines.append(line)
                if any(
                    w in line.lower()
                    for w in [
                        "error",
                        "warn",
                        "smart",
                        "version:",
                        "test",
                        "fail",
                        "scripts",
                    ]
                ):
                    print(line.rstrip(), flush=True)

        proc = launch()
        output = threading.Thread(target=log, daemon=True)
        output.start()

        def command(value):
            proc.stdin.write(value + "\n")
            proc.stdin.flush()

        def wait(marker, limit):
            end = time.monotonic() + limit
            while time.monotonic() < end and proc.poll() is None:
                if any(marker in s for s in lines):
                    return
                time.sleep(0.1)
            raise RuntimeError("No " + marker + " in " + str(folder / "runtime.log"))

        wait("Server started", 45)
        command("gamerule domobspawning false")
        command("time set day")
        command("tickingarea add circle 0 200 0 2 smart_test")
        time.sleep(2)
        if suite:
            command("scriptevent smart_test:start go")
            wait("TEST DONE", 60)
        else:
            command("fill -6 199 -6 6 199 6 grass_block")
            command("summon smart_npc:player_npc 0 200 0")
            time.sleep(3)
            command("testfor @e[type=smart_npc:player_npc]")
            wait("Found ", 5)
            if restart:
                expected = next(
                    line.split("Found ", 1)[1].strip()
                    for line in lines
                    if "Found " in line
                )
                command("stop")
                proc.wait(15)
                output.join(5)
                (folder / "first.log").write_text("".join(lines), "utf8")
                lines.clear()
                proc = launch()
                output = threading.Thread(target=log, daemon=True)
                output.start()
                wait("Server started", 45)
                time.sleep(4)
                command("testfor @e[type=smart_npc:player_npc]")
                wait("Found " + expected, 8)
                print("TEST PASS restarted world preserved " + expected)
        if any(
            "TEST FAIL" in s or "error]" in s.lower() or "[error" in s.lower()
            for s in lines
        ):
            raise RuntimeError("Runtime error")
    finally:
        if proc and proc.poll() is None:
            command("stop")
            try:
                proc.wait(12)
            except subprocess.TimeoutExpired:
                proc.kill()
        props.write_bytes(original)
        (folder / "runtime.log").write_text("".join(lines), "utf8")
        print(folder / "runtime.log")


if __name__ == "__main__":
    build()
    test(
        Path(sys.argv[1]).resolve(),
        "--smoke" not in sys.argv and "--restart" not in sys.argv,
        "--restart" in sys.argv,
    )
