# Policy Pulse final completion and handoff

Completed 2026-10-09, America/New_York. Continued the five existing repositories in D:\ReactApps. **The local portfolio application is ready for a functional handoff at http://localhost:5173.** All five applications, cross-service workflows, browser checks, broker/notification recovery, and local MCP verification passed against the final images. **Security remediation is not an unconditional PASS: the local Kafka 3.9.2 image retains 57 HIGH and 6 CRITICAL package matches.** It is not cleared for production use. Policy also retains five narrowly scoped, documented exception matches, expiring 2026-11-08.

No functional local blocker remains. Production release remains blocked by the Kafka image findings if that image is used, authenticated public-access configuration, and the external deployment/provider inputs below. No GitHub push, registry push, AWS provisioning, Kubernetes deployment, real payment, or real email/SMS delivery was performed. MCP is disabled again and returns HTTP 404.

PASS means the stated scope passed; PENDING means an external or unexecuted check remains; FAIL means an observed check did not meet its gate. Earlier evidence is explicitly identified rather than presented as a new execution.

| Required area | Result | Actual evidence and boundary |
| --- | --- | --- |
| 1. Policy Service | **PASS locally, with security exceptions** | 50 tests, zero failures/errors/skips; Java 21 verify/package completed October 8 after the last application/POM changes. Final image running and readiness UP; live workflows and MCP passed October 9. |
| 2. Billing Service | **PASS locally** | 25 tests, zero failures/errors/skips, rerun October 9 after LZ4 fix. Image rebuilt, final HIGH/CRITICAL scan empty, sandbox payment/idempotency/outbox verified. |
| 3. Customer Service | **PASS locally** | 25 tests, zero failures/errors/skips, October 8 after dependency changes. Nested Git root confirmed. Final image scan empty; live GraphQL preferences/relationships and Policy validation passed. |
| 4. Notification Service | **PASS locally** | 52 tests, zero failures/errors/skips, rerun October 9 after LZ4 fix. Protobuf/gRPC generated and packaged; final image scan empty; delivery/recovery passed. Surefire contains the 52 tests; Failsafe reports no additional tests. |
| 5. React UI | **PASS locally** | Latest October 8 Docker build ran lint, all 12 tests and production build successfully. Nginx 1.30.5 Alpine image passed October 9 scan, gateway and live desktop/mobile browser checks. |
| 6. Cross-service workflows | **PASS, October 9** | Policy 6/customer 5/payment 5; 10 baseline notification rows. REST, GraphQL, S3 round trip, sandbox payment request idempotency, outboxes, Kafka and unique channel delivery verified. See workflow-smoke.log and runtime-results/smoke-result.json. |
| 7. Kafka and Notification recovery | **PASS functionally, October 9** | Both stopped; event a61c9813-e4a8-444c-ab6d-3612f72e8597 observed PENDING in Policy PostgreSQL. After broker and consumer restart it became PUBLISHED and produced exactly two SENT deliveries, preserving ten baseline rows and unique identities. Broker image security gate separately FAILS. |
| 8. AI/ChatClient and MCP | **PASS for fixtures/local MCP; PENDING for live model** | Policy's 21 intelligence tests include real HTTP through ChatClient/Ollama adapter fixtures and MCP protocol tests. October 9 live MCP called exactly four read-only tools against all services, rejected unauthenticated/Origin/mutation requests, and restored disabled state. No installed/live model quality test. |
| 9. Docker builds and security | **PASS for five application builds/gates; FAIL for Kafka scan** | Final running image IDs match reviewed scan IDs. Billing/Notification rebuilt only because their POMs changed. Policy's gate has five retained exception matches; other app images have zero HIGH/CRITICAL matches. Kafka has 63 unsuppressed matches. |
| 10. GitHub Actions CI/CD | **PASS local validation; PENDING hosted execution** | All 17 workflows passed actionlint 1.7.12 on October 9 after fixing ten invalid Trivy action references. No hosted workflow, ECR publish, OIDC exchange or deployment ran. Files remain uncommitted. |
| 11. Terraform and Kubernetes | **PASS in retained local verification record; PENDING cloud/server validation** | Existing verification records Terraform fmt/validate, five renderer tests, and kubeconform: 33 valid, zero invalid/errors/skipped. Relevant configuration remains unchanged since that record. Those checks were not rerun; their standalone console logs were not retained. No Terraform plan/apply or Kubernetes server dry-run/rollout was executed. |
| 12. Vulnerabilities/exceptions | **PARTIAL: Policy exceptions reviewed; Kafka unresolved** | Exact Policy dependency/CVE/fix/applicability/expiry table and complete Kafka inventory below. No new ignore rules or severity reductions were introduced. |
| 13. Credentials/live integrations/cloud | **PENDING** | Live Stripe/webhook, email/SMS, optional Ollama model, authenticated ingress, GitHub/OIDC setup, external Kafka/Redis and AWS infrastructure remain operator tasks. No Policy Pulse AWS deployment was performed or verified in this handoff. |

Evidence is relative to this Notification repository unless an absolute path or sibling repository is shown. New raw logs, scan JSON and preserved prior evidence are in [target/handoff-2026-10-09](../target/handoff-2026-10-09/). [HANDOFF-EVIDENCE-2026-10-09.json](HANDOFF-EVIDENCE-2026-10-09.json) consolidates observed results, full image IDs, scan database timestamps and exact remaining findings. [HANDOFF-WORKTREE-2026-10-09.json](HANDOFF-WORKTREE-2026-10-09.json) lists every uncommitted path and the exact changes made in this handoff. Target directories and browser artifacts are ignored by Git; retain them with the workstation/archive if raw evidence is needed later.

The backend test evidence is:

| Application | Verify/package log | Test report directory | Latest passing run |
| --- | --- | --- | --- |
| Policy | [security-final-verify.log](../../policy-pulse-api/target/security-final-verify.log) | policy-pulse-api/target/surefire-reports/TEST-*.xml | October 8, 14:14 EDT; 50 tests |
| Billing | [billing-verify.log](../target/handoff-2026-10-09/billing-verify.log) | policy-pulse-billing-service/target/surefire-reports/TEST-*.xml | October 9, 13:16 EDT; 25 tests |
| Customer | [security-final-verify.log](../../policy-pulse-customer-service/policy-pulse-customer-service/target/security-final-verify.log) | policy-pulse-customer-service/policy-pulse-customer-service/target/surefire-reports/TEST-*.xml | October 8, 19:21 EDT; 25 tests |
| Notification | [notification-verify.log](../target/handoff-2026-10-09/notification-verify.log) | policy-pulse-notification-service/target/surefire-reports/TEST-*.xml | October 9, 13:18 EDT; 52 tests |

All 152 backend tests passed with zero failures, errors or skips. The [Maven evidence summary](../target/handoff-2026-10-09/maven-evidence.json) records each suite and compares the newest source/POM timestamp to its completed verification log. Policy and Customer were not rerun because no newer application/dependency changes invalidated those results. Java 21 was selected explicitly; the host's default Java is 11.

UI lint, 12 passing tests and the production bundle are recorded directly in [security-ui-final-docker-build.log](../target/security-ui-final-docker-build.log). The October 8 [npm audit JSON](../../policy-pulse-ui/.browser-artifacts/security-final-npm-audit.json) has zero vulnerabilities at every severity; the lockfile has not changed since that audit. The older fixture browser verification is retained in [UI verification](../../policy-pulse-ui/docs/VERIFICATION-2026-10-06.md). It was not repeated. The live browser check was repeated because backend dependencies and the Nginx image changed.

October 9 runtime evidence is:

| Check | Evidence | Result detail |
| --- | --- | --- |
| Cross-service smoke | [workflow-smoke.log](../target/handoff-2026-10-09/workflow-smoke.log), [result JSON](../target/handoff-2026-10-09/runtime-results/smoke-result.json) | New local sandbox records retained; no real provider calls. |
| Durable broker outage | [broker-outage.json](../target/handoff-2026-10-09/broker-outage.json), [broker-recovery.json](../target/handoff-2026-10-09/broker-recovery.json) | Same persisted event changed from PENDING while broker stopped to PUBLISHED after restart. |
| Notification recovery | [recovery-verify.log](../target/handoff-2026-10-09/recovery-verify.log), [result JSON](../target/handoff-2026-10-09/runtime-results/recovery-result.json) | Exactly two recovered EMAIL/SMS notifications; ten baseline rows preserved; no duplicate identities. |
| Historical data/volumes | [persistence-check.json](../target/handoff-2026-10-09/persistence-check.json), volumes-before.txt and volumes-final.txt | Historical policy 4 and its ten baseline notification IDs retained; same six named volumes before/after. No database/volume deletion or reset performed. |
| Live MCP | [mcp-smoke.log](../target/handoff-2026-10-09/mcp-smoke.log), [result JSON](../target/handoff-2026-10-09/runtime-results/mcp-result.json) | policySummary, paymentSummary, customerSummary, notificationStatus; redaction and access rejection verified. |
| Gateway | [gateway-smoke.log](../target/handoff-2026-10-09/gateway-smoke.log) | SPA/assets headers, no-store API responses, REST/GraphQL routing, 14 blocked internal/management routes. |
| Real browser | [browser-stack.log](../target/handoff-2026-10-09/browser-stack.log), [browser result JSON](../../policy-pulse-ui/.browser-artifacts/stack-mv18utqx/result.json) | Policy 7/customer 6/payment 6, notifications 49-56; S3 upload/download, channels, details, desktop/mobile; no uncaught browser exceptions. |
| Visual inspection | [desktop](../../policy-pulse-ui/.browser-artifacts/stack-mv18utqx/notifications.png), [mobile](../../policy-pulse-ui/.browser-artifacts/stack-mv18utqx/mobile-overview.png) | Both inspected October 9; navigation/content fit and statuses/details display correctly. |
| Final health and isolation | [runtime-final.json](../target/handoff-2026-10-09/runtime-final.json), [runtime image IDs](../target/handoff-2026-10-09/runtime-image-ids.txt) | Four readiness endpoints UP; four Prometheus endpoints HTTP 200 with JVM metrics; UI health 200; disabled MCP 404; application host ports bound to 127.0.0.1. |

The final Docker builds and scans are listed below. Scan counts are HIGH/CRITICAL only, include unfixed findings, and use Trivy 0.69.3. The vulnerability database was updated once: 2026-10-09T13:10:00Z, downloaded at 17:12:18Z; Java index metadata is retained alongside it. Billing/Notification rescans reused that same database after the specific LZ4 patch. Full IDs and scan timestamps are in the evidence JSON; abbreviated IDs below match the running containers.

| Image | Final image ID prefix | Raw HIGH / CRITICAL | Active HIGH / CRITICAL | Build evidence | Scan evidence |
| --- | --- | --- | --- | --- | --- |
| policy-pulse-api:local | 61e41e19b443 | 1 / 4 | 0 / 0, five excepted matches | target/security-policy-docker-build.log, October 8 | scans/policy-pulse-api-local.json |
| policy-pulse-billing:local | b8a0b0813707 | 0 / 0 | 0 / 0 | handoff billing-docker-build.log, October 9 | scans/policy-pulse-billing-patched.json |
| policy-pulse-customer:local | ce21b0850dc2 | 0 / 0 | 0 / 0 | target/security-final-docker-build.log, October 8 | scans/policy-pulse-customer-local.json |
| policy-pulse-notification:local | 1683e2e3c825 | 0 / 0 | 0 / 0 | handoff notification-docker-build-retry.log, October 9 | scans/policy-pulse-notification-patched.json |
| policy-pulse-ui:local | 27eef191de1f | 0 / 0 | 0 / 0 | target/security-ui-final-docker-build.log, October 8 | scans/policy-pulse-ui-local.json |
| apache/kafka:3.9.2 | 05b4616e0702 | 57 / 6 | 57 / 6; FAIL | Upstream image pulled in prior session; target/security-kafka-pull.log; started/recovered October 9 | scans/apache-kafka-3.9.2.json |

All scan paths above are under target/handoff-2026-10-09/. “handoff” build logs are in that directory; the older target build logs remain at their original locations. Policy's scan retains all five suppressed records and their statements; it must not be described as a raw zero-finding scan. PostgreSQL, Redis, LocalStack and test-tool images were not security-scanned in this bounded application/Kafka pass; broader infrastructure clearance is not claimed.

The initial Billing/Notification scans each found at.yawk.lz4:lz4-java 1.10.1, CVE-2026-106451, HIGH according to Trivy. Both POMs now select 1.11.4, the [maintainer's fixed version](https://github.com/yawkat/lz4-java/security/advisories/GHSA-mcr4-qmvw-px4g). Both Maven runs passed, each JAR contains exactly one LZ4 1.11.4 library, and rebuilt-image gates exited 0. See [packaged-lz4.jsonl](../target/handoff-2026-10-09/packaged-lz4.jsonl). Notification's first Docker attempt failed on truncated Maven Central downloads; one retry succeeded. The failed log is preserved as notification-docker-build.log and is not counted as a passing attempt. No framework major version was changed in this handoff: the existing Policy Boot 3.5.16 and other services' Boot 4.1.1 were retained.

Policy's existing exceptions were rechecked against source, tests and upstream advisories on October 9. No exception file was changed. Each rule requires its exact Maven package version and app/app.jar/BOOT-INF/lib path, expires **2026-11-08**, and must be revisited sooner if routing, authentication, view rendering, SSE transport or dependency versions change. Fix availability does not imply a drop-in compatible Spring AI/Boot migration. Scanner severities below are retained even where vendor severity differs.

| Exact dependency | Vulnerability | Trivy severity | Available fix | Application-specific justification | Expiry |
| --- | --- | --- | --- | --- | --- |
| io.modelcontextprotocol.sdk:mcp-core:0.18.3 | CVE-2026-35568 | HIGH | MCP SDK 1.0.0 | [Maintainer advisory](https://github.com/modelcontextprotocol/java-sdk/security/advisories/GHSA-8jxr-pr72-r468) excludes Spring AI servers. Additional servlet filter rejects every Origin and requires a dedicated bearer token on both fixed internal paths; protocol/access tests and live smoke pass. | 2026-11-08 |
| org.springframework:spring-webmvc:6.2.19 | CVE-2026-47884 | CRITICAL | 6.2.20 enterprise; 7.0.9 OSS | [Vendor prerequisite](https://spring.io/security/cve-2026-47884/): XsltView plus implicit view-name mapping. Policy has REST handlers and no XSLT/view resolver or implicit view rendering. | 2026-11-08 |
| org.springframework:spring-webmvc:6.2.19 | CVE-2026-47890 | CRITICAL | 6.2.20 enterprise; 7.0.9 OSS | [Vendor prerequisite](https://spring.io/security/cve-2026-47890/): rendered view fragments over SSE. MCP serializes JSON-RPC strings; it does not render view fragments. | 2026-11-08 |
| org.springframework:spring-webflux:6.2.19 | CVE-2026-47890 | CRITICAL | 6.2.20 enterprise; 7.0.9 OSS | Same absent fragment-rendering prerequisite; no WebFlux/MVC templates or fragment renderers in Policy. | 2026-11-08 |
| org.springframework:spring-webflux:6.2.19 | CVE-2026-47892 | CRITICAL | 6.2.20 enterprise; 7.0.9 OSS | [Vendor prerequisite](https://spring.io/security/cve-2026-47892/): WebFlux functional header predicates. Policy uses MVC and servlet MCP routes, with authentication in an earlier filter; no reactive functional server routes. | 2026-11-08 |

Exact exception statements, source links, transport evidence and removal conditions remain in [Policy SECURITY-TRIAGE.md](../../policy-pulse-api/docs/SECURITY-TRIAGE.md) and [.trivyignore.yaml](../../policy-pulse-api/.trivyignore.yaml).

Kafka's 63 package matches remain **OPEN, unsuppressed, without an accepted applicability exception**. Review by **2026-10-16 or before any shared/public/production use, whichever comes first**. Loopback exposure and local sample-only use limit the deployment scope but do not establish that the vulnerabilities are inapplicable. Individual package fixes are listed in the complete table below; a tested replacement broker image is still required for security clearance. The [Apache downloads list](https://kafka.apache.org/downloads/) and release announcements did not establish a later 3.9 patch image during this check. No speculative Kafka major upgrade or manual JAR replacement was attempted. Production configuration expects separately supplied TLS Kafka endpoints; do not promote this local broker image as security-cleared infrastructure.

CI/CD configuration was reviewed in each repository. Both security and publishing workflows had an unavailable Trivy commit reference, a9c7b0f06e461e9d4b4d1711f154ee024b8d7ab8 (upstream returned 404). All ten now pin ed142fd0673e97e23eac54620cfb913e5ce36c25, the signed [v0.36.0 release commit](https://github.com/aquasecurity/trivy-action/releases/tag/v0.36.0). Its [entrypoint supports a single YAML ignore file](https://github.com/aquasecurity/trivy-action/blob/ed142fd0673e97e23eac54620cfb913e5ce36c25/entrypoint.sh), so Policy's version/path/expiry rules are preserved. HIGH/CRITICAL gating including unfixed findings remains enabled. Security workflows retain JSON reports; Policy's publish workflow also retains suppressed findings. Publishing is manual, tests/builds images, pushes an immutable tag, scans the exact digest, and records a release digest only after its gate passes. A failed scan can leave an unpromoted image in ECR. Hosted execution and environment protections have not been verified.

Local actionlint logs are actionlint-policy-pulse-api.log, actionlint-policy-pulse-billing-service.log, actionlint-policy-pulse-customer-service.log, actionlint-policy-pulse-notification-service.log and actionlint-policy-pulse-ui.log under the handoff directory. Successful actionlint output is empty; exit codes, start/end times and log paths are recorded in [executed-checks.json](../target/handoff-2026-10-09/executed-checks.json). All five lint invocations exited 0. Git whitespace checks passed in all five roots.

Terraform and Kubernetes verification was reused from the dated [verification record](VERIFICATION.md) and the preserved October 8 report at target/handoff-2026-10-09/previous-report.md. Configuration file timestamps precede that record, and source hashes confirm no Terraform/Kubernetes/observability changes in this handoff. Standalone console logs for those older validations are absent; this is retained documentary evidence, not a fresh independent execution. Configured resources include private EKS, four encrypted RDS databases, immutable ECR repositories, private/versioned S3 and Policy IRSA; Kubernetes includes private Services, probes, limits, NetworkPolicy, separate management endpoints and digest-based release rendering. The default release keeps intelligence disabled. Actual AWS account/network/versions/capacity, cluster admission, secrets, TLS, routing and monitoring remain externally unverified. See [deployment instructions](../deploy/README.md), [release renderer](../deploy/k8s/render.mjs), [Terraform](../deploy/terraform/) and [observability configuration](../deploy/observability/README.md).

The outstanding external steps are:

- Review and commit the preserved work in each independent repository, including Notification's first commit. GitHub push still requires approval. Configure protected GitHub environments, exact OIDC subjects, repository variables and trusted VPC-connected deployment runner; then verify hosted CI/publishing.
- Supply the intended AWS account/region, VPC/subnets, administrator/runner roles and security groups, and secured Terraform state backend. Review a real plan and its costs before separately authorizing provisioning. No plan/apply/destroy was executed here; no AWS deployment is evidenced by this handoff.
- Supply a security-reviewed Kafka deployment and Redis with required TLS/authentication and private reachability. Resolve or explicitly assess Kafka findings before release; do not reuse the local image on the basis of functional tests alone.
- Supply immutable release image digests, database users/secrets and RDS CA, and configure authenticated ingress, authorization, DNS/TLS and monitoring/alert destinations. Application HTTP APIs are not cleared for public exposure without that gateway/authorization boundary. Kubernetes server validation and rollout remain PENDING.
- Configure and verify Stripe test/webhook credentials and real email/SMS or SMTP providers separately. This handoff used only sandbox payments and local simulated delivery. SMTP's provider-acceptance/database-commit duplicate window remains documented; exactly-once external delivery is not claimed.
- Optional AI chat needs an approved installed Ollama model and private reachability. Real-model availability/quality is PENDING. MCP needs a private token and one enabled instance or session-aware routing; normal local/cloud configuration keeps it disabled.
- LocalStack S3 is ephemeral across container recreation/restarts. New upload/download bytes were verified; persistence of historical document objects across that emulator lifecycle is not claimed. Keep the existing local .env with its six persisted database/Kafka/Redis volumes.

The current branches and all pre-existing work were preserved:

| Git root under D:\ReactApps | Branch | Handoff state |
| --- | --- | --- |
| policy-pulse-api | main | Existing uncommitted work retained |
| policy-pulse-billing-service | master | Existing uncommitted work retained |
| policy-pulse-customer-service/policy-pulse-customer-service | master | This is the actual nested Git/build root; existing work retained |
| policy-pulse-notification-service | master, no commits yet | Existing staged baseline and unstaged/untracked work retained; nothing staged or committed by this handoff |
| policy-pulse-ui | practice-hidden-production-incident | Incident-practice branch preserved exactly |

The exact source/document files changed in this final handoff are:

| Repository | File paths relative to that Git root | Purpose |
| --- | --- | --- |
| Policy | .github/workflows/security.yml; .github/workflows/publish.yml | Correct Trivy action commit pin |
| Billing | pom.xml; .github/workflows/security.yml; .github/workflows/publish.yml | Select fixed LZ4 1.11.4; correct action pins |
| Customer nested root | .github/workflows/security.yml; .github/workflows/publish.yml | Correct action pins |
| Notification | pom.xml; .github/workflows/security.yml; .github/workflows/publish.yml | Select fixed LZ4 1.11.4; correct action pins |
| Notification | docs/FINAL-REPORT.md; docs/VERIFICATION.md | Final report; clarify historical checkpoint wording |
| Notification | docs/HANDOFF-EVIDENCE-2026-10-09.json; docs/HANDOFF-WORKTREE-2026-10-09.json | Durable evidence summary and exact Git/change inventory |
| UI | .github/workflows/security.yml; .github/workflows/publish.yml | Correct action pins; preserve branch and application source |

No other application source, Dockerfile, schema migration, Terraform or Kubernetes file was changed in this handoff. Prior report/runtime results and superseded Billing/Notification Surefire reports were copied into the handoff evidence directory before refreshing generated outputs. New ignored logs, scripts, scans, build/test products and the unique browser artifact folder are listed in the evidence inventory. All application work remains uncommitted; the worktree JSON records every path/status rather than hiding it in directory abbreviations. No reset, clean, branch switch, history rewrite or deletion of application data/volumes occurred.

The stack is left running. From D:\ReactApps\policy-pulse-notification-service\deploy\local, reuse the final local images with:

    docker compose -f compose.yml up -d --no-build --pull never

Open http://localhost:5173. Use docker compose -f compose.yml stop when finished; it retains the named volumes. Nginx was reloaded after upstream container replacement so its service addresses match the final containers. Further feature work, dependency upgrades, scans and deployment are outside this completed handoff.

The following is the complete unresolved Kafka HIGH/CRITICAL inventory from the October 9 scan. Every row has disposition OPEN, no suppression or approved exception, and review date 2026-10-16 (or before deployment). Fixes are scanner-reported individual package versions, not a claim that a compatible patched broker distribution was verified. Package paths and source references are retained in the raw scan and evidence JSON.

| Dependency | Installed version | Vulnerability | Severity | Available package fix |
| --- | --- | --- | --- | --- |
| gnutls | 3.8.11-r0 | CVE-2026-33845 | CRITICAL | 3.8.13-r0 |
| gnutls | 3.8.11-r0 | CVE-2026-42010 | CRITICAL | 3.8.13-r0 |
| gnutls | 3.8.11-r0 | CVE-2026-1584 | HIGH | 3.8.12-r0 |
| gnutls | 3.8.11-r0 | CVE-2026-33846 | HIGH | 3.8.13-r0 |
| gnutls | 3.8.11-r0 | CVE-2026-3833 | HIGH | 3.8.13-r0 |
| gnutls | 3.8.11-r0 | CVE-2026-42009 | HIGH | 3.8.13-r0 |
| libcrypto3 | 3.5.5-r0 | CVE-2026-31789 | CRITICAL | 3.5.6-r0 |
| libcrypto3 | 3.5.5-r0 | CVE-2026-14456 | HIGH | 3.5.8-r0 |
| libcrypto3 | 3.5.5-r0 | CVE-2026-28387 | HIGH | 3.5.6-r0 |
| libcrypto3 | 3.5.5-r0 | CVE-2026-28388 | HIGH | 3.5.6-r0 |
| libcrypto3 | 3.5.5-r0 | CVE-2026-28389 | HIGH | 3.5.6-r0 |
| libcrypto3 | 3.5.5-r0 | CVE-2026-28390 | HIGH | 3.5.6-r0 |
| libcrypto3 | 3.5.5-r0 | CVE-2026-45447 | HIGH | 3.5.7-r0 |
| libexpat | 2.7.4-r0 | CVE-2026-45186 | HIGH | 2.8.1-r0 |
| libexpat | 2.7.4-r0 | CVE-2026-66046 | HIGH | 2.8.4-r0 |
| libexpat | 2.7.4-r0 | CVE-2026-76641 | HIGH | 2.8.4-r0 |
| libexpat | 2.7.4-r0 | CVE-2026-76956 | HIGH | 2.8.4-r0 |
| libexpat | 2.7.4-r0 | CVE-2026-76957 | HIGH | 2.8.4-r0 |
| libexpat | 2.7.4-r0 | CVE-2026-93990 | HIGH | 2.8.5-r0 |
| libpng | 1.6.54-r0 | CVE-2026-25646 | HIGH | 1.6.55-r0 |
| libssl3 | 3.5.5-r0 | CVE-2026-31789 | CRITICAL | 3.5.6-r0 |
| libssl3 | 3.5.5-r0 | CVE-2026-14456 | HIGH | 3.5.8-r0 |
| libssl3 | 3.5.5-r0 | CVE-2026-28387 | HIGH | 3.5.6-r0 |
| libssl3 | 3.5.5-r0 | CVE-2026-28388 | HIGH | 3.5.6-r0 |
| libssl3 | 3.5.5-r0 | CVE-2026-28389 | HIGH | 3.5.6-r0 |
| libssl3 | 3.5.5-r0 | CVE-2026-28390 | HIGH | 3.5.6-r0 |
| libssl3 | 3.5.5-r0 | CVE-2026-45447 | HIGH | 3.5.7-r0 |
| musl | 1.2.5-r21 | CVE-2026-40200 | HIGH | 1.2.5-r23 |
| musl-utils | 1.2.5-r21 | CVE-2026-40200 | HIGH | 1.2.5-r23 |
| openssl | 3.5.5-r0 | CVE-2026-31789 | CRITICAL | 3.5.6-r0 |
| openssl | 3.5.5-r0 | CVE-2026-14456 | HIGH | 3.5.8-r0 |
| openssl | 3.5.5-r0 | CVE-2026-28387 | HIGH | 3.5.6-r0 |
| openssl | 3.5.5-r0 | CVE-2026-28388 | HIGH | 3.5.6-r0 |
| openssl | 3.5.5-r0 | CVE-2026-28389 | HIGH | 3.5.6-r0 |
| openssl | 3.5.5-r0 | CVE-2026-28390 | HIGH | 3.5.6-r0 |
| openssl | 3.5.5-r0 | CVE-2026-45447 | HIGH | 3.5.7-r0 |
| p11-kit | 0.25.5-r2 | CVE-2026-2100 | HIGH | 0.26.2-r0 |
| p11-kit-trust | 0.25.5-r2 | CVE-2026-2100 | HIGH | 0.26.2-r0 |
| sqlite-libs | 3.51.2-r0 | CVE-2026-11822 | HIGH | 3.53.4-r0 |
| sqlite-libs | 3.51.2-r0 | CVE-2026-11824 | HIGH | 3.53.4-r0 |
| zlib | 1.3.1-r2 | CVE-2026-22184 | HIGH | 1.3.2-r0 |
| at.yawk.lz4:lz4-java | 1.10.1 | CVE-2026-106451 | HIGH | 1.11.4 |
| com.fasterxml.jackson.core:jackson-core | 2.16.2 | CVE-2026-68494 | HIGH | 2.18.8, 2.21.4 |
| com.fasterxml.jackson.core:jackson-core | 2.16.2 | CVE-2026-89425 | HIGH | 2.21.7, 2.22.3, 2.18.11 |
| com.fasterxml.jackson.core:jackson-databind | 2.16.2 | CVE-2026-54512 | HIGH | 2.18.8, 3.1.4, 2.21.4 |
| com.fasterxml.jackson.core:jackson-databind | 2.16.2 | CVE-2026-54513 | HIGH | 2.18.8, 2.21.4, 3.1.4 |
| com.fasterxml.jackson.core:jackson-databind | 2.16.2 | CVE-2026-68497 | HIGH | 2.18.10, 2.21.6, 2.22.2 |
| com.fasterxml.jackson.core:jackson-databind | 2.16.2 | CVE-2026-91776 | HIGH | 2.18.11, 2.21.7, 2.22.3 |
| com.fasterxml.jackson.core:jackson-databind | 2.16.2 | CVE-2026-91777 | HIGH | 2.21.7, 2.18.11, 2.22.3 |
| io.netty:netty-codec | 4.1.125.Final | CVE-2026-42583 | HIGH | 4.1.133.Final |
| io.netty:netty-codec | 4.1.125.Final | CVE-2026-59901 | HIGH | 4.1.136.Final |
| io.netty:netty-handler | 4.1.125.Final | CVE-2026-75595 | CRITICAL | 4.2.17.Final, 4.1.137.Final |
| io.netty:netty-handler | 4.1.125.Final | CVE-2026-44249 | HIGH | 4.2.15.Final, 4.1.135.Final |
| io.netty:netty-handler | 4.1.125.Final | CVE-2026-45416 | HIGH | 4.2.15.Final, 4.1.135.Final |
| io.netty:netty-handler | 4.1.125.Final | CVE-2026-50010 | HIGH | 4.2.15.Final, 4.1.135.Final |
| org.apache.zookeeper:zookeeper | 3.8.4 | CVE-2026-24281 | HIGH | 3.8.6, 3.9.5 |
| org.apache.zookeeper:zookeeper | 3.8.4 | CVE-2026-24308 | HIGH | 3.9.5, 3.8.6 |
| org.codehaus.plexus:plexus-utils | 3.5.1 | CVE-2025-67030 | HIGH | 4.0.3, 3.6.1 |
| org.eclipse.jetty:jetty-http | 9.4.57.v20241219 | CVE-2026-2332 | HIGH | 12.1.7, 12.0.33, 11.0.29, 10.0.28, 9.4.60 |
| org.eclipse.jetty:jetty-security | 9.4.57.v20241219 | CVE-2026-10050 | HIGH | 9.4.63, 10.0.31, 11.0.31, 12.0.36, 12.1.10 |
| org.jline:jline-builtins | 3.25.1 | CVE-2026-77422 | HIGH | 4.3.1, 3.30.15 |
| org.jline:jline-remote-telnet | 3.25.1 | CVE-2026-56740 | HIGH | 4.2.1, 4.0.16, 3.30.14 |
| org.jline:jline-remote-telnet | 3.25.1 | CVE-2026-56741 | HIGH | 4.2.1, 4.0.16, 3.30.14 |
