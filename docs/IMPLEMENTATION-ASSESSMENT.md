# Policy Pulse implementation assessment

Inspected all five repositories before changing any application files on 2026-09-29.

| Repository | Starting implementation | Work required |
| --- | --- | --- |
| Policy API | Java 21 / Boot 3.4.2; REST CRUD, JPA, optimistic locking, Flyway, S3, flat document Kafka events | Reliable event publication and compatible lifecycle events; configuration and cross-service validation |
| Billing | Java 21 / Boot 4.1.1; Stripe and sandbox gateways, webhook idempotency, reconciliation, Redis lock, PostgreSQL outbox | Failure-event publication, poison-row handling, Kafka configuration and regression checks |
| Customer | Java 21 / Boot 4.1.1; GraphQL CRUD, preferences, relationships, batch mapping | Multi-customer policy lookup cardinality fix, API-based Policy validation, configuration and regression checks |
| Notification | Java 21 / Boot 4.1.1; entity, V1/V2 migrations, WebClient prototype, insert-on-conflict repository, email prototype | Consumer delegation, validation, delivery/retry lifecycle, DLT, history, gRPC, reliability tests |
| UI | React / TypeScript / Vite; policy CRUD and documents | Configurable clients, operational customer/billing/notification screens, live dashboard, build checks |

Customer's Git root is nested at `policy-pulse-customer-service/policy-pulse-customer-service`. Existing user modifications there, in Notification, and in UI are preserved. Each repository retains its own Git history and database. No files in `.idea` or unrelated projects are part of this work.

The original request ends mid-sentence in section 10. Orchestration and any further detailed requirements await clarification; existing stated architecture remains authoritative. AI/MCP is deferred until ordinary application workflows have been validated.

## Observed event contracts

Billing publishes to `payment-events` via `billing.kafka.payment-topic`. Its version 1 envelope contains `eventId`, `aggregateType=PAYMENT`, `aggregateId`, `eventType`, `eventVersion`, `occurredAt`, and `payload`. Supported starting event types are `payment.created`, `payment.paid`, and `payment.failed`; payload contains `paymentId`, `policyId`, and `status`.

Policy publishes to `policy-document-uploaded`. Its starting flat `DOCUMENT_UPLOADED` event contains `policyId`, `policyNumber`, `documentKey`, and `uploadedAt`. Compatibility must account for these records already retained in Kafka.

Notification's starting consumer only logs, its billing-topic placeholder is missing from configuration, and its event service uses `saveAll` instead of the existing concurrency-safe insert. The database already has a uniqueness constraint on `(source_event_id, customer_id, channel)` in V2; preserve both existing migrations.

## Verification environment

The shell defaults to Java 11; use the installed Java 21 explicitly for all backend builds. Docker Engine is available with the required host permission. External dependency resolution requires network permission. Do not interpret existing `target` reports as verification of new changes.
