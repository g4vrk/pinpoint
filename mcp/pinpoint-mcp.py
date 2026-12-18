"""Pinpoint MCP. One UTF-8 JSON-RPC message per line over stdio."""

import hashlib
import json
import os
import re
import sys
import tempfile
import zlib
from itertools import islice
from pathlib import Path
from struct import pack, unpack, unpack_from


# Bounded PNG thumbnails for Minecraft NativeImage screenshots.
_SIGNATURE = b"\x89PNG\r\n\x1a\n"
_MAX_BYTES = 64 * 1024 * 1024
_MAX_PIXELS = 16 * 1024 * 1024


def _decode(data: bytes) -> tuple[int, int, int, bytes]:
    if len(data) > _MAX_BYTES or not data.startswith(_SIGNATURE):
        raise ValueError("Invalid or oversized PNG")
    pos = len(_SIGNATURE)
    compressed = bytearray()
    for _ in range(16384):
        if pos + 12 > len(data):
            raise ValueError("Truncated PNG")
        size, tag = unpack_from(">I4s", data, pos)
        end = pos + 8 + size
        if end + 4 > len(data) or zlib.crc32(memoryview(data)[pos + 4:end]) != unpack_from(">I", data, end)[0]:
            raise ValueError("Damaged PNG chunk")
        if pos == len(_SIGNATURE):
            if tag != b"IHDR" or size != 13:
                raise ValueError("Missing PNG header")
            width, height, depth, color, method, filtering, interlace = unpack_from(">IIBBBBB", data, pos + 8)
            if not (0 < width <= 16384 and 0 < height <= 16384 and width * height <= _MAX_PIXELS):
                raise ValueError("Invalid or oversized PNG dimensions")
            if depth != 8 or color not in (2, 6) or method or filtering or interlace:
                raise ValueError("Expected a non-interlaced 8-bit RGB or RGBA PNG")
            channels = 3 if color == 2 else 4
        elif tag == b"IDAT":
            compressed.extend(memoryview(data)[pos + 8:end])
        elif tag == b"IEND":
            if size or end + 4 != len(data):
                raise ValueError("Invalid PNG end")
            break
        elif tag == b"tRNS" or (tag != b"PLTE" and not tag[0] & 32):
            raise ValueError("Unsupported PNG chunk")
        pos = end + 4
    else:
        raise ValueError("Too many PNG chunks")

    expected = (width * channels + 1) * height
    decoder = zlib.decompressobj()
    try:
        pixels = decoder.decompress(compressed, expected + 1)
    except zlib.error as exc:
        raise ValueError("Damaged PNG data") from exc
    if len(pixels) != expected or not decoder.eof or decoder.unused_data:
        raise ValueError("Invalid PNG data length")
    return width, height, channels, pixels


def _rows(pixels: bytes, stride: int, channels: int):
    previous = bytearray(stride)
    for start in range(0, len(pixels), stride + 1):
        mode = pixels[start]
        row = bytearray(pixels[start + 1:start + 1 + stride])
        if mode == 1:
            for i in range(channels, stride):
                row[i] = (row[i] + row[i - channels]) & 255
        elif mode == 2:
            row = bytearray((a + b) & 255 for a, b in zip(row, previous))
        elif mode in (3, 4):
            for i, above in enumerate(previous):
                left = row[i - channels] if i >= channels else 0
                if mode == 3:
                    prediction = (left + above) // 2
                else:
                    # Paeth chooses the closest neighbor, breaking ties left, up, diagonal.
                    diagonal = previous[i - channels] if i >= channels else 0
                    if above == diagonal or left == above:
                        prediction = left
                    elif left == diagonal:
                        prediction = above
                    else:
                        a, b = above - diagonal, left - diagonal
                        pa, pb, pc = abs(a), abs(b), abs(a + b)
                        prediction = left if pa <= pb and pa <= pc else above if pb <= pc else diagonal
                row[i] = (row[i] + prediction) & 255
        elif mode:
            raise ValueError("Invalid PNG filter")
        yield row
        previous = row


def _chunk(tag: bytes, body: bytes) -> bytes:
    return pack(">I", len(body)) + tag + body + pack(">I", zlib.crc32(body, zlib.crc32(tag)))


def resize(source: Path, destination: Path, max_px: int) -> None:
    """Fit the longest edge within max_px, averaging each source pixel box."""
    if type(max_px) is not int or max_px < 1:
        raise ValueError("max_px must be a positive integer")
    with source.open("rb") as stream:
        data = stream.read(_MAX_BYTES + 1)
    width, height, channels, pixels = _decode(data)
    longest = max(width, height)
    if longest <= max_px:
        if any(mode > 4 for mode in pixels[::width * channels + 1]):
            raise ValueError("Invalid PNG filter")
        destination.write_bytes(data)
        return

    w = max(1, round(width * max_px / longest))
    h = max(1, round(height * max_px / longest))
    edges = [round(x * width / w) * channels for x in range(w + 1)]
    rows = _rows(pixels, width * channels, channels)
    output = bytearray()
    top = 0
    for y in range(1, h + 1):
        bottom = round(y * height / h)
        count = bottom - top
        sums = next(rows) if count == 1 else list(map(sum, zip(*islice(rows, count))))
        output.append(0)
        for left, right in zip(edges, edges[1:]):
            area = count * ((right - left) // channels)
            for c in range(channels):
                output.append((sum(sums[left + c:right:channels]) + area // 2) // area)
        top = bottom
    header = pack(">IIBBBBB", w, h, 8, 2 if channels == 3 else 6, 0, 0, 0)
    destination.write_bytes(_SIGNATURE + _chunk(b"IHDR", header)
                            + _chunk(b"IDAT", zlib.compress(output, 3)) + _chunk(b"IEND", b""))


# Local packet discovery and compact reports.
STAMP = re.compile(r"\d{4}-\d\d-\d\d_\d\d-\d\d-\d\d(?:-\d{3})?")


def game_profiles():
    home = Path.home()
    roaming = Path(os.environ.get("APPDATA", home / "AppData/Roaming"))
    support = home / "Library/Application Support"
    data = Path(os.environ.get("XDG_DATA_HOME", home / ".local/share"))
    yield home / ".minecraft"
    yield roaming / ".minecraft"
    yield support / "minecraft"
    yield from (home / "curseforge/minecraft/Instances").glob("*")
    bases = [roaming, support, data, home, home / ".var/app/org.prismlauncher.PrismLauncher/data",
             home / ".var/app/com.modrinth.ModrinthApp/data"]
    for base in bases:
        for launcher in ("PrismLauncher", "MultiMC", "multimc"):
            for instance in (base / launcher / "instances").glob("*"):
                yield instance / ".minecraft"
                yield instance / "minecraft"
        for launcher in ("ModrinthApp", "com.modrinth.theseus"):
            yield from (base / launcher / "profiles").glob("*")
        for launcher in ("millida-launcher", ".millida", "Millida"):
            for group in ("instances", "profiles", "builds", "versions"):
                for instance in (base / launcher / group).glob("*"):
                    yield instance
                    yield instance / ".minecraft"
                    yield instance / "minecraft"


def discover() -> tuple[Path, Path | None]:
    configured = os.environ.get("PINPOINT_DIR")
    if configured:
        root = Path(configured).expanduser().resolve()
        if (root / "pinpoint").is_dir() and not (root / "latest.txt").is_file():
            root /= "pinpoint"
        if not root.is_dir():
            raise ValueError("Check PINPOINT_DIR")
        root = root.resolve()
        return root, latest(root)

    cwd = Path.cwd()
    roots = [cwd, cwd / "pinpoint", cwd / "run/pinpoint"]
    roots.extend(profile / "pinpoint" for profile in game_profiles())
    newest = None
    for root in roots:
        try:
            changed = (root / "latest.txt").stat().st_mtime_ns
            if newest is None or changed > newest[0]:
                folder = latest(root.resolve())
                if folder is not None:
                    newest = changed, folder
        except (OSError, ValueError, RuntimeError):
            continue
    if newest is None:
        raise ValueError("No valid latest.txt found. Set PINPOINT_DIR")
    return newest[1].parent, newest[1]


def local(path: Path) -> Path:
    if path.resolve() != path:
        raise ValueError("Linked packet files are not supported")
    return path


def read(path: Path, limit: int) -> str:
    with local(path).open("rb") as stream:
        data = stream.read(limit + 1)
    if len(data) > limit:
        raise ValueError(f"{path.name} too large")
    return data.decode("utf-8-sig")


def latest(root: Path) -> Path | None:
    pointer = root / "latest.txt"
    if not pointer.is_file():
        return None
    path = Path(read(pointer, 32768).strip())
    if not path.is_absolute() or path.name in ("", ".."):
        raise ValueError("Invalid latest.txt")
    if path.parent != root:
        # A relocated profile may still contain the previous absolute path.
        if not STAMP.fullmatch(path.name):
            raise ValueError("Invalid latest.txt")
        path = root / path.name
    if local(path).is_dir() and local(path / "report.json").is_file():
        return path
    return None


def packets():
    root, first = discover()
    if first is not None:
        yield first

    # Timestamp names sort chronologically. Old exports may have no pointer.
    for path in sorted(root.iterdir(), reverse=True):
        if path != first and STAMP.fullmatch(path.name) and path.is_dir() and path.resolve() == path:
            report = path / "report.json"
            if report.is_file() and report.resolve() == report:
                yield path


def compact_target(target: dict, dimension: str | None) -> dict:
    keep = ("kind", "block", "type", "id", "item", "slot", "hologramId", "npcId")
    result = {key: target[key] for key in keep if key in target}
    if target.get("dimension", dimension) != dimension:
        result["dimension"] = target["dimension"]
    for key in ("position", "coordinates", "anchor", "bounds"):
        if key in target:
            result[key] = target[key]
            break
    if "label" in target and not any(key in result for key in ("block", "type", "item")):
        result["label"] = target["label"]
    return result


def report(folder: Path) -> dict:
    data = json.loads(read(folder / "report.json", 16 * 1024 * 1024))
    context = data.get("context", data)
    result = {key: context[key] for key in ("dimension", "position") if key in context}
    dimension = result.get("dimension")
    hit = {key[10:]: value for key, value in context.items() if key.startswith("crosshair.")}
    if hit:
        result["crosshair"] = compact_target(hit, dimension)
    notes = []
    for note in data["notes"]:
        entry = {key: note[key] for key in ("number", "type", "comment") if key in note}
        entry["target"] = compact_target(note.get("target", {}), dimension)
        notes.append(entry)
    result["notes"] = notes
    return result


def index(folder: Path) -> str:
    path = folder / "index.md"
    if path.is_file():
        return read(path, 256 * 1024).rstrip()
    lines = []
    for note in report(folder)["notes"]:
        target = note["target"]
        keys = ("kind", "block", "type", "id", "item", "npcId", "hologramId", "label", "position")
        label = " ".join(str(target[k]) for k in keys if k in target)
        line = f"#{note['number']} {label} {note.get('comment', '')}"
        lines.append(" ".join(line.split()))
    return "\n".join(lines)


def image(folder: Path, kind: str, max_px: int) -> str:
    source = local(folder / f"{kind}.png")
    if not source.is_file():
        raise ValueError(f"No {kind}.png in this packet")
    info = source.stat()
    key = f"{source}:{info.st_mtime_ns}:{info.st_size}:{max_px}"
    digest = hashlib.sha256(key.encode()).hexdigest()[:24]
    cache = Path.home() / ".agentic-work/cache/pinpoint"
    cache.mkdir(mode=0o700, parents=True, exist_ok=True)
    destination = local(cache / f"{kind}-{digest}.png")
    if not destination.is_file():
        with tempfile.NamedTemporaryFile(dir=cache, delete=False) as stream:
            pending = Path(stream.name)
        try:
            resize(source, pending, max_px)
            pending.replace(destination)
        finally:
            pending.unlink(missing_ok=True)
    return str(destination)


# MCP stdio protocol.
VERSIONS = ("2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05")
NUMBER = {"type": "integer", "minimum": 1, "default": 1, "description": "Packet rank, newest first"}
TOOLS = {
    "pinpoint_latest": ("Latest packet path and one line per note.", {}),
    "pinpoint_report": ("Compact JSON: location, crosshair, notes and target IDs.", {"n": NUMBER}),
    "pinpoint_image": ("Local PNG thumbnail path only. Use only for visual checks.", {
        "n": NUMBER,
        "kind": {"type": "string", "enum": ["screenshot", "clean"], "default": "screenshot"},
        "max_px": {"type": "integer", "minimum": 1, "maximum": 4096, "default": 768},
    }),
    "pinpoint_list": ("Packet ranks and timestamps, newest first.", {
        "limit": {"type": "integer", "minimum": 1, "maximum": 100, "default": 5},
    }),
}


def compact(value) -> str:
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"), allow_nan=False)


def arguments(name: str, supplied: dict) -> dict:
    if not isinstance(name, str) or name not in TOOLS or not isinstance(supplied, dict):
        raise ValueError("Invalid tool or arguments")
    fields = TOOLS[name][1]
    if supplied.keys() - fields.keys():
        raise ValueError("Unknown argument")
    values = {}
    for key, spec in fields.items():
        value = supplied.get(key, spec["default"])
        if spec["type"] == "integer":
            if type(value) is not int or not spec["minimum"] <= value <= spec.get("maximum", sys.maxsize):
                raise ValueError(f"Invalid {key}")
        elif value not in spec["enum"]:
            raise ValueError(f"Invalid {key}")
        values[key] = value
    return values


def call(name: str, args: dict) -> str:
    folders = packets()
    if name == "pinpoint_list":
        return "\n".join(f"{n} {path.name}" for n, path in enumerate(islice(folders, args["limit"]), 1))
    n = args.get("n", 1)
    folder = next(islice(folders, n - 1, n), None)
    if folder is None:
        raise ValueError("Packet not found")
    if name == "pinpoint_latest":
        return f"{folder}\n{index(folder)}".rstrip()
    if name == "pinpoint_report":
        return compact(report(folder))
    return image(folder, args["kind"], args["max_px"])


def error(code: int, message: str) -> dict:
    return {"error": {"code": code, "message": message}}


def dispatch(method: str, params: dict) -> dict:
    if method == "initialize":
        version = params.get("protocolVersion")
        return {"result": {
            "protocolVersion": version if version in VERSIONS else VERSIONS[0],
            "capabilities": {"tools": {}},
            "serverInfo": {"name": "pinpoint", "version": "1.0.0"},
        }}
    if method == "ping":
        return {"result": {}}
    if method == "tools/list":
        return {"result": {"tools": [
            {"name": name, "description": desc,
             "inputSchema": {"type": "object", "properties": fields, "additionalProperties": False}}
            for name, (desc, fields) in TOOLS.items()
        ]}}
    if method != "tools/call":
        return error(-32601, "Method not found")
    name = params.get("name")
    try:
        args = arguments(name, params.get("arguments", {}))
    except ValueError as exc:
        return error(-32602, str(exc))
    try:
        text = call(name, args)
    except (OSError, UnicodeError, json.JSONDecodeError, KeyError, TypeError, AttributeError, RecursionError, RuntimeError):
        text = "Cannot read Pinpoint packet"
    except ValueError as exc:
        text = str(exc)
    else:
        return {"result": {"content": [{"type": "text", "text": text}]}}
    return {"result": {"isError": True, "content": [{"type": "text", "text": text}]}}


def respond(line: bytes) -> dict | None:
    response = {"jsonrpc": "2.0", "id": None}
    try:
        request = json.loads(line)
    except (ValueError, RecursionError):
        return response | error(-32700, "Parse error")
    if not isinstance(request, dict) or request.get("jsonrpc") != "2.0" or not isinstance(request.get("method"), str):
        return response | error(-32600, "Invalid request")
    if "id" not in request:
        return None
    if type(request["id"]) not in (str, int):
        return response | error(-32600, "Invalid request ID")
    response["id"] = request["id"]
    params = request.get("params", {})
    if not isinstance(params, dict):
        return response | error(-32602, "Invalid parameters")
    return response | dispatch(request["method"], params)


def unique_keys(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"Duplicate JSON key: {key}")
        result[key] = value
    return result


def configure(path: Path, server: dict) -> bytes | None:
    import tomllib

    local(path)
    old = path.read_text("utf-8-sig") if path.exists() else ""
    codex = path.suffix == ".toml"
    if codex:
        config = tomllib.loads(old)
        servers = config.get("mcp_servers", {})
    else:
        config = json.loads(old, object_pairs_hook=unique_keys) if path.exists() else {}
        if not isinstance(config, dict):
            raise ValueError(f"Expected JSON object in {path}")
        servers = config.setdefault("mcpServers", {})
    if not isinstance(servers, dict):
        raise ValueError(f"Expected server table in {path}")
    if "pinpoint" in servers:
        if servers["pinpoint"] != server:
            raise ValueError(f"Existing pinpoint entry differs in {path}. Review it before installing.")
        return None
    if codex:
        lines = ["[mcp_servers.pinpoint]"]
        for key in ("command", "args"):
            lines.append(f"{key} = {compact(server[key])}")
        if "env" in server:
            lines.append(f'env = {{ PINPOINT_DIR = {compact(server["env"]["PINPOINT_DIR"])} }}')
        updated = old + ("\n\n" if old else "") + "\n".join(lines) + "\n"
        if tomllib.loads(updated)["mcp_servers"]["pinpoint"] != server:
            raise ValueError(f"Cannot safely update {path}")
    else:
        servers["pinpoint"] = server
        updated = json.dumps(config, ensure_ascii=False, indent=2, allow_nan=False) + "\n"
    return updated.encode("utf-8")


def write_atomic(path: Path, data: bytes):
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as stream:
        pending = Path(stream.name)
        try:
            stream.write(data)
            stream.close()
            pending.replace(path)
        finally:
            pending.unlink(missing_ok=True)


def check_stdio(server: dict):
    import subprocess

    messages = [
        {"id": 1, "method": "initialize", "params": {"protocolVersion": VERSIONS[0],
            "capabilities": {}, "clientInfo": {"name": "pinpoint-install", "version": "1"}}},
        {"method": "notifications/initialized"},
        {"id": 2, "method": "tools/list"},
    ]
    payload = "".join(compact({"jsonrpc": "2.0", **message}) + "\n" for message in messages)
    process = subprocess.run([server["command"], *server["args"]], input=payload.encode(),
                             stdout=subprocess.PIPE, timeout=10, check=True)
    hello, listing = map(json.loads, process.stdout.splitlines())
    if (hello["result"]["serverInfo"]["name"] != "pinpoint"
            or {tool["name"] for tool in listing["result"]["tools"]} != TOOLS.keys()):
        raise ValueError("Unexpected MCP handshake")


def install(dry_run: bool):
    target = Path.home() / ".local/share/pinpoint/pinpoint-mcp.py"
    server = {"command": sys.executable, "args": ["-I", str(target)]}
    if os.environ.get("PINPOINT_DIR"):
        profile = Path(os.environ["PINPOINT_DIR"]).expanduser().resolve()
        if not profile.is_dir():
            raise ValueError("Check PINPOINT_DIR")
        server["env"] = {"PINPOINT_DIR": str(profile)}
    try:
        print("Packet directory:", discover()[0])
    except ValueError:
        profiles = [path for path in game_profiles() if path.is_dir()]
        print("Detected profiles:", *profiles or ["none"])
        print("No completed packet yet. Export in Minecraft or set PINPOINT_DIR.")

    # Validate every client configuration before modifying any of them.
    project = Path.cwd()
    files = [project / name for name in (".mcp.json", ".cursor/mcp.json", ".codex/config.toml")]
    changes = {path: configure(path, server) for path in files}
    print("Server:", target)
    for path, data in changes.items():
        print("Unchanged:" if data is None else "Configure:", path)
    if dry_run:
        return
    write_atomic(target, Path(__file__).read_bytes())
    check_stdio(server)
    for path, data in changes.items():
        if data is not None:
            write_atomic(path, data)
    print("Pinpoint MCP OK: initialize + tools/list, 4 tools. Restart your client and approve the project.")


if __name__ == "__main__" and sys.argv[1:] in (["--install"], ["--install", "--dry-run"]):
    if sys.version_info < (3, 11):
        sys.exit("Installing requires Python 3.11+")
    try:
        install("--dry-run" in sys.argv)
    except (ValueError, OSError, RuntimeError) as exc:
        sys.exit(f"Install failed: {exc}")
elif __name__ == "__main__":
    for line in sys.stdin.buffer:
        response = respond(line)
        if response is not None:
            sys.stdout.buffer.write((compact(response) + "\n").encode("utf-8", "backslashreplace"))
            sys.stdout.buffer.flush()
