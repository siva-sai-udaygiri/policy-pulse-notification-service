# Policy Pulse Notification Service

Java 21, Spring Boot, PostgreSQL/Flyway/JPA, Kafka, WebClient, and internal gRPC. Each service owns its own database. Customer recipients are resolved only through Customer Service's GraphQL API.

## Run and verify

Use Java 21 and run `mvn verify`. Tests require Docker for PostgreSQL and start an embedded Kafka broker. Tests cover delivery failures, provider idempotency keys, malformed GraphQL, concurrent database duplicates, rollback, Kafka dead letters, and legacy event compatibility.

Set the variables in `.env.example` in your shell, create the notification database, and run `mvn spring-boot:run`. A dotenv file is documentation; Spring does not load it automatically. Default HTTP port: 8083. Flyway validates existing V1/V2 and applies V3 without changing their checksums.

See the [completion and verification report](docs/FINAL-REPORT.md), [local startup and smoke instructions](deploy/local/README.md), and [AWS/Kubernetes deployment guide](deploy/README.md). The report distinguishes verified local behavior from external deployment prerequisites.

## Event contracts

| Source | Configured topic | Version 1 event types |
| --- | --- | --- |
| Billing | `payment-events` | `payment.created`, `payment.paid`, `payment.failed` |
| Policy | `policy-document-uploaded` | `DOCUMENT_UPLOADED`, `policy.created`, `policy.updated`, `policy.deleted` |

The envelope contains UUID `eventId`, `aggregateType` (PAYMENT/POLICY), `aggregateId`, `eventType`, integer `eventVersion=1`, and `payload.policyId` as a positive JSON integer. Additional fields such as `occurredAt` are permitted.

Retained flat document records are normalized using a deterministic UUID derived from policy ID, document key, and upload timestamp. New Policy events carry durable outbox IDs. Unknown types, future versions, missing identifiers, or invalid JSON are dead-lettered rather than guessed.

Kafka and database delivery are deliberately at least once. The unique database key `(source_event_id, customer_id, channel)` and PostgreSQL `ON CONFLICT DO NOTHING` prevent duplicate notification rows under concurrent consumers. Recipient fan-out commits in one transaction; Kafka acknowledges only after that transaction returns. Replayed events preserve original queued content. Missing preferences mean no consent; absent contacts skip only that channel. No recipients is a successful no-op.

## Delivery and recovery

Kafka consumers validate and durably queue work. A separate worker locks one due row using `FOR UPDATE SKIP LOCKED`, makes one bounded provider call, and commits SENT or FAILED. Multiple worker replicas cannot claim the same row concurrently. Blocking JPA runs on workers, never on Netty event-loop threads.

Successful delivery records `sentAt` and the provider receipt. Failed attempts increment `retryCount`. Transient failures receive exponential backoff (default 10 seconds, capped at 15 minutes, five total attempts). Permanent failures and exhausted retries have no `nextAttemptAt`. Operators can manually retry terminal failures through REST. Changing configuration does not automatically requeue terminal failures.

Provider modes are explicit:

- `disabled` (default): fails terminally; never pretends to send.
- `local`: safe simulation; receipts start with `local:`. No email/SMS leaves the service.
- `http`: sends EMAIL or SMS to a configured gateway using WebClient, bearer token, timeout, and stable `Idempotency-Key`. The gateway must persist this key and return `{"providerMessageId":"..."}` for both initial delivery and replays. HTTP 408/429/5xx are retried; other non-2xx statuses are permanent.
- `smtp`: uses configured SMTP credentials for email. SMS is disabled. SMTP has no exactly-once guarantee; a crash after SMTP acceptance but before the database commit can produce a duplicate. Use an idempotent gateway when this is unacceptable.

No system can atomically commit PostgreSQL and an independent provider. Stable gateway idempotency keys close the success-before-database-commit crash window when honored by the provider. SMTP and providers that ignore the key retain at-least-once delivery behavior.

Customer outages, timeouts, and GraphQL errors retry through Kafka four times with exponential backoff. Poison contracts go directly to `<source-topic>.DLT`. Create DLT topics before starting the service when broker auto-creation is disabled. The recoverer waits for successful DLT publication before committing the source offset; a DLT outage leaves the source message recoverable. Dead letters include original topic/partition/offset and error headers. Logs include metadata without message bodies or destinations. No automatic DLT replay loop is enabled: fix the cause and re-publish the original bytes with the original event ID.

## HTTP operations

Internal gRPC provides durable `SendNotification` acceptance and `GetNotificationStatus`. See [gRPC contract and configuration](docs/grpc.md) for generated clients, required deadlines, token authentication, TLS, and error semantics. It does not replace Kafka or provide a browser transport.

- `GET /api/notifications?customerId=101&status=FAILED&page=0&size=20`
- `GET /api/notifications/{id}`
- `POST /api/notifications/{id}/retry` (terminal FAILED only; 409 otherwise)
- `GET /actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`

Aggregate mail health probes SMTP only when `NOTIFICATION_PROVIDER_MODE=smtp`; local, HTTP-gateway, and disabled modes do not depend on an unused SMTP server.

History uses a stable newest-first sort and a maximum page size of 100. Destinations are masked and message bodies are omitted. Customer/policy links and payments remain in their owning services.

Notification HTTP uses OAuth2 JWT authentication and operation authorization. Staff roles can read history/status; ADMIN/SUPPORT can retry terminal failures. Existing gRPC authentication remains a separate internal boundary. Keep service and management ports on private networks; React uses HTTP only.

## Configuration

All credentials are supplied through environment variables or Spring configuration. Key settings are `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `KAFKA_BOOTSTRAP_SERVERS`, `CUSTOMER_GRAPHQL_URL`, `NOTIFICATION_PROVIDER_MODE`, `NOTIFICATION_PROVIDER_URL`, `NOTIFICATION_PROVIDER_TOKEN`, `NOTIFICATION_PROVIDER_TIMEOUT`, and `NOTIFICATION_MAX_ATTEMPTS`. Standard Spring Kafka SSL/SASL settings are preserved by the custom factories.

Do not replace Kafka with gRPC, introduce cross-service foreign keys, or let Notification access Customer repositories. AI/MCP belongs after validated ordinary workflows and must use controlled APIs.

The [security guide](docs/SECURITY.md) documents all five projects, Keycloak, React PKCE, machine credentials and endpoint roles. Configure `OIDC_ISSUER`, `OIDC_JWK_SET_URI`, `OIDC_TOKEN_URI`, exact `CORS_ALLOWED_ORIGINS`, and private `NOTIFICATION_CLIENT_SECRET` for recipient lookup. Prometheus requires ADMIN or the dedicated monitoring machine role. See [security verification evidence](docs/SECURITY-VERIFICATION-2026-10-29.md) for confirmed and outstanding checks.
