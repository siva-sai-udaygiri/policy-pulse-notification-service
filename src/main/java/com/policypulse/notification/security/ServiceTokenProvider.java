package com.policypulse.notification.security;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.oauth2.client.*;
import org.springframework.security.oauth2.client.endpoint.RestClientClientCredentialsTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.web.client.RestClient;

/** Client credentials are cached and renewed by Spring Security, never forwarded from a browser. */
@Component
public class ServiceTokenProvider {
    private final OAuth2AuthorizedClientManager manager;
    private final String secret;
    public ServiceTokenProvider(@Value("${security.service-client.client-id}") String clientId,
            @Value("${security.service-client.client-secret}") String secret,
            @Value("${security.service-client.token-uri}") String tokenUri) {
        this.secret = secret;
        var registration = ClientRegistration.withRegistrationId("internal").clientId(clientId)
                .clientSecret(secret).authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).tokenUri(tokenUri).build();
        var registrations = new InMemoryClientRegistrationRepository(registration);
        var clients = new InMemoryOAuth2AuthorizedClientService(registrations);
        var authorized = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients);
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        var responseClient = new RestClientClientCredentialsTokenResponseClient();
        responseClient.setRestClient(RestClient.builder().requestFactory(factory)
                .messageConverters(converters -> { converters.clear(); converters.add(new FormHttpMessageConverter());
                    converters.add(new OAuth2AccessTokenResponseHttpMessageConverter()); })
                .defaultStatusHandler(new OAuth2ErrorResponseErrorHandler()).build());
        authorized.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials(credentials -> credentials.accessTokenResponseClient(responseClient)).build());
        this.manager = authorized;
    }
    public synchronized String accessToken() {
        if (secret == null || secret.isBlank()) throw new IllegalStateException("Service OAuth credentials are not configured");
        try {
            var client = manager.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("internal")
                    .principal("policy-pulse-service").build());
            if (client == null) throw new IllegalStateException("Service authentication unavailable");
            return client.getAccessToken().getTokenValue();
        } catch (OAuth2AuthorizationException exception) {
            throw new IllegalStateException("Service authentication unavailable");
        }
    }
}
