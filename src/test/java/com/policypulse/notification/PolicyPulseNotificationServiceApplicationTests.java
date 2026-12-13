package com.policypulse.notification;

import com.policypulse.notification.domain.*;
import com.policypulse.notification.security.TestIdentity;
import com.policypulse.notification.messaging.event.EventEnvelope;
import com.policypulse.notification.repository.NotificationRepository;
import com.policypulse.notification.service.*;
import com.sun.net.httpserver.HttpServer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "notification.delivery.enabled=false", "notification.provider.mode=local",
        "notification.grpc.enabled=false", "spring.kafka.listener.auto-startup=true"
})
@EmbeddedKafka(partitions = 1, topics = {"payment-events", "payment-events.DLT",
        "policy-document-uploaded", "policy-document-uploaded.DLT"},
        bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PolicyPulseNotificationServiceApplicationTests {
    @Container static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");
    static final TestIdentity identity = new TestIdentity();
    static final String serviceSecret = UUID.randomUUID().toString();
    static final String serviceToken = UUID.randomUUID().toString();
    static final AtomicInteger tokenRequests = new AtomicInteger();
    static final AtomicBoolean customerUnavailable = new AtomicBoolean();
    static final AtomicInteger failedLookups = new AtomicInteger();
    static final HttpServer customerServer = customerServer();

    static HttpServer customerServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/token", exchange -> {
                String expected = "Basic " + Base64.getEncoder().encodeToString(
                        ("policy-pulse-notification:" + serviceSecret).getBytes(StandardCharsets.UTF_8));
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                if (!expected.equals(exchange.getRequestHeaders().getFirst("Authorization"))
                        || !body.contains("grant_type=client_credentials")) {
                    exchange.sendResponseHeaders(401, -1); exchange.close(); return;
                }
                tokenRequests.incrementAndGet();
                byte[] response = ("{\"access_token\":\"" + serviceToken
                        + "\",\"token_type\":\"Bearer\",\"expires_in\":300}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response); exchange.close();
            });
            server.createContext("/graphql", exchange -> {
                if (!("Bearer " + serviceToken).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(401, -1); exchange.close(); return;
                }
                exchange.getRequestBody().readAllBytes();
                if (customerUnavailable.get()) failedLookups.incrementAndGet();
                String response = customerUnavailable.get() ? "{\"errors\":[{\"message\":\"unavailable\"}]}" : """
                    {"data":{"customersByPolicyId":[
                      {"id":"101","email":"one@example.test","phoneNumber":"+15550000001",
                       "preferences":{"emailNotifications":true,"smsNotifications":true}},
                      {"id":"102","email":"two@example.test","phoneNumber":null,
                       "preferences":{"emailNotifications":true,"smsNotifications":true}},
                      {"id":"103","email":"no-consent@example.test","preferences":null}
                    ]}}
                    """;
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                try (var out = exchange.getResponseBody()) { out.write(bytes); }
            });
            server.start();
            return server;
        } catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) {
        properties.add("security.jwt.issuer", () -> TestIdentity.ISSUER);
        properties.add("security.jwt.jwk-set-uri", identity::jwks);
        properties.add("security.service-client.client-secret", () -> serviceSecret);
        properties.add("security.service-client.token-uri",
                () -> "http://127.0.0.1:" + customerServer.getAddress().getPort() + "/token");
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", postgres::getUsername);
        properties.add("spring.datasource.password", postgres::getPassword);
        properties.add("customer-service.graphql-url",
                () -> "http://127.0.0.1:" + customerServer.getAddress().getPort() + "/graphql");
    }

    @Autowired NotificationRepository repository;
    @Autowired NotificationCommandService commands;
    @Autowired NotificationDeliveryService delivery;
    @Autowired NotificationQueryService queries;
    @Autowired KafkaTemplate<String, Object> kafka;
    @Autowired EmbeddedKafkaBroker broker;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @Value("${local.server.port}") int httpPort;
    @Value("${local.management.port}") int managementPort;

    @BeforeEach void clear() { repository.deleteAll(); customerUnavailable.set(false); failedLookups.set(0); }
    @AfterAll static void closeServer() { customerServer.stop(0); identity.close(); }

    SendNotificationCommand command(UUID id) {
        return new SendNotificationCommand(id, 101L, "payment.paid", NotificationChannel.EMAIL,
                "one@example.test", "Payment received", "Your payment was received");
    }
    EventEnvelope event(UUID id, String type, int version) {
        return new EventEnvelope(id, type.startsWith("payment.") ? "PAYMENT" : "POLICY", "7",
                type, version, JsonMapper.builder().build().readTree("{\"policyId\":7,\"paymentId\":7,\"status\":\"PAID\"}"));
    }
    long count(UUID id) { return repository.findAll().stream().filter(n -> id.equals(n.getSourceEventId())).count(); }

    @Test @Order(1) void contextLoadsAndAllMigrationsApply() {
        assertEquals(3, jdbc.queryForObject("select count(*) from flyway_schema_history where success", Integer.class));
        WebTestClient management = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + managementPort).build();
        management
                .get().uri("/actuator/health").exchange().expectStatus().isOk();
        management.get().uri("/actuator/prometheus").exchange().expectStatus().isUnauthorized();
        management.get().uri("/actuator/prometheus").headers(h -> h.setBearerAuth(identity.token("ADMIN")))
                .exchange().expectStatus().isOk()
                .expectBody(String.class).value(body -> assertTrue(body.contains("jvm_memory_used_bytes")));
    }

    @Test @Order(2) void concurrentDuplicateCommandsCreateOneRowAndConflictingContentIsRejected() throws Exception {
        UUID id = UUID.randomUUID();
        var command = command(id);
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            List<Future<?>> calls = new ArrayList<>();
            for (int i = 0; i < 16; i++) calls.add(executor.submit(() -> commands.queue(command)));
            for (Future<?> call : calls) call.get(20, TimeUnit.SECONDS);
        }
        assertEquals(1, count(id));
        assertThrows(NotificationConflictException.class, () -> commands.queue(new SendNotificationCommand(
                id, 101L, "payment.paid", NotificationChannel.EMAIL, "other@example.test", "Changed", "Changed")));
        assertEquals(1, count(id));
    }

    @Test @Order(3) void failedRecipientBatchRollsBackEarlierInserts() {
        UUID id = UUID.randomUUID();
        assertThrows(RuntimeException.class, () -> commands.queueBatch(Arrays.asList(command(id), null)));
        assertEquals(0, count(id));
    }

    @Test @Order(4) void concurrentDeliveryWorkersDoNotSendSameDatabaseRowTwice() throws Exception {
        UUID id = UUID.randomUUID();
        Notification queued = commands.queue(command(id));
        try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
            List<Future<Boolean>> calls = new ArrayList<>();
            for (int i = 0; i < 8; i++) calls.add(executor.submit(delivery::deliverNext));
            int processed = 0;
            for (Future<Boolean> call : calls) if (call.get(20, TimeUnit.SECONDS)) processed++;
            assertEquals(1, processed);
        }
        var view = queries.get(queued.getId());
        assertEquals(NotificationStatus.SENT, view.status());
        assertNotNull(view.sentAt());
        assertTrue(view.providerMessageId().startsWith("local:"));
        assertEquals("o***@example.test", view.destination());
        assertThrows(NotificationConflictException.class, () -> commands.retry(queued.getId()));
    }

    @Test @Order(5) void providerSuccessFollowedByRollbackReplaysWithTheSameDeliveryIdentity() {
        UUID id = UUID.randomUUID();
        Notification queued = commands.queue(command(id));
        String firstReceipt = new TransactionTemplate(transactionManager).execute(transaction -> {
            assertTrue(delivery.deliverNext());
            String receipt = queries.get(queued.getId()).providerMessageId();
            transaction.setRollbackOnly();
            return receipt;
        });
        assertEquals(NotificationStatus.PENDING, queries.get(queued.getId()).status());
        assertTrue(delivery.deliverNext());
        assertEquals(firstReceipt, queries.get(queued.getId()).providerMessageId());
        assertEquals(1, count(id));
    }

    @Test @Order(6) void historyApiMasksContactsAndManualRetryOnlyAcceptsTerminalFailures() {
        Notification queued = commands.queue(command(UUID.randomUUID()));
        WebTestClient client = WebTestClient.bindToServer().baseUrl("http://localhost:" + httpPort)
                .defaultHeader("Authorization", "Bearer " + identity.token("SUPPORT")).build();
        client.get().uri("/api/notifications?customerId=101&size=10").exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.content[0].destination").isEqualTo("o***@example.test")
                .jsonPath("$.content[0].message").doesNotExist();
        client.get().uri("/api/notifications?size=101").exchange().expectStatus().isBadRequest();
        client.get().uri("/api/notifications/999999").exchange().expectStatus().isNotFound();
        client.post().uri("/api/notifications/" + queued.getId() + "/retry").exchange().expectStatus().isEqualTo(409);
        jdbc.update("update notification set status='FAILED', next_attempt_at=CURRENT_TIMESTAMP where id=?", queued.getId());
        client.post().uri("/api/notifications/" + queued.getId() + "/retry").exchange().expectStatus().isEqualTo(409);
        jdbc.update("update notification set next_attempt_at=null, retry_count=5 where id=?", queued.getId());
        client.post().uri("/api/notifications/" + queued.getId() + "/retry").exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo("PENDING")
                .jsonPath("$.retryCount").isEqualTo(0);
    }

    @Test void billingKafkaReplayResolvesGraphqlAndStoresExactlyOnePerRecipientChannel() throws Exception {
        UUID id = UUID.randomUUID();
        EventEnvelope event = event(id, "payment.paid", 1);
        kafka.send("payment-events", "7", event).get(10, TimeUnit.SECONDS);
        kafka.send("payment-events", "7", event).get(10, TimeUnit.SECONDS);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertEquals(3, count(id)));
        assertTrue(tokenRequests.get() > 0, "Customer lookup must obtain a client-credentials token");
        // Force replay synchronously too, demonstrating database deduplication independently of offset timing.
        commands.queueBatch(List.of(new SendNotificationCommand(id, 101L, "payment.paid",
                NotificationChannel.EMAIL, "one@example.test", "ignored", "ignored")));
        assertEquals(3, count(id));
    }

    @Test void customerOutageRecoversThroughKafkaRetry() throws Exception {
        UUID id = UUID.randomUUID();
        customerUnavailable.set(true);
        kafka.send("payment-events", "7", event(id, "payment.paid", 1)).get(10, TimeUnit.SECONDS);
        // Wait until the consumer actually attempts lookup, rather than sleeping based on timing.
        await().atMost(Duration.ofSeconds(10)).until(() -> failedLookups.get() > 0);
        customerUnavailable.set(false);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertEquals(3, count(id)));
    }

    @Test void poisonAndUnsupportedEventsReachDltAndDoNotBlockFollowingRecords() throws Exception {
        Map<String, Object> props = new HashMap<>(KafkaTestUtils.consumerProps("dlt-test-" + UUID.randomUUID(), "false", broker));
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (KafkaConsumer<String, byte[]> consumer = new KafkaConsumer<>(props, new StringDeserializer(), new ByteArrayDeserializer())) {
            consumer.subscribe(List.of("payment-events.DLT"));
            UUID invalid = UUID.randomUUID();
            byte[] poison = "{broken-json".getBytes(StandardCharsets.UTF_8);
            kafka.send("payment-events", "bad", poison).get(10, TimeUnit.SECONDS);
            kafka.send("payment-events", "7", event(invalid, "payment.paid", 999)).get(10, TimeUnit.SECONDS);
            UUID good = UUID.randomUUID();
            kafka.send("payment-events", "7", event(good, "payment.paid", 1)).get(10, TimeUnit.SECONDS);
            List<byte[]> dead = new ArrayList<>();
            await().atMost(Duration.ofSeconds(40)).until(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(record -> {
                    assertNotNull(record.headers().lastHeader("kafka_dlt-original-topic"));
                    dead.add(record.value());
                });
                return dead.size() >= 2;
            });
            assertThat(dead).anyMatch(bytes -> Arrays.equals(bytes, poison));
            assertEquals(0, count(invalid));
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertEquals(3, count(good)));
        }
    }

    @Test void retainedPolicyDocumentRecordIsReplaySafe() throws Exception {
        String raw = """
                {"eventType":"DOCUMENT_UPLOADED","policyId":7,"policyNumber":"P7",
                 "documentKey":"7/a.pdf","uploadedAt":"2026-09-29T12:00:00Z"}
                """;
        EventEnvelope normalized = JsonMapper.builder().build().readValue(raw, EventEnvelope.class);
        kafka.send("policy-document-uploaded", "7", raw.getBytes(StandardCharsets.UTF_8)).get(10, TimeUnit.SECONDS);
        kafka.send("policy-document-uploaded", "7", raw.getBytes(StandardCharsets.UTF_8)).get(10, TimeUnit.SECONDS);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertEquals(3, count(normalized.eventId())));
    }
}
