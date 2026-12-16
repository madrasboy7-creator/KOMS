$ErrorActionPreference = "SilentlyContinue"

try {
    $rawInput = [Console]::In.ReadToEnd()
    if ([string]::IsNullOrWhiteSpace($rawInput)) {
        Write-Output '{"decision":"allow"}'
        exit 0
    }

    $payload = $rawInput | ConvertFrom-Json
    $cmd = [string]$payload.toolCall.args.CommandLine

    if ([string]::IsNullOrWhiteSpace($cmd)) {
        Write-Output '{"decision":"allow"}'
        exit 0
    }

    if ($cmd -match '(?i)\bgit\s+push\b[^\r\n]*(\s--force\b|\s-f\b|\s--force-with-lease\b)') {
        $deny = @{
            decision = "deny"
            reason = "Blocked by KOMS security policy (AGENTS.md): git force-push is strictly prohibited."
        }
        Write-Output ($deny | ConvertTo-Json -Compress)
        exit 0
    }

    if ($cmd -match '(?i)\bgit\s+add\b[^\r\n]*(local\.properties|\.keystore\b|\.jks\b|keystore\.properties|secrets\.properties|\.env\b)') {
        $deny = @{
            decision = "deny"
            reason = "Blocked by KOMS security policy (AGENTS.md): sensitive credential or local configuration files must never be staged."
        }
        Write-Output ($deny | ConvertTo-Json -Compress)
        exit 0
    }

    Write-Output '{"decision":"allow"}'
    exit 0
}
catch {
    Write-Output '{"decision":"allow"}'
    exit 0
}
