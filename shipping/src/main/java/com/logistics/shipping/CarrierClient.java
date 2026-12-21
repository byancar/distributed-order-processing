package com.logistics.shipping;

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
    public record Result(String reference, String status, String reason) {}

    private final RestClient http;

    public CarrierClient(@Value("${CARRIER_URL:http://localhost:8083}") String baseUrl) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public Result reconcileOrSubmit(UUID orderId, String destination) {
        Result result;
        try {
            result = http.get().uri("/shipments/{id}", orderId).retrieve().body(Result.class);
        } catch (HttpClientErrorException.NotFound missing) {
            // The stable reference also protects against a lookup/submit race.
            result = http.put().uri("/shipments/{id}", orderId).body(Map.of("destination", destination))
                    .retrieve().body(Result.class);
        }
        if (result == null || !orderId.toString().equals(result.reference())
                || (!"DISPATCHED".equals(result.status()) && !"REJECTED".equals(result.status()))) {
            throw new IllegalStateException("Carrier did not provide a definitive outcome");
        }
        return result;
    }
}
