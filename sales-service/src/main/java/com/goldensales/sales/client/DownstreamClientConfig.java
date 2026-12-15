package com.goldensales.sales.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * REST clients for the product and customer services. Each call forwards the caller's
 * own JWT, so those services apply the caller's permissions.
 */
@Configuration
public class DownstreamClientConfig {

    @Bean
    RestClient productRestClient(
            @Value("${sales.product-service.url}") String productUrl,
            @Value("${sales.downstream.timeout:5s}") Duration timeout) {
        return createClient(productUrl, timeout);
    }

    @Bean
    RestClient customerRestClient(
            @Value("${sales.customer-service.url}") String customerUrl,
            @Value("${sales.downstream.timeout:5s}") Duration timeout) {
        return createClient(customerUrl, timeout);
    }

    private RestClient createClient(String baseUrl, Duration timeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    Authentication authentication =
                            SecurityContextHolder.getContext().getAuthentication();

                    // A request that already carries a token (the service token) keeps it.
                    boolean hasToken = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION) != null;
                    if (!hasToken && authentication instanceof JwtAuthenticationToken jwt) {
                        request.getHeaders().setBearerAuth(jwt.getToken().getTokenValue());
                    }

                    return execution.execute(request, body);
                })
                .build();
    }
}
