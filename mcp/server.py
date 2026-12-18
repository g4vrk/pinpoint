"""Compatibility entry point for existing project configurations."""

import runpy
from pathlib import Path

if __name__ == "__main__":
    runpy.run_path(str(Path(__file__).with_name("pinpoint-mcp.py")), run_name="__main__")
