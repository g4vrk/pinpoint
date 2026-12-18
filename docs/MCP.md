# Pinpoint MCP

The [installer](../README.md#connect-an-agent-optional) downloads `pinpoint-mcp.py` to `~/.local/share/pinpoint/`. It needs Python 3.11+ and uses only the standard library. Existing `mcp/server.py` configurations in a checkout still work.

## Project setup

Run the installer from the root of the code project you want to investigate. The installer checks all three configurations before writing them. It preserves unrelated entries, leaves identical entries alone and stops on a conflicting `pinpoint` entry. Keep the generated files local.

| Client | Project file | Use |
| --- | --- | --- |
| Claude Code | `.mcp.json` | Approve the server. Copy [the command](../commands/pinpoint.md) to `.claude/commands/pinpoint.md` for `/pinpoint`. |
| Codex | `.codex/config.toml` | Trust the project and append the [instructions](AGENTS.md) to your existing `AGENTS.md`. |
| Cursor | `.cursor/mcp.json` | Enable the server and use the [skill](../skills/pinpoint/SKILL.md) as project guidance. |

The installer verifies the MCP handshake and four tool definitions. This works before the first export. Restart the client and call `pinpoint_report({})` after exporting a note.

For an offline install from a checkout, run `python3 -I mcp/pinpoint-mcp.py --install` from the target project with the script path adjusted to the checkout. Add `--dry-run` to inspect configuration changes without writing. On Windows use `py -3`.

## Discovery

The server looks for the most recently updated valid `latest.txt` in common vanilla, Prism Launcher, MultiMC, Modrinth App and Millida layouts. Custom and portable layouts may need `PINPOINT_DIR`. Set it **before installation** to the desired profile’s `pinpoint` directory. A directory of older timestamped packets also works without a pointer.

If you move the instance or Python executable, update the corresponding entry in the three project files. To uninstall, remove only the `pinpoint` entries. Delete the shared server and `~/.agentic-work/cache/pinpoint/` thumbnails once no other projects need them.

## Claude Code plugin

As an alternative to the project command, start Claude Code from the target project with `claude --plugin-dir "<Pinpoint checkout>"`. Invoke `/pinpoint:pinpoint <packet folder>`. The clipboard button uses the shorter project command. Keep paths with spaces together.

## Tools

| Call | Result |
| --- | --- |
| `pinpoint_report({"n":1})` | Compact JSON for the newest packet, with note numbers and target IDs |
| `pinpoint_latest({})` | Local path and note index |
| `pinpoint_list({"limit":5})` | Timestamps and ranks, newest first |
| `pinpoint_image({"n":1,"kind":"screenshot","max_px":768})` | Local thumbnail path. Use `clean` only if enabled during export. |

Start with the report and search the code for exact IDs. Delegate image inspection to a low-cost vision subagent only if the text leaves a visual question unresolved. Ranks can change after every export.
