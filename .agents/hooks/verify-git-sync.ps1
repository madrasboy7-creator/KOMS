$ErrorActionPreference = "SilentlyContinue"

try {
    $rawInput = [Console]::In.ReadToEnd()
    if ([string]::IsNullOrWhiteSpace($rawInput)) {
        Write-Output "{}"
        exit 0
    }

    $payload = $rawInput | ConvertFrom-Json
    $terminationReason = $payload.terminationReason
    $continuationActive = [bool]$payload.continuationActive
    $hasFullyIdle = $null -ne $payload.PSObject.Properties['fullyIdle']
    $fullyIdle = if ($hasFullyIdle) { [bool]$payload.fullyIdle } else { $true }

    if ($terminationReason -ne "NO_TOOL_CALL" -or $continuationActive -or (-not $fullyIdle)) {
        Write-Output "{}"
        exit 0
    }

    $repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
    if (-not (Test-Path (Join-Path $repoRoot ".git"))) {
        Write-Output "{}"
        exit 0
    }

    Push-Location $repoRoot
    try {
        $dirty = git status --porcelain 2>$null
        $hasDirty = -not [string]::IsNullOrWhiteSpace(($dirty -join "`n"))

        $hasUnpushed = $false
        $originMainRef = git rev-parse --verify origin/main 2>$null
        if ($LASTEXITCODE -eq 0 -and -not [string]::IsNullOrWhiteSpace($originMainRef)) {
            $aheadCount = git rev-list --count origin/main..HEAD 2>$null
            if ($LASTEXITCODE -eq 0 -and [int]$aheadCount -gt 0) {
                $hasUnpushed = $true
            }
        } else {
            $headRef = git rev-parse --verify HEAD 2>$null
            if ($LASTEXITCODE -eq 0 -and -not [string]::IsNullOrWhiteSpace($headRef)) {
                $hasUnpushed = $true
            }
        }

        if ($hasDirty -or $hasUnpushed) {
            $result = @{
                decision = "continue"
                reason = "KOMS GitHub sync guard (AGENTS.md): uncommitted changes or unpushed commits detected. Review git status and git diff, verify no secrets or local.properties are staged, run .\gradlew.bat assembleDebug testDebugUnitTest, commit with a descriptive message, push to origin main, verify the push, and report the commit ID."
            }
            Write-Output ($result | ConvertTo-Json -Compress)
            exit 0
        }
    }
    finally {
        Pop-Location
    }

    Write-Output "{}"
    exit 0
}
catch {
    Write-Output "{}"
    exit 0
}
