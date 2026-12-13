# Live model inference follow-up

Live LLM inference is **unverified**. No Ollama endpoint or installed model was confirmed on 2026-10-29, and the user explicitly deferred this check. Existing assistant code remains intact. Saved automated tests cover the real Ollama HTTP adapter using a fixture, redacted snapshots, provider errors and authorization; saved live MCP evidence covers all four owning APIs. Neither establishes live model quality or availability.

## Windows local setup

1. Install [Ollama for Windows](https://ollama.com/download/windows) using its official installer. Start the application, or run `ollama serve` if the server is not already running.
2. Choose a model appropriate for available memory. Run `ollama pull <chosen-model>`, then `ollama list` and `ollama run <chosen-model>` to confirm it loads. No model is downloaded by Policy Pulse.
3. Confirm `Invoke-RestMethod http://localhost:11434/api/tags` lists that exact model name. Docker Desktop reaches this host endpoint through `host.docker.internal`. Keep the model endpoint private; the application currently supports private Ollama rather than embedding model-provider credentials.
4. Start the secured base stack as described in [SECURITY.md](SECURITY.md). Choose an existing Policy ID. Inspect the current saved smoke baseline or select another existing policy; IDs vary between environments.

From Notification's `deploy/local` directory:

```powershell
$env:AI_MODEL = '<exact-name-from-ollama-list>'
# Optional remote/private endpoint reachable FROM the Policy container:
# $env:AI_MODEL_URL = 'http://your-private-ollama-host:11434'
docker compose -f compose.yml -f compose.intelligence.yml -f compose.ai.example.yml up -d --no-deps policy-api
# Wait for http://localhost:8080/actuator/health/readiness to return UP.
$PolicyId = (Get-Content ./results/smoke-result.json -Raw | ConvertFrom-Json).policyId # or select an existing policy ID
$tokenLine = Get-Content .env | Where-Object { $_.StartsWith('POLICY_PULSE_INTELLIGENCE_TOKEN=') }
$aiToken = $tokenLine.Substring('POLICY_PULSE_INTELLIGENCE_TOKEN='.Length)
try {
    $body = @{ source='policy'; id=$PolicyId; question='Summarize the observed policy status and premium.' } | ConvertTo-Json
    $result = Invoke-RestMethod http://localhost:8080/internal/assistant/query -Method Post -ContentType 'application/json' -Headers @{Authorization="Bearer $aiToken"} -Body $body -TimeoutSec 45
    $result # inspect authoritative snapshot separately from generated answer
} finally {
    Remove-Variable aiToken -ErrorAction SilentlyContinue
    docker compose -f compose.yml up -d --no-deps policy-api
    Remove-Item Env:AI_MODEL -ErrorAction SilentlyContinue
    Remove-Item Env:AI_MODEL_URL -ErrorAction SilentlyContinue
}
```

The overlay inherits the existing authenticated intelligence boundary, service client credentials and fixed internal API origins. It supplies no signing keys or credentials. Expected success: HTTP 200 with `source`, `id`, `observedAt`, a redacted authoritative `snapshot`, and a nonempty `answer`. Verify the answer against the snapshot; model output is not a coverage decision. Expected failures remain protected: missing/wrong internal token or browser Origin is rejected; unavailable model returns a sanitized 503; upstream service failure returns 502. The configured model call has a 30-second timeout, so load the model before this check.

The example overlay and these commands have not been run against a real model. TLS/model authentication and deployed model network controls require environment-specific verification. See the Policy API [AI/MCP guide](../../policy-pulse-api/docs/AI-MCP.md) for the complete existing contract.

Official setup references: [Windows installation/server endpoint](https://docs.ollama.com/windows) and [local model pull/API quickstart](https://docs.ollama.com/quickstart).
