package com.policypulse.notification.security;

import java.net.URI;
import java.net.http.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(classes=SecurityHttpTest.TestApplication.class, webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties={"management.server.port=0","server.shutdown=immediate"})
class SecurityHttpTest {
    static final TestIdentity identity=new TestIdentity();
    static final String INTERNAL_TOKEN=UUID.randomUUID().toString();
    static final String WEBHOOK_SECRET=UUID.randomUUID().toString();
    @Configuration(proxyBeanMethods=false)
    @EnableAutoConfiguration(excludeName={"org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration","org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration","org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"})
    @Import({SecurityConfiguration.class,com.policypulse.notification.api.NotificationController.class, com.policypulse.notification.api.NotificationExceptionHandler.class})
    static class TestApplication {}
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("security.jwt.issuer",()->TestIdentity.ISSUER);
        registry.add("security.jwt.jwk-set-uri",identity::jwks);
        registry.add("policy-pulse.intelligence.token",()->INTERNAL_TOKEN);
        registry.add("billing.gateway.stripe.webhook-secret",()->WEBHOOK_SECRET);
    }
    @LocalServerPort int port;
    @org.springframework.beans.factory.annotation.Value("${local.management.port}") int managementPort;
    @MockitoBean com.policypulse.notification.service.NotificationQueryService queries;
    @MockitoBean com.policypulse.notification.service.NotificationCommandService commands;
    final HttpClient http=HttpClient.newBuilder().build();
    HttpResponse<String> send(String method,String path,String token,String body) throws Exception {
        var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+path))
                .header("Content-Type","application/json");
        if(token!=null) request.header("Authorization","Bearer "+token);
        return http.send(request.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
    @Test void monitoringClientCanScrapeMetricsButCannotAccessBusinessOrOtherManagementEndpoints() throws Exception {
        String token=identity.machine("policy-pulse-monitoring","SERVICE_METRICS_READ");
        var metricsRequest=HttpRequest.newBuilder(URI.create("http://localhost:"+managementPort+"/actuator/prometheus"))
                .header("Authorization","Bearer "+token).build();
        var metrics=http.send(metricsRequest,HttpResponse.BodyHandlers.ofString());
        assertEquals(200,metrics.statusCode(),metrics.body()); assertTrue(metrics.body().contains("jvm_memory_used_bytes"));
        var infoRequest=HttpRequest.newBuilder(URI.create("http://localhost:"+managementPort+"/actuator/info"))
                .header("Authorization","Bearer "+token).build();
        assertEquals(403,http.send(infoRequest,HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(403,send("GET","/api/notifications",token,null).statusCode());
    }
    @Test void missingJwtIs401() throws Exception { assertEquals(401,send("GET","/api/notifications/2",null,null).statusCode()); }
    @Test void malformedJwtIs401() throws Exception { assertEquals(401,send("GET","/api/notifications/2","not-a-jwt",null).statusCode()); }
    @Test void expiredJwtIs401() throws Exception {
        assertEquals(401,send("GET","/api/notifications/2",identity.token("notification-service",TestIdentity.ISSUER,"policy-pulse-ui","ADMIN",-120,identity.key),null).statusCode());
    }
    @Test void wrongIssuerAndAudienceAre401() throws Exception {
        assertEquals(401,send("GET","/api/notifications/2",identity.token("wrong",TestIdentity.ISSUER,"policy-pulse-ui","ADMIN",300,identity.key),null).statusCode());
        assertEquals(401,send("GET","/api/notifications/2",identity.token("notification-service","https://other-issuer.test","policy-pulse-ui","ADMIN",300,identity.key),null).statusCode());
    }
    @Test void invalidSignatureIs401() throws Exception {
        var other=new com.nimbusds.jose.jwk.gen.RSAKeyGenerator(2048).generate();
        assertEquals(401,send("GET","/api/notifications/2",identity.token("notification-service",TestIdentity.ISSUER,"policy-pulse-ui","ADMIN",300,other),null).statusCode());
    }
    @Test void validReadOnlyJwtCanRead() throws Exception {
        var response=send("GET","/api/notifications/2",identity.token("READ_ONLY"),null);
        assertEquals(200,response.statusCode(),response.body());
        
    }
    @Test void unassignedUserCannotGuessAnotherCustomersId() throws Exception {
        var response=send("GET","/api/notifications/2",identity.token(""),null);
        assertEquals(403,response.statusCode(),response.body());
        verifyNoInteractions(queries);
    }
    @Test void roleFromUntrustedClientDoesNotGrantStaffAccess() throws Exception {
        var response=send("GET","/api/notifications/2",identity.machine("unrelated-client","ADMIN"),null);
        assertEquals(403,response.statusCode(),response.body());
    }

    @Test void readOnlyCannotRetryAndSupportCan() throws Exception {
        assertEquals(403,send("POST","/api/notifications/2/retry",identity.token("READ_ONLY"),null).statusCode());
        verifyNoInteractions(commands);
        when(commands.retry(2L)).thenThrow(new com.policypulse.notification.service.NotificationNotFoundException());
        assertEquals(404,send("POST","/api/notifications/2/retry",identity.token("SUPPORT"),null).statusCode());
        verify(commands).retry(2L);
    }
    @Test void aiMachineCannotEnumerateOrRetry() throws Exception {
        String token=identity.machine("policy-pulse-intelligence","SERVICE_AI_READ");
        assertEquals(200,send("GET","/api/notifications/2",token,null).statusCode());
        assertEquals(403,send("GET","/api/notifications",token,null).statusCode());
        assertEquals(403,send("POST","/api/notifications/2/retry",token,null).statusCode());
    }

}
