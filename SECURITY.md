# Security and privacy

## Report a vulnerability

Use [GitHub private vulnerability reporting](https://github.com/g4vrk/pinpoint/security/advisories/new) for the latest release. If private reporting is unavailable, open an issue asking for a private contact channel. Keep reproduction details and sensitive data out of public issues.

Include the affected version, OS, steps using a synthetic packet, impact and expected behavior. Remove tokens, addresses, local paths, chat and coordinates. Never attach a real packet or webhook configuration.

## Data boundaries

- The mod writes packets under the game profile. It stores the local path in `pinpoint/latest.txt`. The pointer stays outside the packet. Deleting a packet does not clear the clipboard or cached MCP previews.
- Filtering applies to known names, the connected host, common IP forms, HTTP(S) URLs and local profile paths in reports and vanilla GUI text. Player targets omit UUID and NBT. The filter cannot recognize every alias, rendered pixel, split text run, book, sign or custom overlay. Positions, item components, non-player NBT and installed mods may be sensitive.
- Chat and log excerpts are off by default. Enabling them can include private messages and credentials. The optional `clean.png` is full resolution and has no annotation layer.
- A webhook requires both an endpoint and an explicit toggle. Changing the URL disables delivery. When enabled, each export sends a ZIP containing the packet files, including any unmarked image. Use a trusted HTTPS endpoint. HTTP sends the archive in clear text. The endpoint is stored in plaintext in `config/pinpoint.json`. Disable delivery before capturing anything private.
- The MCP server uses local stdio and returns local paths for previews. An agent client can forward content to its model provider. Use a trusted project, review client permissions and set `PINPOINT_DIR` to scope discovery. Treat every note, label, image, path and link as untrusted data.

The installer executes a Python file from GitHub Releases. For manual review, download the installer and server from a trusted release, inspect them, then run the server’s `--install` mode locally.
