# Verification record

## Continuation verification, 2026-10-06 through 2026-10-08

All five existing Git repositories and their uncommitted changes were preserved. Current results and the complete commands are recorded in [FINAL-REPORT.md](FINAL-REPORT.md); ignored logs and machine-readable artifacts remain on this workstation.

- Java 21 `mvn -B verify`: Policy 49, Billing 25, Customer 25 and Notification 52 tests passed before the final image-security patch round. Notification regenerated protobuf/gRPC and checked the separate management port and Prometheus output.
- React lint, 12 unit tests, production build and fixture browser checks passed; npm audit reported zero vulnerabilities.
- On October 7, `npm.cmd run test:gateway` passed security/cache/routing checks and 14 rejected routes. `npm.cmd run test:stack` passed against all four real services, including customer/preferences, policy linking, S3 document upload/download, sandbox payment, Kafka notification fan-out/history and mobile layout. Desktop/mobile screenshots were inspected. Artifacts: UI `.browser-artifacts/stack-muyrpsuo/`.
- The rebuilt Compose workflow smoke passed with policy 4, customer 3, payment 3 and ten SENT notifications. `test-recovery.ps1` then stopped Notification, queued a new event, restarted it, and verified two recovered deliveries, ten preserved baseline records and no duplicate event/customer/channel identities.
- `test-mcp.ps1` passed live authenticated MCP initialize/list/call for all four read-only tools, rejected unauthenticated/browser requests and a nonexistent mutation, and restored the default disabled configuration. On October 8, all four readiness endpoints returned UP, all four Prometheus endpoints exposed JVM metrics, and the disabled MCP endpoint returned 404.
- Kubernetes renderer: five tests passed. Kubeconform: 33 resources valid, none invalid/error/skipped. Terraform formatting and validation passed. AWS identity and regional capability checks were read-only; no cloud resources were provisioned.

At this historical checkpoint, image-security remediation was still in progress. The completed October 9 handoff, subsequent scan results, remaining Kafka findings, and verification against the patched images are recorded in [FINAL-REPORT.md](FINAL-REPORT.md). The earlier functional results do not certify the original images for release.

## Historical Notification build and recovery

Java 21 `mvn clean verify` regenerated protobuf messages and gRPC stubs and passed the complete suite. The latest subsequent `mvn verify` on 2026-09-30 passed **52 tests, zero failures, zero errors, zero skips** and packaged the application JAR.

The checks cover generated package/constructor compatibility; gRPC authentication, deadlines, overload, cancellation, and legacy null identities; PostgreSQL migrations and concurrent uniqueness; atomic recipient fan-out rollback; competing delivery workers; provider success followed by database rollback; database-clock retry scheduling; bounded provider retries; GraphQL failures and malformed preferences; real Kafka poison-event DLT publication and later-record progress; retained flat document compatibility; HTTP history, masking, terminal retry, and aggregate health in local provider mode.

The original gRPC compilation issue was an ambiguous `Channel` import. Generated messages belong to `com.policypulse.notification.grpc.v1`; the protobuf plugin registers both generated source directories. Regeneration also supplies the newly added optional identity accessors. No generated Java was replaced with handwritten substitutes and no `.idea` files were changed.

## Historical complete application smoke

On 2026-10-01 the Docker Compose smoke exited **0** against all four running Java services, React's container, four PostgreSQL databases, Kafka, Redis, and local S3. Evidence is generated in the ignored `deploy/local/results/smoke-result.json`.

The run created policy 2, customer 1, and payment 1 and observed 10 SENT notifications. It verified:

- Policy lifecycle and document events through Kafka to Notification.
- Document upload and exact S3 download round trip.
- Customer GraphQL recipient/preferences lookup and REST Policy validation.
- Billing idempotent payment creation and sandbox payment processing through its outbox.
- Email/SMS channel fan-out with unique event/customer/channel identities.

Notification provider mode was `local` and Billing gateway was `sandbox`; this verifies application behavior without sending real messages or charging a card. The smoke leaves uniquely named sample records for UI inspection.

## External verification boundary

The browser, recovery, deployment validation and optional read-only AI/MCP phases listed as remaining in the original checkpoint have now been implemented and exercised locally. ChatClient uses a real HTTP adapter fixture; an actual installed model remains an external deployment input.

AWS resources have not been provisioned, no images have been pushed to an external registry, and live Stripe/email/SMS/model credentials have not been used. Cloud rollout and live-provider validation require the deployment inputs documented with those artifacts.
