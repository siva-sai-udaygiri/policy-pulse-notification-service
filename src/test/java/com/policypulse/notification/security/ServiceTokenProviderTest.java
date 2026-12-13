package com.policypulse.notification.security;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ServiceTokenProviderTest {
    @Test void clientCredentialsAuthenticatesAndReusesCachedToken() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var count=new AtomicInteger(); var authorization=new AtomicReference<String>(); var form=new AtomicReference<String>();
        String secret=java.util.UUID.randomUUID().toString();
        server.createContext("/token",exchange->{
            count.incrementAndGet(); authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            form.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            byte[] response="{\"access_token\":\"machine-token\",\"token_type\":\"Bearer\",\"expires_in\":300}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json"); exchange.sendResponseHeaders(200,response.length);
            exchange.getResponseBody().write(response); exchange.close();
        }); server.start();
        try {
            var provider=new ServiceTokenProvider("test-client",secret,"http://127.0.0.1:"+server.getAddress().getPort()+"/token");
            assertEquals("machine-token",provider.accessToken()); assertEquals("machine-token",provider.accessToken());
            assertEquals(1,count.get()); assertEquals("grant_type=client_credentials",form.get());
            assertEquals("Basic "+java.util.Base64.getEncoder().encodeToString(("test-client:"+secret).getBytes(StandardCharsets.UTF_8)),authorization.get());
        } finally {server.stop(0);}
    }
    @Test void missingMachineSecretFailsClosed() {
        assertThrows(IllegalStateException.class,()->new ServiceTokenProvider("client","","http://localhost/token").accessToken());
    }
}
