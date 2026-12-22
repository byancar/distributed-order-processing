package com.logistics.shipping.infrastructure;

import com.logistics.security.JwtTokens;
import com.logistics.shipping.domain.ShippingModels.CarrierResult;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Component
public class CarrierClient {
    private final RestClient http;

    public CarrierClient(@Value("${CARRIER_URL:http://localhost:8083}") String baseUrl, JwtTokens tokens) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().setBearerAuth(tokens.issue("shipping", Duration.ofMinutes(5)));
                    return execution.execute(request, body);
                })
                .build();
    }

    public CarrierResult reconcileOrSubmit(UUID orderId, String destination) {
        CarrierResult result;
        try {
            result = http.get().uri("/shipments/{id}", orderId).retrieve().body(CarrierResult.class);
        } catch (HttpClientErrorException.NotFound missing) {
            // The stable reference also protects against a lookup/submit race.
            result = http.put().uri("/shipments/{id}", orderId).body(Map.of("destination", destination))
                    .retrieve().body(CarrierResult.class);
        }
        if (result == null || !orderId.toString().equals(result.reference())
                || !result.definitive()) {
            throw new IllegalStateException("Carrier did not provide a definitive outcome");
        }
        return result;
    }
}
