# Local Policy Pulse application

This Compose project joins the five independent repositories. Four PostgreSQL containers each have a service-specific database and user. Kafka carries asynchronous events. Notification uses Customer GraphQL; Customer validates links with Policy REST. Redis coordinates Billing reconciliation. LocalStack supplies S3. React reaches HTTP APIs through Nginx. No cross-database access or extra workflow service is introduced.

Prerequisites: Docker with Compose v2, Node 22.14+ for the realm upgrade/browser tests, and enough memory for four JVMs, Keycloak and infrastructure (8 GB or more recommended; concurrent unrelated containers need additional capacity). Clone the five sibling repositories with their existing names. Customer's actual Git/build root is currently `policy-pulse-customer-service/policy-pulse-customer-service`.

From this directory on Windows:

```powershell
.\init-env.ps1
docker compose -f compose.yml config --quiet
docker compose -f compose.yml up -d --wait keycloak
node .\upgrade-local-security.mjs
docker compose --parallel 1 -f compose.yml build policy-api billing-service customer-service notification-service ui
docker compose -f compose.yml up -d
```

If the Windows host blocks local scripts, review `init-env.ps1` and run it with a process-only override: `powershell -NoProfile -ExecutionPolicy Bypass -File .\init-env.ps1`. This does not change the machine execution policy.

`init-env.ps1` generates missing database, LocalStack, Keycloak, user and machine credentials in ignored `.env`, preserving existing values and restricting file permissions on Windows. The exact account/password variable mapping is in the [security guide](../../docs/SECURITY.md). On another OS, generate private random values for every entry listed in `init-env.ps1` and restrict file access. Keep `.env` when restarting because databases and Keycloak retain their original credentials. Keycloak imports a fresh realm once; `upgrade-local-security.mjs` applies the required scope/monitoring additions to an existing local realm without resetting users or data. An ordinary restart can use `docker compose -f compose.yml start` without rebuilding.

Open http://localhost:5173 and select Sign in. Keycloak is at http://localhost:8180; local accounts are `admin`, `policy-manager`, `billing-manager`, `support`, `reader`, and `unassigned` (the last has no application role). Obtain their generated passwords privately from `.env`. Browser login uses PKCE and the backend verifies JWTs on every business API. Direct application endpoints are loopback-only on ports 8080 (Policy), 8081 (Billing), 8082 (Customer GraphQL), 8083 (Notification); Kafka is localhost:9092. Database, Redis and S3 ports are not exposed. Notification gRPC binds to container loopback by default and is never called by React. Compose retains a localhost:9093 port mapping, but Docker port forwarding cannot reach that container-loopback listener. Use the network-namespace status probe below. Enabling access from other services requires explicitly configured bind address, authentication and TLS.

Billing uses `sandbox`, and Notification uses `local`. No payment is charged and no email/SMS is sent. Successful simulated notifications have `providerMessageId` starting with `local:`. Live provider settings are separate from this Compose file.

Run the non-mutating authentication checks first:

```powershell
node .\verify-machine-auth.mjs
Set-Location D:\ReactApps\policy-pulse-ui
npm ci
npm run test:gateway
npm run test:stack -- --security-only
```

Wait for the four backend startup logs/health endpoints before gateway checks; the UI's static `/healthz` alone does not establish backend readiness. The browser runner uses the official login form/PKCE flow and reads local passwords privately from Notification's `.env`. `--security-only` does not create business records. `npm run test:browser` uses the same real-stack authentication runner.

The full browser workflow creates unique policies/customers/payments, saves GraphQL preferences/links, verifies S3 upload/download bytes, and waits for local EMAIL/SMS notifications driven by Kafka. To include the existing Python workflow and failure-recovery checks:

```powershell
$env:POLICY_PULSE_FULL_SMOKE = '1'
try { npm run test:stack } finally { Remove-Item Env:POLICY_PULSE_FULL_SMOKE }
```

The wrapper finishes and closes the browser, then supplies its temporary ADMIN bearer token privately to the Python smoke container and `test-recovery.ps1`. The Python smoke covers PostgreSQL migrations, policy lifecycle, S3, Customer preferences and validated links, Billing idempotency/outbox events, Notification history and channel uniqueness. It retains `results/smoke-result.json` as a baseline. The recovery script briefly stops Notification, updates a linked policy, restarts Notification, and requires exactly one new event delivered through both channels, preserved earlier history and no duplicate identities. Its `finally` path attempts to restart Notification even if preparation fails. The optional sequence also runs `test-mcp.ps1`; enable MCP with `compose.intelligence.yml` before this sequence. The MCP check preserves the running configuration.

Direct `smoke.py`, Compose `smoke`, and recovery invocations require `POLICY_PULSE_ACCESS_TOKEN` supplied privately by an authorized OAuth session. The old anonymous smoke command is no longer valid. No password grant is enabled for application users, and no static user JWT is committed. Results live in ignored `results/`; browser screenshots/downloads/record IDs live in ignored UI `.browser-artifacts/`. Full workflow checks retain sample business records for inspection. If an unusually slow run expires its bearer token, obtain a fresh session and rerun rather than bypassing JWT validation.

Inspect and stop (return to the Compose directory after UI checks):

```powershell
Set-Location D:\ReactApps\policy-pulse-notification-service\deploy\local
docker compose -f compose.yml ps
docker compose -f compose.yml logs --tail 100 notification-service
docker compose -f compose.yml logs --tail 100 policy-api billing-service customer-service
docker compose -f compose.yml stop
```

Ordinary shutdown preserves PostgreSQL/Kafka/Redis volumes. LocalStack's S3 is ephemeral: re-running S3 initialization creates its bucket, but uploaded documents must be re-uploaded after the S3 container is recreated. Do not delete volumes unless you intend to erase local data.

Kafka volume initialization assigns only the named data volume's root directory to the broker's UID 1000 so the unprivileged broker can write on first startup. Topic initialization creates `payment-events`, `policy-document-uploaded` and their `.DLT` topics with three partitions. Invalid/future events go to DLT; temporary lookup failures get bounded retries first. Inspect DLT metadata through the consumer logs and use Kafka CLI tools inside the Kafka container for reviewed replay. Preserve `eventId` when replaying. Kafka send success followed by database rollback is an expected at-least-once case and is covered by database uniqueness in Notification and stable IDs in both producer outboxes.

The setup uses the official [Kafka Docker configuration](https://hub.docker.com/r/apache/kafka/) and [LocalStack configuration](https://docs.localstack.cloud/aws/customization/configuration-options/). This is local runtime orchestration, not an AWS deployment or a saga engine; cross-service work remains independently owned and eventually consistent.

## Optional read-only MCP smoke

Use existing records from `results/smoke-result.json`; MCP verification does not need a model or create business records. Start Policy API with `compose.yml` plus `compose.intelligence.yml`, supplying the MCP token privately, before running the check. The overlay supplies Docker service origins and bounded local deadlines (8s downstream, 25s MCP); application defaults remain 3s and 10s.

```powershell
# With the local MCP stack already running:
.\capture-mcp-expected.ps1
.\test-mcp.ps1 -ExpectedRecords /results/mcp-expected.json
```

The capture script uses SELECTs for allowlisted fields and verifies the negative test ID is absent. The smoke verifies all four tools over actual MCP and compares their complete minimized responses with PostgreSQL. It records 39 individual cases and writes failures as well as successes to ignored `results/mcp-result.json`. Omit `-ExpectedRecords` only when ID/status/privacy checks without full database comparisons are sufficient.

`test-mcp.ps1` now tests the existing stack: it does not rotate the server token, recreate Policy API or disable MCP afterwards. When its token environment variable is unset, it reads the running container's token privately and restores the caller's environment on exit. The optional full browser/workflow smoke therefore also requires MCP to be enabled beforehand. Do not rerun the data-creating workflow merely to refresh an already valid MCP baseline.

Policy API also needs `INTELLIGENCE_CLIENT_SECRET` and `OIDC_TOKEN_URI` from the base Compose configuration. The opaque MCP token does not replace the downstream Keycloak JWT. Keep `mcp-secrets.env` and comparison data private; both the credential file and `results/` are ignored. Do not print expanded Compose configuration. See [MCP testing and architecture](../../../policy-pulse-api/docs/MCP_TESTING_AND_ARCHITECTURE.md) for verified results, the timeout diagnosis, Java responsibilities and the remaining real-model step, and [AI/MCP configuration](../../../policy-pulse-api/docs/AI-MCP.md) for the separate explanation endpoint.

The [security guide](../../docs/SECURITY.md) contains the endpoint/role matrix and deployment boundaries. The [security verification report](../../docs/SECURITY-VERIFICATION-2026-10-29.md) distinguishes implementation, builds, automated tests, runtime results and outstanding external checks.

## Read-only live gRPC status check

With JAVA_HOME pointing to JDK 21 or later and Notification running, use `./grpc-status-smoke.ps1 -NotificationId 63` from this directory. Select an existing SENT record in your own dataset; record 63/customer 7 is the retained verification record here. The script uses existing generated Java stubs and a temporary Java container sharing Notification's network namespace, preserving the secure loopback listener. It verifies the status plus missing/invalid credentials, required deadlines, and unknown-ID rejection. If target/classes is missing, first run `./mvnw.cmd -DskipTests compile` from the Notification repository root. It creates no notification and prints no credentials.
