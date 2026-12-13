# Internal Notification gRPC API

The versioned `policypulse.notification.v1.NotificationService` contract is in `src/main/proto/notification.proto`. Maven generates Java messages and stubs during `generate-sources`. Kafka remains the primary event transport; React calls HTTP APIs.

Use Java 21 and import this directory's `pom.xml` as a Maven project. `mvn generate-sources` creates messages in `target/generated-sources/protobuf/java` and the service stub in `target/generated-sources/protobuf/grpc-java`; the protobuf plugin registers both as source roots. Their Java package is `com.policypulse.notification.grpc.v1`, intentionally separate from the protobuf wire package. Generated Java is build output, not hand-maintained application code. After a clean checkout or IDE cache reset, run generation and reload Maven if the IDE shows unresolved generated imports. The generated `Channel` enum is explicitly imported in tests to avoid collision with `io.grpc.Channel`.

`SendNotification` waits for durable database acceptance and returns the current status, initially `PENDING`. The existing delivery worker sends through the provider later. Retrying a timed-out call must reuse the source event UUID, customer ID, channel, and identical content. The same key with changed content returns `ALREADY_EXISTS`. A deadline timeout can happen after persistence commits; it never means that the send was safely rolled back.

`GetNotificationStatus` returns lifecycle state, attempt count, provider reference, failure reason, and sent time without returning destination/message content. Clients must set a deadline on both calls (for example `stub.withDeadlineAfter(3, TimeUnit.SECONDS)`). The server rejects missing deadlines and deadlines above `notification.grpc.max-call-duration` (default 5 seconds); expired calls return `DEADLINE_EXCEEDED`. Database work already in progress may finish after a client cancels; the shared idempotency constraint makes acceptance retries safe.

Configuration properties:

| Property | Default |
| --- | --- |
| `notification.grpc.enabled` | `true` |
| `notification.grpc.bind-address` | `127.0.0.1` |
| `notification.grpc.port` | `9093` |
| `notification.grpc.auth-token` | empty, loopback development only |
| `notification.grpc.certificate-chain` | empty; PEM certificate file |
| `notification.grpc.private-key` | empty; PEM private key file |
| `notification.grpc.max-call-duration` | `PT5S` |
| `notification.grpc.workers` | `8` |
| `notification.grpc.queue-capacity` | `100` |

Supply credentials from environment/secret mounts. When a token is configured, callers send metadata `authorization: Bearer <token>`. Binding beyond loopback requires both token authentication and TLS; startup rejects incomplete/unsafe configuration. gRPC is an internal privileged interface for trusted service callers, not a public customer endpoint. Keep it behind internal network controls. Worker count, queue capacity, message size (32 KiB), and per-connection concurrent calls are bounded. Spring manages server startup and graceful shutdown.

Errors: `INVALID_ARGUMENT` for invalid commands/deadlines, `NOT_FOUND` for missing status IDs, `ALREADY_EXISTS` for conflicting idempotency keys, `UNAUTHENTICATED` for invalid credentials, `RESOURCE_EXHAUSTED` when the worker queue is full, `UNAVAILABLE` for transient storage errors, and sanitized `INTERNAL` for unexpected failures. Cancelled queued work never calls persistence.

The build follows the [official gRPC Java Maven example](https://github.com/grpc/grpc-java/blob/v1.84.0/examples/pom.xml) and [generated-code reference](https://grpc.io/docs/languages/java/generated-code/). Run `mvn -Dtest=NotificationGrpcServiceTest,NotificationGrpcServerTest test` for in-process RPC/error/deadline/authentication tests and real loopback server lifecycle tests.
