"""Offline smoke test. All profiles, configs and previews live under a temporary home."""

import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import tomllib
import zlib


def chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))


def check(home):
    project = home / "test project"
    project.mkdir()
    env = dict(os.environ, HOME=str(home), USERPROFILE=str(home), APPDATA=str(home / "roaming"),
               XDG_DATA_HOME=str(home / "data"), PINPOINT_DIR="")
    root = home / "roaming/MultiMC/instances/test/.minecraft/pinpoint"
    packet = root / "2026-12-18_15-00-00"
    packet.mkdir(parents=True)
    (root / "latest.txt").write_text(str(packet), encoding="utf-8")
    report = {"notes": [{"number": 1, "comment": "Тест", "target": {"npcId": "42"}}]}
    (packet / "report.json").write_text(json.dumps(report), encoding="utf-8")
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 2, 1, 8, 2, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress(bytes(7))) + chunk(b"IEND", b""))
    (packet / "screenshot.png").write_bytes(png)

    claude = project / ".mcp.json"
    codex = project / ".codex/config.toml"
    cursor = project / ".cursor/mcp.json"
    claude.write_text('{"mcpServers":{"other":{"command":"keep"}}}', encoding="utf-8")
    codex.parent.mkdir()
    codex.write_text('# keep\n[mcp_servers.other]\ncommand = "keep"\n', encoding="utf-8")
    command = [sys.executable, "-I", str(Path(__file__).with_name("pinpoint-mcp.py").resolve()), "--install"]

    def run(args, **kwargs):
        return subprocess.run(args, cwd=project, env=env, capture_output=True, timeout=20, **kwargs)

    run(command + ["--dry-run"], check=True)
    assert not cursor.exists()
    run(command, check=True)
    files = [claude, codex, cursor]
    original = [file.read_bytes() for file in files]
    run(command, check=True)
    assert original == [file.read_bytes() for file in files]
    servers = json.loads(claude.read_bytes())["mcpServers"]
    server = servers["pinpoint"]
    assert json.loads(cursor.read_bytes())["mcpServers"]["pinpoint"] == server
    assert tomllib.loads(codex.read_text("utf-8"))["mcp_servers"] == servers
    assert servers["other"]["command"] == "keep"
    assert codex.read_text("utf-8").startswith("# keep")
    tools = ["latest", "list", "report", "image"]
    requests = [{"jsonrpc": "2.0", "id": n, "method": "tools/call",
                 "params": {"name": "pinpoint_" + tool, "arguments": {"max_px": 1} if tool == "image" else {}}}
                for n, tool in enumerate(tools)]
    payload = "".join(json.dumps(request) + "\n" for request in requests).encode()
    output = run([server["command"], *server["args"]], input=payload, check=True).stdout
    latest, listing, data, preview = [json.loads(line)["result"]["content"][0]["text"]
                                      for line in output.splitlines()]
    assert str(packet) in latest and "Тест" in latest
    assert listing == "1 " + packet.name and json.loads(data) == report
    assert Path(preview).is_relative_to(home) and struct.unpack(">II", Path(preview).read_bytes()[16:24]) == (1, 1)
    cursor.write_text('{"mcpServers":{"pinpoint":{"command":"keep"}}}', encoding="utf-8")
    assert run(command).returncode and "keep" in cursor.read_text("utf-8")


if __name__ == "__main__":
    temp = Path.home() / ".agentic-work/.temp"
    temp.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=temp) as folder:
        check(Path(folder))
    print("OK: isolated install, repeat, conflict, four MCP tools and PNG resize")
