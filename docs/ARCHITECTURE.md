# Service boundaries and communication decisions

Policy Pulse remains five independently versioned repositories and four independently owned databases. The UI is a client, not a gateway to databases.

```mermaid
flowchart LR
  UI[React UI] -->|REST| Policy[Policy API]
  UI -->|GraphQL| Customer[Customer Service]
  UI -->|REST| Billing[Billing Service]
  UI -->|REST history and retry| Notification[Notification Service]
  Customer -->|REST policy validation| Policy
  Policy --> PO[(Policy outbox)]
  Billing --> BO[(Billing outbox)]
  PO --> Kafka
  BO --> Kafka
  Kafka -->|durable event fan-out| Notification
  Notification -->|GraphQL recipients and preferences| Customer
  Internal[Trusted internal callers] -->|gRPC acceptance and status| Notification
  Notification --> Queue[(Notification database)]
  Queue --> Worker[Delivery worker]
  Worker --> Provider[Configured email or SMS provider]
  Policy --> S3[(S3 documents)]
  Operators[Trusted internal MCP clients] -->|Authenticated read-only MCP| Intelligence[Optional Policy intelligence layer]
  Intelligence -->|Fixed REST reads| Policy
  Intelligence -->|Fixed REST reads| Billing
  Intelligence -->|Fixed GraphQL query| Customer
  Intelligence -->|Fixed REST reads| Notification
  Intelligence -->|Explicit redacted snapshot through ChatClient| Model[Optional private Ollama model]
```

## Ownership

| Service | Database ownership | Public application contract |
| --- | --- | --- |
| Policy | Policies, document keys, Policy outbox | REST CRUD and document operations |
| Billing | Payments, webhook receipts, Billing outbox | REST payment operations, verified Stripe webhook |
| Customer | Customers, preferences, customer-policy relationships | GraphQL |
| Notification | Queued notifications and delivery state | REST history/retry; trusted internal gRPC acceptance/status |
| UI | No application database | HTTP clients through same-origin reverse proxy |

The Customer relationship's policy ID is a remote identifier, never a foreign key to the Policy database. Customer verifies it with Policy REST before linking. Policy can change immediately after validation; that ordinary distributed race cannot be removed by introducing a cross-database transaction. UI and service failures are reported explicitly.

## Why each transport exists

Kafka decouples policy/payment commits from recipient lookup and delivery. Both producers write a local transactional outbox; publication can be retried after commit. Notification fan-out is durable before acknowledging Kafka. Provider retries happen independently in the Notification database.

Customer GraphQL lets Notification request only contact information and channel preferences. Timeouts and GraphQL errors fail processing so Kafka can retry and eventually dead-letter the source record. No data access code or ORM entity crosses a service boundary.

Customer-to-Policy REST is synchronous because the caller needs to know whether a link can be accepted. Notification gRPC similarly returns durable acceptance or current status to trusted internal callers; it does not synchronously deliver email/SMS and does not replace Kafka.

WebClient handles outbound HTTP. Blocking JPA remains transactional JPA. Kafka workers, delivery workers, and bounded gRPC workers execute database work; reactive REST wrappers dispatch blocking queries to a bounded worker pool.

## Consistency and recovery

A broker acknowledgment is not a distributed transaction with PostgreSQL. If Kafka accepts a message and the outbox database update fails, the original persisted event ID is published again. Notification's unique event/customer/channel key suppresses duplicate rows.

A provider acknowledgment is not a distributed transaction either. The HTTP gateway adapter passes a stable idempotency key, including a row-ID fallback for legacy records without source identity. The gateway must durably deduplicate that key. SMTP cannot offer this guarantee; its documented behavior is at least once.

Retry scheduling uses the database clock for eligibility, backoff, and manual requeue. Retries have attempt limits. Terminal failures remain queryable. Kafka poison records and unsupported versions go to source-specific DLTs with diagnostic headers; replay is an operator action after fixing the cause.

Missing preferences opt out. A non-null malformed preferences object is an error, not implicit opt-out. Missing destinations skip the affected channel. Customer ACTIVE/INACTIVE status does not override these rules unless a future product requirement explicitly changes eligibility.

## Orchestration decision

Docker Compose coordinates local processes, initialization, and dependencies. Kubernetes coordinates deployed processes. Neither changes domain ownership.

No saga engine or distributed workflow service is introduced without a defined business command that needs coordinated multi-service writes. The supplied section 10 was cut off before identifying such a command. Existing workflows use local transactions, outboxes, synchronous validation, and asynchronous notifications. This avoids inventing compensation rules for payments or policy deletion.

AI/MCP is implemented as an optional final layer in Policy API after validating ordinary workflows. Four read-only tools use fixed REST/GraphQL routes and bounded positive IDs. Dedicated bearer authentication, rejection of browser origins, response redaction, response-size/time limits and explicit disabled-by-default feature flags control access. No tool accepts a URL/query or accesses another service's database, publishes business events, charges payments, uploads documents, or changes notification state.

The optional Spring AI `ChatClient` receives one explicitly requested redacted snapshot and has no tool callbacks or conversation memory. It can explain the snapshot but cannot select additional records or perform actions. MCP itself needs no model. Internal operator-wide read access is intentional; end-user/tenant authorization must be designed separately before broadening exposure. See [the Policy AI/MCP guide](../../policy-pulse-api/docs/AI-MCP.md).
