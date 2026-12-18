# Contributing to Pinpoint

Use JDK 25 and the checked-in Gradle wrapper. The target is Minecraft 26.3 with Fabric. The MCP checks need Python 3.11 or newer.

```sh
./gradlew build
./gradlew jakiriCheck --rule-profile=slop
./gradlew jakiriCheck --format=json --output=build/jakiri.json
python3 -I mcp/check_install.py
sh install.sh --dry-run
```

On Windows use `.\gradlew.bat`, `py -3` and `.\install.ps1 --dry-run`. Run `./gradlew runClient` to check rendering or input changes in a local development profile. Verify world and container annotations, both image modes and keyboard navigation.

## Review checklist

- Keep the mod client-only. Preserve packet fields and tool names. Use synthetic data in tests and examples.
- Use four spaces, final parameters, JetBrains nullability annotations, braces and explicit imports. Keep capture on the client thread and file or network work off it.
- Read [Jakiri’s diagnostics](https://github.com/PfauLabs/jakiri) before applying fixes. Preview with `./gradlew jakiriFix --preview` in a clean tree, review the changes from `./gradlew jakiriFix`, then rebuild. Model actual runtime entry points in `jakiri.toml`. Avoid blanket exclusions.
- Include a focused test or reproduction and explain any change to privacy defaults. Keep private paths, packets and credentials out of commits.

## Maintainers

The default branch is `main`. Enable private vulnerability reporting before announcing the repository. Keep the project version in `build.gradle.kts` and the Claude plugin version aligned with the release tag. A pushed `v*` tag runs the checks, attaches the runtime JAR and `pinpoint-mcp.py` to a GitHub Release and generates release notes. The optional Modrinth upload needs the `MODRINTH_TOKEN` repository secret and `MODRINTH_PROJECT_ID` repository variable. Without both, the upload is skipped.
