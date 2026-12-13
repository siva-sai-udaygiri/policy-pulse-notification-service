# Policy Pulse — Notification Service

Policy Pulse Notification Service is a Java and Spring Boot microservice responsible for event-driven notification processing, customer preference resolution, email and SMS delivery, notification history, retry scheduling, and failure recovery.

The service consumes Kafka events from Billing Service and Policy Service, retrieves customer information through GraphQL, and exposes REST and internal gRPC interfaces.

It demonstrates distributed systems engineering through event deduplication, concurrent processing, provider idempotency, exponential backoff, dead-letter topics, transactional consistency, and secure inter-service communication.

## Technology Stack

| Category | Technology |
|---|---|
| Programming Language | Java 21 |
| Backend Framework | Spring Boot |
| REST APIs | Spring Web |
| Database | PostgreSQL |
| ORM | Spring Data JPA, Hibernate |
| Database Migration | Flyway |
| Event Streaming | Apache Kafka |
| HTTP Client | Spring WebClient |
| Customer Integration | GraphQL |
| Remote Procedure Calls | gRPC, Protocol Buffers |
| Authentication | Keycloak, OAuth2, JWT |
| Authorization | Spring Security, RBAC |
| Service Authentication | OAuth2 Client Credentials |
| Concurrency Control | PostgreSQL Row Locking |
| Notification Channels | Email, SMS |
| Delivery Providers | HTTP Gateway, SMTP, Local Simulation |
| Monitoring | Spring Boot Actuator, Prometheus |
| Testing | PostgreSQL Integration Tests, Embedded Kafka |
| Containerization | Docker |
| Deployment Documentation | AWS, Kubernetes |
| Build Tool | Maven |

## Overall Microservices Architecture

```mermaid
flowchart TD
    U[User] --> UI[React TypeScript UI]
    UI --> G[Vite Proxy / Nginx]

    G -->|REST| P[Policy Service]
    G -->|GraphQL| C[Customer Service]
    G -->|REST| B[Billing Service]
    G -->|REST| N[Notification Service]

    P --> PDB[(Policy Database)]
    C --> CDB[(Customer Database)]
    B --> BDB[(Billing Database)]
    N --> NDB[(Notification Database)]

    P --> S3[Amazon S3]
    B -->|Payment Requests| S[Stripe]
    S -->|Webhooks| B
    B --> R[(Redis)]

    P -->|Policy and Document Events| K[Apache Kafka]
    B -->|Payment Events| K
    K -->|Consume Events| N

    N -->|GraphQL / WebClient| C
    GC[Internal gRPC Client] -->|gRPC| N

    N --> E[Email Provider]
    N --> SMS[SMS Gateway]
```

Each microservice owns its database and business responsibilities.

Notification Service resolves customer recipients exclusively through Customer Service's GraphQL API. It never directly accesses Customer Service repositories or database tables.

Kafka remains the primary asynchronous communication mechanism. gRPC provides a separate internal notification interface rather than replacing Kafka.

## Notification Service Internal Architecture

```mermaid
flowchart TD
    K[Apache Kafka] --> Consumer[Kafka Consumer]
    Consumer --> V[Event Validation and Normalization]

    V -->|Invalid Event| DLT[Dead Letter Topic]
    V -->|Valid Event| Resolver[Customer Recipient Resolution]

    Resolver -->|GraphQL / WebClient| C[Customer Service]
    Resolver --> Q[Notification Queue Service]
    Q --> DB[(PostgreSQL)]

    GRPC[Internal gRPC Client] --> GS[gRPC Service]
    GS --> Q

    W[Delivery Worker] -->|FOR UPDATE SKIP LOCKED| DB
    W --> Provider[Notification Provider]

    Provider --> Local[Local Simulation]
    Provider --> HTTP[HTTP Gateway]
    Provider --> SMTP[SMTP Email]
    Provider --> Disabled[Disabled Mode]

    W --> Result{Delivery Result}
    Result -->|Success| Sent[SENT]
    Result -->|Failure| Failed[FAILED]

    Sent --> DB
    Failed --> DB

    UI[React UI] --> REST[REST Controller]
    REST --> DB
```

Notification acceptance and notification delivery are separate operations. Events are first validated and durably queued in PostgreSQL, then processed by independent delivery workers.

## Core Features

### Event-Driven Notification Processing

- Consume payment lifecycle events from Billing Service.
- Consume policy and document events from Policy Service.
- Validate incoming Kafka event contracts.
- Support versioned event schemas.
- Maintain compatibility with retained legacy document events.
- Resolve recipients through Customer Service.
- Generate notification work according to customer preferences.
- Persist notification records transactionally.

### Notification Delivery

- Support email and SMS notification channels.
- Process notifications through independent delivery workers.
- Track delivery status, retry counts, and provider receipts.
- Support configurable notification providers.
- Schedule retries for transient failures.
- Prevent concurrent workers from claiming the same notification row.
- Support manual retry of terminal failures.

### Customer Preference Management

Customer information is retrieved through GraphQL using WebClient.

Notification generation respects:

- Email notification consent.
- SMS notification consent.
- Available customer contact information.
- Customer-to-policy relationships.

Missing preferences are treated as no consent. Missing contact information skips only the affected notification channel.

An event with no eligible recipients is treated as a successful no-op.

### Notification History

- Retrieve notification history.
- Filter by customer ID and delivery status.
- Support pagination.
- Use stable newest-first ordering.
- Mask notification destinations.
- Omit sensitive message bodies from history responses.

## Kafka Event Contracts

Notification Service consumes version 1 events from the following configured topics.

| Source | Default Topic | Supported Event Types |
|---|---|---|
| Billing Service | `payment-events` | `payment.created`, `payment.paid`, `payment.failed` |
| Policy Service | `policy-document-uploaded` | `DOCUMENT_UPLOADED`, `policy.created`, `policy.updated`, `policy.deleted` |

### Event Envelope

```json
{
  "eventId": "550e8400-e29b-41d4-a716-446655440000",
  "eventType": "payment.paid",
  "eventVersion": 1,
  "aggregateType": "PAYMENT",
  "aggregateId": 10,
  "occurredAt": "2026-12-01T10:30:00Z",
  "payload": {
    "paymentId": 10,
    "policyId": 1,
    "status": "PAID"
  }
}
```

### Event Validation

| Field | Requirement |
|---|---|
| `eventId` | Valid UUID |
| `eventType` | Supported event type |
| `eventVersion` | Integer value of 1 |
| `aggregateType` | PAYMENT or POLICY |
| `aggregateId` | Aggregate identifier |
| `payload.policyId` | Positive JSON integer |

Additional fields such as `occurredAt` are permitted.

Unknown event types, unsupported future versions, missing identifiers, and invalid JSON are routed to dead-letter topics rather than interpreted using assumptions.

## Legacy Event Compatibility

Retained flat document-upload events are normalized into the supported event model.

A deterministic UUID is derived from:

- Policy ID.
- Document key.
- Upload timestamp.

This preserves stable event identity when historical events are replayed.

New Policy Service events carry durable outbox event IDs.

## Event-Driven Notification Workflow

```mermaid
sequenceDiagram
    participant B as Billing Service
    participant K as Kafka
    participant N as Notification Consumer
    participant C as Customer Service
    participant DB as PostgreSQL
    participant W as Delivery Worker
    participant P as Notification Provider

    B->>K: Publish payment event
    K->>N: Deliver event
    N->>N: Validate event contract
    N->>C: Resolve recipients through GraphQL
    C-->>N: Return contacts and preferences
    N->>DB: Persist eligible notification records
    DB-->>N: Transaction committed
    N-->>K: Acknowledge event

    W->>DB: Lock one due notification
    W->>P: Send with provider idempotency key
    P-->>W: Return delivery outcome
    W->>DB: Persist outcome and receipt
```

Recipient fan-out commits within one database transaction.

Kafka acknowledges the event only after that transaction returns successfully.

## Event Idempotency and Deduplication

Kafka and database processing deliberately use at-least-once delivery semantics.

The service prevents duplicate notification rows using the following unique database key:

```sql
(source_event_id, customer_id, channel)
```

Concurrent inserts are handled using PostgreSQL:

```sql
ON CONFLICT DO NOTHING
```

This prevents multiple notification records from being created for the same source event, customer, and channel.

For example, if Kafka delivers a payment event twice, the unique database constraint protects against creating duplicate email or SMS notification rows.

### Deduplication Design

- Event identity is preserved across replays.
- Duplicate detection is enforced at the database level.
- Concurrent consumers cannot create duplicate notification rows.
- Replayed events preserve the original queued content.
- Kafka offsets are acknowledged after successful database persistence.

Database deduplication does not by itself guarantee exactly-once external notification delivery.

## Concurrent Notification Processing

The delivery worker claims one due notification row using:

```sql
FOR UPDATE SKIP LOCKED
```

```mermaid
flowchart TD
    DB[(Pending Notification Rows)] --> W1[Worker Instance 1]
    DB --> W2[Worker Instance 2]
    DB --> W3[Worker Instance 3]

    W1 --> R1[Lock Available Row A]
    W2 --> R2[Skip Locked Row A / Claim Row B]
    W3 --> R3[Claim Another Available Row]

    R1 --> P[Notification Provider]
    R2 --> P
    R3 --> P
```

This allows multiple worker instances to process separate notification records concurrently without claiming the same locked row.

Each worker makes one bounded provider call and commits the resulting delivery state.

Blocking JPA operations execute on worker threads rather than Netty event-loop threads.

## Notification Lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING: Queue Notification
    PENDING --> SENT: Successful Delivery
    PENDING --> FAILED: Failed Delivery
    FAILED --> PENDING: Scheduled or Manual Retry
    SENT --> [*]
```

| Status | Description |
|---|---|
| PENDING | Notification is queued for delivery |
| SENT | Provider reports successful delivery |
| FAILED | A delivery attempt has failed |

FAILED notifications may remain eligible for scheduled retry or become terminal failures, depending on the failure classification and retry budget.

Successful delivery records `sentAt` and the provider receipt.

## Retry Mechanism and Exponential Backoff

Failed delivery attempts increment `retryCount`.

Transient failures receive exponential backoff.

| Configuration | Default |
|---|---|
| Initial retry delay | 10 seconds |
| Maximum retry delay | 15 minutes |
| Total delivery attempts | 5 |

```mermaid
flowchart TD
    A[Delivery Attempt] --> B{Successful?}
    B -->|Yes| S[Mark SENT]
    B -->|No| C{Transient Failure?}

    C -->|No| F[Terminal FAILED]
    C -->|Yes| D{Attempts Remaining?}

    D -->|Yes| E[Calculate Exponential Backoff]
    E --> N[Set Next Attempt Time]
    N --> W[Wait for Delivery Worker]
    W --> A

    D -->|No| F
    F --> M[Optional Manual Retry]
```

Permanent failures and exhausted retries have no `nextAttemptAt`.

Terminal failures can be manually retried through the REST API.

Changing application configuration does not automatically requeue terminal failures.

## Notification Provider Architecture

Provider modes are explicitly configured to prevent accidental external notification delivery.

| Provider Mode | Behavior |
|---|---|
| `disabled` | Default mode; fails terminally without sending |
| `local` | Simulates delivery without sending real email or SMS |
| `http` | Sends through a configured HTTP notification gateway |
| `smtp` | Sends email through SMTP; SMS is disabled |

### Disabled Provider

The default provider mode is `disabled`.

It does not pretend to deliver notifications successfully.

### Local Provider

The local provider safely simulates notification delivery.

Provider receipts begin with:

```text
local:
```

No real email or SMS messages leave the application.

### HTTP Gateway Provider

The HTTP provider uses Spring WebClient and supports:

- Email and SMS delivery.
- Bearer-token authentication.
- Configurable request timeout.
- Stable provider idempotency keys.
- Transient and permanent failure classification.

Each delivery includes:

```http
Idempotency-Key: <stable-notification-key>
```

The external gateway must persist the key and return a provider receipt for both initial delivery and replayed requests.

Example response:

```json
{
  "providerMessageId": "provider-message-123"
}
```

### HTTP Failure Classification

| HTTP Response | Classification |
|---|---|
| 2xx | Successful delivery response |
| 408 | Transient failure |
| 429 | Transient failure |
| 5xx | Transient failure |
| Other non-2xx responses | Permanent failure |

### SMTP Provider

The SMTP provider uses configured SMTP credentials to deliver email.

SMS delivery is disabled in SMTP mode.

SMTP does not provide an exactly-once delivery guarantee. If SMTP accepts a message but the application crashes before committing the database update, another attempt may deliver a duplicate email.

Use an idempotent HTTP gateway when this behavior is unacceptable.

## Provider Idempotency and Distributed Consistency

PostgreSQL and an independent notification provider cannot participate in a single local atomic transaction.

A provider can successfully accept a notification while the subsequent database commit fails.

```mermaid
sequenceDiagram
    participant W as Delivery Worker
    participant P as HTTP Provider
    participant DB as PostgreSQL

    W->>P: Send notification with stable key
    P-->>W: Delivery accepted
    W->>DB: Persist SENT status
    DB-->>W: Commit failure

    Note over W,P: Notification becomes eligible for retry

    W->>P: Retry with the same key
    P-->>W: Return existing delivery receipt
    W->>DB: Persist SENT status
```

Stable provider idempotency keys address this failure window when the external provider correctly honors them.

Providers that ignore idempotency keys retain at-least-once delivery behavior.

## Kafka Error Handling and Dead Letter Topics

Kafka processing distinguishes between transient integration failures and invalid event contracts.

| Failure | Recovery Behavior |
|---|---|
| Customer Service unavailable | Retry |
| GraphQL timeout | Retry |
| GraphQL errors | Retry |
| Invalid JSON | Dead-letter |
| Unsupported event type | Dead-letter |
| Unsupported event version | Dead-letter |
| Missing required identifiers | Dead-letter |

Customer Service outages, timeouts, and GraphQL errors receive four Kafka retries with exponential backoff.

Invalid or unsupported contracts are routed directly to the appropriate dead-letter topic.

### Dead Letter Topics

```text
payment-events.DLT
policy-document-uploaded.DLT
```

Create the required DLT topics before starting the service when Kafka topic auto-creation is disabled.

```mermaid
flowchart TD
    A[Kafka Event] --> B[Consumer Processing]
    B --> C{Processing Successful?}

    C -->|Yes| ACK[Commit Source Offset]
    C -->|No| D{Retryable Failure?}

    D -->|Yes| R[Exponential Backoff Retry]
    R --> E{Retries Exhausted?}
    E -->|No| B
    E -->|Yes| DLT[Publish to Dead Letter Topic]

    D -->|No| DLT

    DLT --> F{DLT Publication Successful?}
    F -->|Yes| ACK
    F -->|No| G[Leave Source Message Recoverable]
```

The recoverer waits for successful DLT publication before committing the original source offset.

If the DLT is unavailable, the original Kafka message remains recoverable.

Dead-letter records include:

- Original source topic.
- Original partition.
- Original offset.
- Error information in headers.

Logs contain operational metadata without notification message bodies or destinations.

## Dead Letter Recovery

Automatic DLT replay is intentionally disabled.

The controlled recovery process is:

1. Investigate the original processing failure.
2. Resolve the underlying issue.
3. Review the original event.
4. Republish the original event bytes.
5. Preserve the original event ID.

Preserving event identity allows the existing deduplication mechanism to prevent duplicate notification records.

## REST API Endpoints

Default base URL:

```text
http://localhost:8083
```

| HTTP Method | Endpoint | Description |
|---|---|---|
| GET | `/api/notifications` | Retrieve notification history |
| GET | `/api/notifications/{id}` | Retrieve notification details |
| POST | `/api/notifications/{id}/retry` | Retry a terminally failed notification |
| GET | `/actuator/health` | Application health |
| GET | `/actuator/health/liveness` | Liveness probe |
| GET | `/actuator/health/readiness` | Readiness probe |

### Retrieve Notification History

```http
GET /api/notifications?customerId=101&status=FAILED&page=0&size=20
Authorization: Bearer <access-token>
```

History uses a stable newest-first sort and supports a maximum page size of 100.

### Retrieve a Notification

```http
GET /api/notifications/63
Authorization: Bearer <access-token>
```

### Retry a Failed Notification

```http
POST /api/notifications/63/retry
Authorization: Bearer <access-token>
```

Manual retry is permitted only for terminal FAILED notifications.

Invalid retry requests return HTTP 409 Conflict.

## Internal gRPC Integration

Notification Service exposes an internal gRPC interface for strongly typed notification operations.

| RPC Operation | Responsibility |
|---|---|
| `SendNotification` | Durably accept and queue a notification |
| `GetNotificationStatus` | Retrieve notification processing status |

The gRPC interface uses Protocol Buffers and generated client/server contracts.

```mermaid
sequenceDiagram
    participant C as Internal gRPC Client
    participant G as Notification gRPC Server
    participant DB as PostgreSQL
    participant W as Delivery Worker

    C->>G: SendNotification
    G->>DB: Durably queue notification
    G-->>C: Acceptance response

    W->>DB: Claim queued notification
    W->>W: Process delivery
    W->>DB: Persist delivery status

    C->>G: GetNotificationStatus
    G->>DB: Retrieve status
    G-->>C: Notification status
```

### gRPC Design

- Strongly typed request and response contracts.
- Generated clients and server interfaces.
- Durable notification acceptance.
- Required request deadlines.
- Internal token authentication.
- TLS configuration for deployment.
- Defined error semantics.

A successful `SendNotification` response indicates durable acceptance, not necessarily completed external delivery.

gRPC does not replace Kafka and is not used directly by the React browser application.

See the [gRPC contract and configuration guide](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/docs/grpc.md).

## Customer Service Integration

Notification Service resolves customer information through GraphQL using Spring WebClient.

```mermaid
flowchart LR
    N[Notification Service] -->|OAuth2 Client Credentials| KC[Keycloak]
    KC -->|Access Token| N

    N -->|Authenticated GraphQL Request| C[Customer Service]
    C --> DB[(Customer Database)]
    C -->|Contacts and Preferences| N

    N --> NDB[(Notification Database)]
```

This architecture preserves microservice boundaries and prevents direct cross-service database access.

Customer-to-policy associations, contact information, and notification preferences remain under Customer Service ownership.

## Security Architecture

The Notification Service HTTP API uses Spring Security and OAuth2 JWT authentication.

```mermaid
flowchart TD
    U[Staff User] --> UI[React Application]
    UI <-->|Authentication / PKCE| KC[Keycloak]
    UI -->|Bearer JWT| API[Notification REST APIs]
    API --> SS[Spring Security]
    SS --> RBAC[Operation Authorization]

    N[Notification Service] -->|Client Credentials| KC
    KC -->|Machine Access Token| N
    N -->|Authenticated GraphQL Request| C[Customer Service]

    GC[Internal gRPC Client] -->|Internal Authentication| GRPC[gRPC Server]
```

### Security Features

- OAuth2 resource-server authentication.
- JWT validation.
- Role-based operation authorization.
- OAuth2 client credentials for customer recipient lookup.
- Separate internal gRPC authentication boundary.
- Configurable OpenID Connect integration.
- Exact allowed CORS origins.
- Restricted Prometheus metrics access.
- Masked notification destinations.
- Sensitive message-body omission.

### Authorization Rules

| Operation | Authorized Roles |
|---|---|
| Read notification history | Configured staff roles |
| Retrieve notification status | Configured staff roles |
| Retry terminal failures | ADMIN, SUPPORT |
| Prometheus metrics | ADMIN or dedicated monitoring machine role |

Service and management ports should remain on private networks.

The React frontend communicates through HTTP rather than directly invoking internal gRPC operations.

## Application Configuration

All sensitive credentials are supplied through environment variables or externalized Spring configuration.

### Database and Kafka

| Environment Variable | Purpose |
|---|---|
| `DB_URL` | PostgreSQL connection URL |
| `DB_USERNAME` | Database username |
| `DB_PASSWORD` | Database password |
| `KAFKA_BOOTSTRAP_SERVERS` | Kafka broker addresses |
| `CUSTOMER_GRAPHQL_URL` | Customer Service GraphQL endpoint |

Standard Spring Kafka SSL and SASL settings are preserved by the custom Kafka factories.

### Notification Providers

| Environment Variable | Purpose |
|---|---|
| `NOTIFICATION_PROVIDER_MODE` | Select disabled, local, HTTP, or SMTP mode |
| `NOTIFICATION_PROVIDER_URL` | HTTP notification gateway URL |
| `NOTIFICATION_PROVIDER_TOKEN` | Gateway authentication token |
| `NOTIFICATION_PROVIDER_TIMEOUT` | Maximum provider request duration |
| `NOTIFICATION_MAX_ATTEMPTS` | Maximum notification delivery attempts |

### Authentication and Authorization

| Environment Variable | Purpose |
|---|---|
| `OIDC_ISSUER` | OpenID Connect issuer |
| `OIDC_JWK_SET_URI` | JWT verification key-set URL |
| `OIDC_TOKEN_URI` | OAuth2 token endpoint |
| `CORS_ALLOWED_ORIGINS` | Exact permitted frontend origins |
| `NOTIFICATION_CLIENT_SECRET` | Private OAuth2 client secret for customer lookup |

Never commit actual passwords, notification-provider tokens, or OAuth2 client secrets.

## Database Migration Management

Flyway manages Notification Service database schema evolution.

Existing V1 and V2 migrations are validated, and V3 is applied without modifying previously applied migration checksums.

This preserves migration history and supports controlled database schema upgrades.

## Getting Started

### Prerequisites

- Java 21
- Maven
- PostgreSQL
- Apache Kafka
- Docker
- Running Customer Service
- Configured authentication infrastructure
- Notification provider configuration when external delivery is required

### Clone the Repository

```bash
git clone https://github.com/siva-sai-udaygiri/policy-pulse-notification-service.git

cd policy-pulse-notification-service
```

### Configure Environment Variables

Refer to `.env.example` for the required configuration values.

Set the variables in your shell or through your deployment environment.

The `.env.example` file documents the expected configuration. Spring Boot does not automatically load dotenv files.

### Run the Application

```bash
mvn spring-boot:run
```

Default HTTP port:

```text
8083
```

## Testing and Verification

Run the complete Maven verification lifecycle:

```bash
mvn verify
```

Tests require Java 21 and Docker for PostgreSQL integration testing. An embedded Kafka broker is started for Kafka-related tests.

### Automated Test Coverage

| Test Scenario | Purpose |
|---|---|
| Notification delivery failures | Verify transient and permanent failure behavior |
| Provider idempotency keys | Verify stable delivery identity |
| Malformed GraphQL responses | Validate integration error handling |
| Concurrent database duplicates | Verify notification deduplication |
| Transaction rollback | Verify database consistency |
| Kafka dead letters | Verify failed-event recovery behavior |
| Legacy event compatibility | Verify retained document-event processing |

The verification report separates confirmed local behavior from external deployment requirements.

## Health Checks and Monitoring

Health endpoints support application availability and infrastructure health verification.

| Endpoint | Purpose |
|---|---|
| `/actuator/health` | Aggregate application health |
| `/actuator/health/liveness` | Application liveness |
| `/actuator/health/readiness` | Application readiness |

SMTP health checks execute only when:

```text
NOTIFICATION_PROVIDER_MODE=smtp
```

Local, disabled, and HTTP-gateway provider modes do not depend on an unused SMTP server.

Prometheus metrics are restricted to ADMIN or the dedicated monitoring machine role.

## Local Microservices Environment

The shared local deployment configuration supports cross-service startup and smoke verification.

See:

- [Local Startup and Smoke Test Instructions](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/deploy/local/README.md)
- [Completion and Verification Report](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/docs/FINAL-REPORT.md)
- [AWS and Kubernetes Deployment Guide](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/deploy/README.md)

The deployment guide documents infrastructure requirements and deployment procedures. It does not imply that an external production deployment has already been completed.

## Distributed Systems Engineering Concepts

| Concept | Application |
|---|---|
| Event-Driven Architecture | Asynchronous Kafka consumption |
| At-Least-Once Delivery | Recoverable event processing |
| Event Idempotency | Source event identity preservation |
| Database Deduplication | Unique event/customer/channel constraint |
| Concurrent Insert Handling | PostgreSQL ON CONFLICT DO NOTHING |
| Pessimistic Row Locking | Concurrent delivery worker coordination |
| Exponential Backoff | Transient failure recovery |
| Dead Letter Topics | Invalid and exhausted Kafka event recovery |
| Provider Idempotency | Duplicate external delivery prevention when supported |
| Transactional Consistency | Atomic recipient fan-out |
| Event Versioning | Compatible event contracts |
| Legacy Event Normalization | Deterministic event identity |
| GraphQL | Customer recipient resolution |
| WebClient | HTTP-based service and provider communication |
| gRPC | Internal strongly typed operations |
| OAuth2 Client Credentials | Secure machine-to-machine communication |
| Role-Based Access Control | Notification operation authorization |
| Health Probes | Deployment health verification |
| Controlled Event Replay | Recovery while preserving original event identity |

## Related Microservices

| Component | Responsibility | Repository |
|---|---|---|
| Policy Service | Insurance policy management and S3 document storage | [GitHub](https://github.com/siva-sai-udaygiri/policy-pulse-api) |
| Customer Service | Customer management, GraphQL and preferences | [GitHub](https://github.com/siva-sai-udaygiri/policy-pulse-customer-service) |
| Billing Service | Stripe payments, reconciliation and transactional outbox | [GitHub](https://github.com/siva-sai-udaygiri/policy-pulse-billing-service) |
| Notification Service | Event-driven notifications, gRPC and delivery recovery | [GitHub](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service) |
| React UI | Centralized insurance management frontend | [GitHub](https://github.com/siva-sai-udaygiri/policy-pulse-ui) |

## Additional Documentation

| Document | Description |
|---|---|
| [Final Verification Report](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/docs/FINAL-REPORT.md) | Implementation and verification evidence |
| [Security Guide](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/docs/SECURITY.md) | Platform authentication, Keycloak, React PKCE and endpoint authorization |
| [Security Verification Report](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/docs/SECURITY-VERIFICATION-2026-10-29.md) | Confirmed and outstanding security verification |
| [gRPC Documentation](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/docs/grpc.md) | Protocol contracts, authentication, deadlines and TLS |
| [Local Deployment](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/deploy/local/README.md) | Cross-service startup and smoke tests |
| [AWS/Kubernetes Deployment](https://github.com/siva-sai-udaygiri/policy-pulse-notification-service/blob/master/deploy/README.md) | External infrastructure and deployment instructions |

## Production Readiness Considerations

Additional external deployment verification should cover:

- TLS and private network configuration.
- Production-grade credential management.
- External notification-provider availability.
- Provider idempotency guarantees.
- Kafka and dead-letter topic configuration.
- Monitoring and operational alerting.
- Performance and concurrency under production workloads.
- Dependency and container security.
- Backup and disaster recovery.

Future AI or MCP integrations should be introduced only after ordinary application workflows are validated, using controlled APIs and preserving existing microservice boundaries.

## Project Objective

Policy Pulse Notification Service demonstrates enterprise backend engineering through event-driven microservices, distributed communication, concurrent processing, reliable notification delivery, failure recovery, security, and automated integration testing.

The project is maintained for hands-on software engineering practice and portfolio development.
