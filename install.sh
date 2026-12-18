#!/bin/sh
# Run from the project root. Use sh install.sh --dry-run for an offline preview.
set -eu
url=https://github.com/g4vrk/pinpoint/releases/latest/download/pinpoint-mcp.py
if [ "$#" -gt 1 ] || { [ "$#" -eq 1 ] && [ "$1" != --dry-run ]; }; then
    echo 'Usage: sh install.sh [--dry-run]' >&2
    exit 2
fi
python=
for name in python3 python; do
    if "$name" -I -c 'import sys; sys.exit(sys.version_info < (3, 11))' 2>/dev/null; then
        python=$name
        break
    fi
done
if [ -z "$python" ]; then
    echo 'Install Python 3.11+ first.' >&2
    exit 1
fi
if [ "$#" -eq 1 ]; then
    echo "Dry run: $url -> $HOME/.local/share/pinpoint/pinpoint-mcp.py"
    echo "Project $PWD : .mcp.json, .cursor/mcp.json, .codex/config.toml"
    echo "Profile: ${PINPOINT_DIR:-auto-detect newest Pinpoint packet}"
    exit 0
fi
temp="$HOME/.agentic-work/.temp"
mkdir -p "$temp"
file=$(mktemp "$temp/pinpoint.XXXXXXXX")
trap 'rm -f "$file"' EXIT
curl -fsSL "$url" -o "$file"
"$python" -I "$file" --install
