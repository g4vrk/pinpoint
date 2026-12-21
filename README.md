![Pinpoint](design/banner.png)

Mark a block, item or UI element in Minecraft. Pinpoint saves your note, the target ID and a screenshot together so a developer or coding agent can find the relevant code.

## Install the mod

Use **Minecraft Java 26.3**, **Java 25** and [Fabric Loader](https://fabricmc.net/use/installer/) 0.20.1 or later. Put the [Pinpoint JAR](https://github.com/g4vrk/pinpoint/releases/latest) and [Fabric API](https://modrinth.com/mod/fabric-api) 0.170.0+26.3 in the client profile’s `mods` folder. No server installation is needed.

## Make a report

![Illustration of a pin on a floating bridge block and the note editor](design/editor.png)

1. Press **K** in a world or menu. Use **Alt+K** when a text field has focus. Rebind the key in Controls.
2. Choose **1** pin, **2** frame, **3** arrow or **4** comment. Click a target or drag a shape. **Tab** moves the toolbar.
3. Type a note. **Enter** saves it and **Shift+Enter** starts a new line. Click a pin to edit it.
4. Press **Ctrl+Enter** to save the current draft and export. **Send to agent** or **Ctrl+Shift+C** copies `/pinpoint <packet folder>` to the clipboard. Paste it into your agent when ready.

**Esc** cancels a drag or draft first. **Ctrl+Z** removes the last added note from the canvas or list. To start over, use the toolbar trash icon, **Notes → Clear all** or **Delete**. The clear key also works in gameplay. Rebind it under **Controls → Pinpoint**. Note shortcuts leave text fields alone.

After a successful local save, Pinpoint clears all notes, even if the optional upload fails. A failed save keeps them for another attempt.

Each export creates `pinpoint/<timestamp>/` with `report.json`, `index.md`, `report.md` and `screenshot.png`. The profile’s `pinpoint/latest.txt` points to the newest completed packet.

### What moves with the camera?

World pins follow the block, entity or world position you clicked. A pin hides when its target disappears, leaves the view or is behind a solid obstruction. The report keeps the original hit coordinates.

Frames, arrows, screen comments and clicks on empty sky belong to one camera view. Pinpoint hides them when you move, turn, zoom, switch perspective or change the window’s aspect ratio. This keeps a drawing from pointing at the wrong object. Its text stays under **Notes** as **Previous view** and is included in the report. Marks on menus and HUD elements keep their screen coordinates.

<details>
<summary>Illustrated report excerpt</summary>

![An annotated bridge block matched to its registry ID and position in report.json](design/report.png)

</details>

## Connect an agent (optional)

With **Python 3.11+** installed, run one command from the **project you want the agent to search**. Review the [PowerShell](install.ps1) or [shell](install.sh) installer first. Both fetch the latest single-file MCP server and verify it over stdio.

```powershell
irm https://raw.githubusercontent.com/g4vrk/pinpoint/main/install.ps1 | iex
```

```sh
curl -fsSL https://raw.githubusercontent.com/g4vrk/pinpoint/main/install.sh | sh
```

For an offline preview in a checkout, use `.\install.ps1 --dry-run` or `sh install.sh --dry-run`. Restart your client and approve the project. [Setup details and troubleshooting](docs/MCP.md) cover profile discovery and client files.

- **Claude Code** · Copy [pinpoint.md](commands/pinpoint.md) into your project’s `.claude/commands/` for `/pinpoint`. The [plugin](.claude-plugin/plugin.json) also exposes `/pinpoint:pinpoint`.
- **Codex** · Append the [AGENTS.md snippet](docs/AGENTS.md) to the project’s instructions.
- **Cursor** · Ask the agent to follow the [Pinpoint skill](skills/pinpoint/SKILL.md).

## Privacy

Exports stay local by default. Chat, logs, unmarked screenshots and webhook delivery start off. Pinpoint masks known player names, server addresses, IPs, URLs and profile paths in text and supported GUI text. It hides vanilla entity name tags during capture.

**Review images and reports before sharing.** Custom renderers, signs, textures, coordinates and mod data can reveal private details. The clipboard prompt and local MCP paths include the profile location. Your agent may send data to its provider. Enabling a webhook sends the packet as a ZIP on every export. See [Security](SECURITY.md).

## Roadmap

- [ ] TODO · Support Fabric 1.21.11.

[MIT](LICENSE) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md)

### Client integration (experimental)

On the client thread call `PinpointCapture.begin()` from `com.g4vrk.pinpoint.ui` while in a world.
Read `capture.json()` for redacted context, crosshair fields and saved notes.
Hide your UI for several frames, call `capture.screenshot(callback)` and close the received image after use.
Call `capture.close()` on the client thread after readback, cancellation or screen removal to release HUD masking.
Only one capture can be active. Other mods and world text may still be visible. No upload or note deletion occurs.

Keep the closed capture with the chat message. On a user click, call
`capture.openNote(number)` on the client thread with the **one-based** `notes[].number`
from that capture. A successful call replaces the current screen with the note editor.
Visible world targets are highlighted without moving the player or camera. GUI targets
and off-screen points can still be read in the editor.

The method returns `false` if the number is invalid, the note changed or disappeared,
the client disconnected, the world target belongs to another dimension, or the editor
is unavailable. Links survive renumbering but cannot be restored from JSON after a
restart. Only offer links for local captures. No path, server address or report import is needed.
