param([string]$ExpectedRecords)
$ErrorActionPreference = 'Stop'
$previousToken = $env:POLICY_PULSE_INTELLIGENCE_TOKEN
Push-Location $PSScriptRoot
try {
    # Test the currently running local stack; do not rotate its token or disable MCP afterwards.
    $containerId = docker compose -f compose.yml ps -q policy-api
    if ($LASTEXITCODE -ne 0 -or -not $containerId) { throw 'Start the local Policy API before running the MCP smoke' }
    $container = docker inspect $containerId | ConvertFrom-Json
    if ($LASTEXITCODE -ne 0) { throw 'Could not inspect the local Policy API' }
    $settings = @{}
    foreach ($entry in $container.Config.Env) {
        $pair = $entry -split '=', 2
        $settings[$pair[0]] = $pair[1]
    }
    if ($settings['POLICY_PULSE_INTELLIGENCE_ENABLED'] -ne 'true' -or $settings['POLICY_PULSE_MCP_ENABLED'] -ne 'true') {
        throw 'MCP is disabled. Start Policy API with compose.yml and compose.intelligence.yml first.'
    }
    if ([string]::IsNullOrWhiteSpace($env:POLICY_PULSE_INTELLIGENCE_TOKEN)) {
        # Docker access already grants access to container settings; never print or persist this value.
        $env:POLICY_PULSE_INTELLIGENCE_TOKEN = $settings['POLICY_PULSE_INTELLIGENCE_TOKEN']
    }
    $extra = @()
    if ($ExpectedRecords) { $extra = @('--expected', $ExpectedRecords) }
    docker compose -f compose.yml -f compose.intelligence.yml run --rm --no-deps mcp-smoke @extra
    if ($LASTEXITCODE -ne 0) { throw 'MCP smoke failed; inspect results/mcp-result.json for individual checks' }
} finally {
    $env:POLICY_PULSE_INTELLIGENCE_TOKEN = $previousToken
    Pop-Location
}
