$ErrorActionPreference = 'Stop'
$composeFile = Join-Path $PSScriptRoot 'compose.yml'
$baselineFile = Join-Path $PSScriptRoot 'results/smoke-result.json'
if (-not (Test-Path -LiteralPath $baselineFile)) {
    throw 'Run the workflow smoke with --output /results/smoke-result.json first.'
}

try {
    docker compose -f $composeFile stop notification-service
    if ($LASTEXITCODE -ne 0) { throw 'Could not stop Notification for the recovery check.' }
    docker compose -f $composeFile run --rm --no-deps smoke --scenario recovery-prepare --output /results/recovery-prepare.json
    if ($LASTEXITCODE -ne 0) { throw 'Could not queue the recovery event.' }
} finally {
    # Restore the service even if event preparation or an assertion fails.
    docker compose -f $composeFile start notification-service
    if ($LASTEXITCODE -ne 0) { throw 'Notification restart failed; run docker compose start notification-service.' }
}

docker compose -f $composeFile run --rm --no-deps smoke --scenario recovery-verify --output /results/recovery-result.json
exit $LASTEXITCODE
