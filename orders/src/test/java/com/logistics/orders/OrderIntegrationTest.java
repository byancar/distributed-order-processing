package com.logistics.orders;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import static org.assertj.core.api.Assertions.*;
import org.testcontainers.containers.GenericContainer;
import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Item;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.orders.domain.OrderModels.Request;
import com.logistics.orders.domain.OrderModels.Status;
import com.logistics.orders.application.OrderService;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class OrderIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17.6");
    @Container
    static final KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("apache/kafka:4.0.0"));
    @Container
    static final GenericContainer<?> redis = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }
    @Autowired OrderService orders;
    @Autowired JdbcTemplate jdbc;

    @Test
    void concurrentSubmissionsShareOneOrderAndOutboxRecord() throws Exception {
        String key = UUID.randomUUID().toString();
        var request = new Request(List.of(new Item("BOX", 1)), "DEPOT");
        UUID id;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var first = executor.submit(() -> { start.await(); return orders.submit(key, request); });
            var second = executor.submit(() -> { start.await(); return orders.submit(key, request); });
            start.countDown();
            id = first.get(10, TimeUnit.SECONDS).orderId();
            assertThat(second.get(10, TimeUnit.SECONDS).orderId()).isEqualTo(id);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE order_id = ?", Integer.class, id))
                .isEqualTo(1);
        assertThatThrownBy(() -> orders.submit(key, new Request(List.of(new Item("BOX", 2)), "DEPOT")))
                .isInstanceOf(OrderService.IdempotencyConflict.class);
    }

    @Test
    void unknownCarrierOutcomeKeepsHoldUntilDefinitiveRefusalAndRelease() {
        UUID id = orders.submit(UUID.randomUUID().toString(),
                new Request(List.of(new Item("BOX", 1)), "REFUSE")).orderId();
        UUID reservation = UUID.randomUUID();
        Envelope reserved = Envelope.create("InventoryReserved", id, 1, null, Payload.reservation(reservation, null));
        orders.handle(reserved);
        orders.handle(reserved);
        assertThat(orders.get(id).status()).isEqualTo(Status.SHIPMENT_PENDING);
        orders.handle(Envelope.create("ShipmentUncertain", id, 2, null, Payload.shipment(null, "timeout")));
        assertThat(orders.get(id).status()).isEqualTo(Status.MANUAL_REVIEW);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE order_id = ?", Integer.class, id))
                .isEqualTo(2);
        orders.handle(Envelope.create("ShipmentRejected", id, 3, null, Payload.shipment(id.toString(), "refused")));
        assertThat(orders.get(id).status()).isEqualTo(Status.COMPENSATING);
        orders.handle(Envelope.create("InventoryReleased", id, 2, null, Payload.reservation(reservation, null)));
        assertThat(orders.get(id).status()).isEqualTo(Status.CANCELLED);
    }
}
