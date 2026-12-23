# Changelog

## Unreleased

- Circle a target with the default tool or click to place a pin. Select text, item and block displays, named invisible armor stands, player-list lines and chat messages.
- Hold Tab and press K to annotate the player list. In chat, use K with empty input or Alt+K with a draft.
- Choose an optional note tag to set its color. Drag the toolbar and note card to saved positions and reorder notes by dragging them in the list.
- The editor has a new look: the note card opens next to the selection, notes open in place in a side list, and a light theme and an interface size are available in Settings. The default size is slightly larger.
- Use Notes → Export for a friend for one local `.pinpoint` ZIP with masked report data, a marked screenshot, nearby blocks and open container contents. The editor keeps your notes.
- Companion mods can register a `pinpoint-fixer` entrypoint to add Fix to the note editor. A failed handoff keeps the saved note.

## 1.0.0

First client release for Fabric on Minecraft 26.3.

- Annotate a world or open interface with numbered pins, frames, arrows and comments. Move the toolbar with Tab and switch tools with 1–4.
- Capture block, item, entity and UI details, including crosshair targets and client-visible NPC or hologram IDs.
- Export compact JSON, Markdown, a one-line-per-note index and an annotated PNG up to 1280 pixels on its longest edge. Save an unmarked frame only when enabled.
- Mask known identities, addresses and profile paths, hide vanilla name tags during capture and skip player UUIDs and player NBT. The old `disclose` setting no longer disables masking.
- Keep exports local unless the user enables ZIP delivery to a webhook. Chat and log excerpts default to zero lines.
- Copy a packet prompt from the results panel. Read packets through a standalone Python MCP server with project installers, a Claude Code command and Codex instructions.
