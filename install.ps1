# Run from the project root. Use .\install.ps1 --dry-run for an offline preview.
& {
    $ErrorActionPreference = 'Stop'
    $url = 'https://github.com/g4vrk/pinpoint/releases/latest/download/pinpoint-mcp.py'
    if ($args.Count -gt 1 -or ($args.Count -eq 1 -and $args[0] -ne '--dry-run')) {
        throw 'Usage: .\install.ps1 [--dry-run]'
    }
    $python = $null
    foreach ($name in 'py', 'python', 'python3') {
        $exe = Get-Command $name -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
        if (-not $exe) { continue }
        $options = @('-I')
        if ($name -eq 'py') { $options = @('-3', '-I') }
        & $exe.Source @options -c 'import sys; sys.exit(sys.version_info < (3, 11))'
        if ($LASTEXITCODE -eq 0) {
            $python = $exe.Source
            break
        }
    }
    if (-not $python) { throw 'Install Python 3.11+ first.' }
    if ($args.Count) {
        Write-Output "Dry run: $url -> $HOME/.local/share/pinpoint/pinpoint-mcp.py"
        Write-Output "Project $PWD : .mcp.json, .cursor/mcp.json, .codex/config.toml"
        if ($env:PINPOINT_DIR) { Write-Output "Profile: $env:PINPOINT_DIR" }
        else { Write-Output 'Profile: auto-detect newest Pinpoint packet' }
        return
    }
    $temp = Join-Path $HOME '.agentic-work/.temp'
    New-Item -ItemType Directory -Force -Path $temp | Out-Null
    $file = Join-Path $temp ("pinpoint-" + [guid]::NewGuid() + ".py")
    try {
        Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $file
        & $python @options $file --install
        if ($LASTEXITCODE -ne 0) { throw 'Pinpoint installation failed.' }
    } finally {
        Remove-Item -LiteralPath $file -Force -ErrorAction SilentlyContinue
    }
} @args
