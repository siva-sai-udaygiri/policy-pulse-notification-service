# Policy Pulse security verification — 2026-10-29

**Local authentication and business integration verification: PASS. Production security clearance: OPEN / FAILING IMAGE GATES.** Live LLM inference was explicitly deferred by the user. This report continues the existing implementation; no repository reset, volume deletion, database reset, or cloud deployment was performed.

## Evidence and scope

The five working trees already contained substantial uncommitted business work. Source review covered their current Spring Security configuration, controller/GraphQL authorization, outgoing HTTP clients, React authentication, Compose/Keycloak, gRPC, deployment templates, saved Maven logs, browser logs, and smoke artifacts. The changed-file inventory lists security-task edits rather than attributing every dirty Git file to this task.

Repository roots:

- Policy API: `D:\ReactApps\policy-pulse-api`
- Billing: `D:\ReactApps\policy-pulse-billing-service`
- Customer: `D:\ReactApps\policy-pulse-customer-service\policy-pulse-customer-service`
- Notification: `D:\ReactApps\policy-pulse-notification-service`
- React: `D:\ReactApps\policy-pulse-ui`

Detailed rules, roles, identity/client configuration and startup: [SECURITY.md](SECURITY.md). Exact files grouped by repository: [SECURITY-CHANGES.md](SECURITY-CHANGES.md). Exact image findings: [SECURITY-IMAGE-FINDINGS-2026-10-29.md](SECURITY-IMAGE-FINDINGS-2026-10-29.md).

## Implementation verified in source

All four backends are OAuth2 Resource Servers with Spring/Nimbus RS256 JWT verification, exact issuer, required service audience, expiration/timestamp and subject checks. Client-qualified realm roles map to Spring authorities. Business routes require authentication; individual operations use `@PreAuthorize`, including GraphQL queries, mutations and sensitive fields. Unknown business controller methods default to deny. Stateless APIs use explicit bearer headers, exact CORS origins, no cookie/session authentication, and CSRF disabled for header-only bearer APIs.

React uses the official Keycloak adapter with Authorization Code and S256 PKCE, authentication-aware routing, role controls, authenticated REST/GraphQL/downloads, session expiry handling and clear 401/403 messages. Access and refresh tokens stay in adapter memory; temporary OIDC callback/PKCE state is adapter-managed. UI permissions improve experience; backend authorization is the boundary.

Customer → Policy, Notification → Customer, and AI → owning-service HTTP calls use separate confidential client credentials and Spring token caching/renewal. The new monitoring identity can read only `/actuator/prometheus`. Stripe uses its existing signature boundary without requiring a user JWT. Internal AI/MCP retains the existing opaque bearer/Origin checks; Kafka/SASL, outboxes, S3, Redis and gRPC business boundaries remain.

Compatibility: Policy Boot 3.5.16 uses managed Security 6.5.11; the Boot 4.1.1 services use managed Security 7.1.1. Security 6 was not forced into incompatible Boot 4 projects.

## Confirmed automated results

| Evidence | Result | Qualification |
| --- | --- | --- |
| Saved full API suite, `full-test-api.log` | 66 passed | Baseline before this continuation's narrow fixes |
| Saved full Billing suite, `full-test-billing.log` | 38 passed | Same checkpoint |
| Saved full Customer suite, `full-test-customer.log` | 39 passed | Same checkpoint |
| Saved corrected full Notification suite, `full-test-notification-fixed.log` | 66 passed | Same checkpoint; supersedes the earlier failing fixture run |
| Current focused security suites, `infra-review/metrics-test-*.log` | API 13 + Billing 12 + Customer 11 + Notification 11 = 47 passed | Real signed JWT/JWKS tests, including monitoring least privilege |
| Current Customer token failure/service tests, `customer-token-failure-test.log` | 21 passed | 10 client + 11 service tests; auth failures and bounded timeout make no unauthenticated Policy request |
| Current UI image build, `resume-compose-build.log` | Lint,21 tests, TypeScript/Vite build passed | Docker build repeats its required built-in checks; later logging-only rebuild passed |
| Current release renderer, `resume-render-test.log` | 6 passed | Includes HTTPS issuer/JWKS/token URLs and exact CORS origins |
| Current Terraform | fmt-check 0; validate 0 | Offline syntax/provider validation, no plan/apply |
| Current Kubernetes/YAML | Kustomization rendered; changed YAML parsed | Does not establish API-server/CRD acceptance or rollout |
| Generated-secret comparison, `source-secret-check.json` | 364 Git source candidates,20 configured secret values, 0 matches | Exact-value leak check, not a general secret scanner |

The saved full suites total 209 passing tests. The focused 47 and 21 results overlap earlier suites; they are not added to 209 as unique coverage. Host Maven tests used JDK 25 with Java 21 release targets. All four application images compiled/packaged with Java 21. Docker Java builds used `-DskipTests package`; compilation is distinct from test execution. No entire backend suite was rerun without a relevant change.

Automated JWT coverage includes missing, malformed, expired, wrong-issuer, wrong-audience and invalid-signature401 responses; allowed access; insufficient-role403; direct method authorization; untrusted client role rejection; GraphQL aliases/operations; machine least privilege; signed Stripe webhook acceptance and invalid-signature rejection; AI/MCP authentication; and gRPC authentication/deadline/error behavior. Existing PostgreSQL/Testcontainers and embedded-Kafka regression evidence covers outboxes, replay/deduplication, poison events, DLT, retries and delivery recovery.

## Actual running-system checks in this continuation

| Check | Observed result | Evidence |
| --- | --- | --- |
| Keycloak startup and local realm upgrade | Healthy; existing users/passwords retained; basic subject scope + monitoring client added | `upgrade-local-security.mjs` completed |
| All four services | Readiness UP after startup | `wait-ready.mjs` runner output |
| Client credentials | All three business clients accepted; invalid secret rejected; wrong audience 401; writes/enumeration denied; untrusted CORS rejected | `resume-machine-auth.log` |
| Monitoring credentials | Prometheus 200 on all four services; business access 403 / GraphQL FORBIDDEN | Same live probe |
| React PKCE login/logout | ADMIN, READ_ONLY and unassigned accounts exercised; valid API access, reader writes403, GraphQL FORBIDDEN, unassigned denial | `resume-browser-final.log`, UI `.browser-artifacts/stack-mvtw7p6u/result.json` |
| Authenticated HTTP workflow | Policy12, customer 11, payment 11; S3 byte equality; GraphQL preferences/link validation; Billing idempotency/outbox; Kafka notifications | `deploy/local/results/smoke-result.json` |
| Notification outage/recovery | Event created while stopped; two recovered EMAIL/SMS deliveries; 10 previous notifications preserved; no duplicate identity | `deploy/local/results/recovery-result.json` |
| Live MCP | initialize/list/call, all four owning APIs, redacted results; anonymous/Origin/unknown mutation rejected | `deploy/local/results/mcp-result.json` |
| gRPC GetNotificationStatus | Existing notification 63/customer 7 remains SENT; missing/invalid token, absent deadline and unknown ID rejected | `resume-grpc-status.log` |
| Gateway after MCP restoration | Application routing, 401, static headers/caching, 14 blocked internal/unknown routes | `resume-gateway.log` |
| OAuth access-log redaction | Synthetic callback query excluded; one safe logger emitted the request | `log-redaction-result.json` |

Logs named without a repository prefix are retained under `C:\Users\udaya\policy-pulse-security-work`. Runtime smoke results are under Notification's ignored `deploy/local/results`. The earlier complete UI business-and-security browser run remains valid (`browser-stack.log`, `stack-mvsz9f73`); this continuation used the new security-only mode to avoid repeating that completed UI business sequence.

## Failures found and corrected

- Earlier Notification regressions used anonymous HTTP calls and no OAuth token endpoint. Authenticated fixtures corrected the tests without disabling security; the corrected 66-test suite passed.
- Initial Keycloak browser tokens lacked the required subject claim because the UI client omitted standard `basic` scope. Realm configuration and non-destructive upgrade now supply it; live authenticated APIs passed.
- Customer obtained tokens outside its reactive timeout/error handling. Token failures now become the documented upstream-unavailable error and cannot write a link; focused regressions passed.
- Monitoring had private network rules but no usable machine authority. The dedicated client/role and ServiceMonitor OAuth2 configuration now support authenticated metrics. Live endpoint authorization passed; a deployed Operator scrape remains unverified.
- API's first new metrics test returned 404 because Boot 3 disables external metric registries during tests. Test-only `@AutoConfigureObservability` enabled the actual exporter;13 focused API tests passed.
- The old extended browser run passed HTTP/recovery/MCP, then timed out in CDP. A later resumed attempt timed out during initial navigation. The runner now tracks execution contexts, retries only navigation-related read polling, schedules authentication navigation after acknowledging CDP, and runs slow external checks after browser cleanup. The final combined run exited 0.
- Nginx's inherited logger emitted a second log containing callback query strings. Server-level safe logging overrides inheritance; the live synthetic query/duplicate-logger probe passed.

## Current unresolved image findings

Fresh Trivy 0.69.3 scans used vulnerability DB updated 2026-10-29 13:09:46 UTC and Java DB updated 2026-10-29 01:08:14 UTC. All seven scans completed normally with no suppressions. Exit 1 means findings failed the security gate, not a scanner error.

| Image | HIGH | CRITICAL |
| --- | ---: | ---: |
| Policy API | 3 | 5 |
| Billing | 2 | 1 |
| Customer | 1 | 1 |
| Notification | 3 | 1 |
| React/Nginx | 7 | 1 |
| Kafka 3.9.2 | 60 | 7 |
| Keycloak 26.8.1 | 3 | 0 |
| Total package/CVE occurrences across images | 79 | 16 |

These are 95 image/package findings, not 95 unique CVEs or proof that every component is exploitable through an application route. Scanner metadata lists fixed versions for 93 occurrences; two Keycloak OpenJDK findings have no fix listed. All five app images include a fixable critical Brotli package finding. Java findings include Snappy/Guava and five existing Policy Spring/MCP matches. The five Policy applicability exceptions were not newly suppressed or extended; authorization changed, so their required reassessment remains open. Framework/MCP fixed versions can cross compatibility boundaries and require a coordinated migration rather than an untested override.

Raw reports, exact image IDs, scanner logs and fixability data: Notification `target/security-verification-2026-10-29/scans/`. The final UI logging image was rescanned. [The checked-in findings inventory](SECURITY-IMAGE-FINDINGS-2026-10-29.md) includes every package/CVE/version/fix record. Dependency/base-image remediation and compatibility testing are remaining work; this report grants no production security clearance.

## Unverified or deliberately deferred

- Live model inference and model quality: no confirmed Ollama endpoint/model; explicitly deferred by the user. Existing AI code was neither removed nor disabled to bypass the check. Exact follow-up setup and authenticated request: [AI-LIVE-TEST.md](AI-LIVE-TEST.md).
- A real Policy Pulse Kubernetes/EKS rollout, server-side CRD validation, Prometheus Operator token renewal/scraping, AWS IAM/RDS/S3/network reachability and production backups. The selected kubeconfig points to a different EKS project; it was not contacted or modified. Terraform validation and rendering are not cloud integration tests.
- Real Stripe charges/webhook delivery, external SMTP/SMS, production HTTPS, Kafka SASL/TLS, remote gRPC TLS and production identity availability. Local Stripe signature tests, simulated delivery and secure-loopback gRPC do not establish these external integrations.
- Redis owner-token lock implementation remains reviewed and exercised by existing Billing paths; this continuation did not claim a multi-replica Redis failure-injection test.
- Tenant/customer self-service isolation: there is no trusted subject-to-customer/tenant mapping in the domain. Assigned staff roles intentionally work across the portfolio. Denying an unassigned user's guessed IDs does not establish tenant isolation.

The prior 75% estimate is not measured coverage or a readiness score. Use the evidence categories above instead.

## Resume locally

The secured local application was left running at `http://localhost:5173`; Keycloak is `http://localhost:8180`. Infrastructure credentials remain in ignored `.env`; no values are included in this report. For an ordinary later restart:

```powershell
Set-Location D:\ReactApps\policy-pulse-notification-service\deploy\local
docker compose -f compose.yml start
```

For a fresh checkout or missing images, use the complete initialization/upgrade/sequential-build instructions in [SECURITY.md](SECURITY.md). Read generated passwords privately from `.env`; accounts are admin, policy-manager, billing-manager, support, reader and unassigned.

Focused repeat commands, only when changes warrant them:

```powershell
# From deploy/local, after readiness:
node .\verify-machine-auth.mjs
# Requires existing compiled classes and JAVA_HOME pointing to JDK 21+:
.\grpc-status-smoke.ps1 -NotificationId 63
Set-Location D:\ReactApps\policy-pulse-ui
npm run test:gateway
npm run test:stack -- --security-only
```

Next blocking security work is image/dependency remediation, including compatibility review for the Policy framework/MCP findings, followed by affected tests and rescans. Remaining external checks require the intended deployment environment and, for AI, a running installed model.
