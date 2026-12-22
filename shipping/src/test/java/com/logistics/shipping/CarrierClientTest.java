package com.logistics.shipping;

import com.logistics.shipping.infrastructure.CarrierClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class CarrierClientTest {
    @Test
    void knownReferenceIsReconciledWithoutSubmittingAgain() throws Exception {
        UUID ref = UUID.randomUUID();
        AtomicInteger writes = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/shipments/" + ref, exchange -> {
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
            var client = new CarrierClient("http://127.0.0.1:" + server.getAddress().getPort());
            assertThat(client.reconcileOrSubmit(ref, "DEPOT").reference()).isEqualTo(ref.toString());
            assertThat(writes.get()).isZero();
        } finally {
            server.stop(0);
        }
    }
}
