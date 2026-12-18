"""Read local Pinpoint exports without accepting paths from tool arguments."""

import hashlib
import json
import os
import re
import tempfile
from pathlib import Path

from png import resize


STAMP = re.compile(r"\d{4}-\d\d-\d\d_\d\d-\d\d-\d\d(?:-\d{3})?")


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

    home = Path.home()
    roaming = Path(os.environ.get("APPDATA", home / "AppData/Roaming"))
    cwd = Path.cwd()
    roots = [cwd, cwd / "pinpoint", cwd / "run/pinpoint", home / ".minecraft/pinpoint",
             roaming / ".minecraft/pinpoint", home / "Library/Application Support/minecraft/pinpoint"]
    for base, pattern in (
        (roaming / "ModrinthApp/profiles", "*/pinpoint"),
        (roaming / "PrismLauncher/instances", "*/.minecraft/pinpoint"),
        (roaming / "PrismLauncher/instances", "*/minecraft/pinpoint"),
        (home / "curseforge/minecraft/Instances", "*/pinpoint"),
    ):
        roots.extend(base.glob(pattern))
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
