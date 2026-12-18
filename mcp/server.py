"""Pinpoint MCP server. Stdio carries one UTF-8 JSON-RPC message per line."""

import json
import sys
from itertools import islice

sys.dont_write_bytecode = True
import packets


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
    folders = packets.packets()
    if name == "pinpoint_list":
        return "\n".join(f"{n} {path.name}" for n, path in enumerate(islice(folders, args["limit"]), 1))
    n = args.get("n", 1)
    folder = next(islice(folders, n - 1, n), None)
    if folder is None:
        raise ValueError("Packet not found")
    if name == "pinpoint_latest":
        return f"{folder}\n{packets.index(folder)}".rstrip()
    if name == "pinpoint_report":
        return compact(packets.report(folder))
    return packets.image(folder, args["kind"], args["max_px"])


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


if __name__ == "__main__":
    for line in sys.stdin.buffer:
        response = respond(line)
        if response is not None:
            sys.stdout.buffer.write((compact(response) + "\n").encode("utf-8", "backslashreplace"))
            sys.stdout.buffer.flush()
