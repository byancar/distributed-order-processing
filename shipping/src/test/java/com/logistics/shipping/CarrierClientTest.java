package com.logistics.shipping;

import com.logistics.security.JwtTokens;
import com.logistics.shipping.infrastructure.CarrierClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CarrierClientTest {
    @Test
    void knownReferenceIsReconciledWithoutSubmittingAgain() throws Exception {
        UUID ref = UUID.randomUUID();
        AtomicInteger writes = new AtomicInteger();
        var tokens = new JwtTokens(UUID.randomUUID().toString() + UUID.randomUUID());
        AtomicReference<String> authorization = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/shipments/" + ref, exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            if (!exchange.getRequestMethod().equals("GET")) {
                writes.incrementAndGet();
            }
            byte[] body = ("{\"reference\":\"" + ref + "\",\"status\":\"DISPATCHED\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            var client = new CarrierClient("http://127.0.0.1:" + server.getAddress().getPort(), tokens);
            assertThat(client.reconcileOrSubmit(ref, "DEPOT").reference()).isEqualTo(ref.toString());
            assertThat(writes.get()).isZero();
            assertThat(authorization.get()).startsWith("Bearer ");
            assertThat(tokens.decoder().decode(authorization.get().substring(7)).getSubject()).isEqualTo("shipping");
        } finally {
            server.stop(0);
        }
    }
}
