package com.logistics.inventory;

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
import com.logistics.inventory.application.InventoryService;
import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Item;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.messaging.Json;
import com.logistics.messaging.Topics;
import org.springframework.kafka.core.KafkaTemplate;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class InventoryIntegrationTest {
    private static final String TEST_SECRET = UUID.randomUUID().toString() + UUID.randomUUID();
    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17.6");
    @Container
    static final KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("apache/kafka:4.0.0"));


    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("JWT_SECRET", () -> TEST_SECRET);
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);

    }
    @Autowired InventoryService inventory;
    @Autowired JdbcTemplate jdbc;
    @Autowired KafkaTemplate<String, String> producer;
    @Autowired Json json;

    @Test
    void twoOrdersCannotReserveSameLastUnitAndReleaseIsIdempotent() throws Exception {
        jdbc.update("INSERT INTO stock VALUES ('RACE', 1)");
        Envelope a = reserve("RACE", 1);
        Envelope b = reserve("RACE", 1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            CountDownLatch start = new CountDownLatch(1);
            var first = executor.submit(() -> { start.await(); inventory.handle(a); return null; });
            var second = executor.submit(() -> { start.await(); inventory.handle(b); return null; });
            start.countDown();
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
        }
        var one = inventory.reservation(a.orderId());
        var two = inventory.reservation(b.orderId());
        assertThat(List.of(one.status(), two.status())).containsExactlyInAnyOrder("HELD", "REJECTED");
        assertThat(stock("RACE")).isZero();
        var winner = one.status().equals("HELD") ? one : two;
        inventory.handle(winner.equals(one) ? a : b);
        assertThat(stock("RACE")).isZero();
        Envelope release = Envelope.create("ReleaseInventory", winner.orderId(), 2, null,
                Payload.reservation(winner.id(), null));
        inventory.handle(release);
        inventory.handle(release);
        inventory.handle(Envelope.create("ReleaseInventory", winner.orderId(), 2, null,
                Payload.reservation(winner.id(), null)));
        assertThat(stock("RACE")).isEqualTo(1);
        assertThat(inventory.reservation(winner.orderId()).status()).isEqualTo("RELEASED");
    }

    @Test
    void rejectedBasketLeavesAllStockIntact() {
        jdbc.update("INSERT INTO stock VALUES ('A_TEST', 5), ('B_TEST', 1)");
        Envelope command = Envelope.create("ReserveInventory", UUID.randomUUID(), 1, null,
                new Payload(List.of(new Item("A_TEST", 3), new Item("B_TEST", 2)), null, null, null, null));
        inventory.handle(command);
        assertThat(stock("A_TEST")).isEqualTo(5);
        assertThat(stock("B_TEST")).isEqualTo(1);
        assertThat(inventory.reservation(command.orderId()).status()).isEqualTo("REJECTED");
    }

    @Test
    void kafkaRedeliveryPublishesOneBusinessOutcomeAndMalformedInputGoesToDlq() throws Exception {
        jdbc.update("INSERT INTO stock VALUES ('BROKER_TEST', 10)");
        Envelope command = reserve("BROKER_TEST", 1);
        String key = command.orderId().toString();
        producer.send(Topics.INVENTORY_COMMANDS, key, json.write(command)).get(10, TimeUnit.SECONDS);
        producer.send(Topics.INVENTORY_COMMANDS, key, json.write(command)).get(10, TimeUnit.SECONDS);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(inventory.reservation(command.orderId()).status()).isEqualTo("HELD");
            assertThat(stock("BROKER_TEST")).isEqualTo(9);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE order_id = ? AND published_at IS NOT NULL",
                    Integer.class, command.orderId())).isEqualTo(1);
        });
        String badKey = UUID.randomUUID().toString();
        producer.send(Topics.INVENTORY_COMMANDS, badKey, "{broken").get(10, TimeUnit.SECONDS);
        Properties props = new Properties();
        props.put("bootstrap.servers", kafka.getBootstrapServers());
        props.put("group.id", "dlq-test-" + badKey);
        props.put("auto.offset.reset", "earliest");
        try (var consumer = new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(Topics.INVENTORY_COMMANDS + ".DLQ"));
            await().atMost(Duration.ofSeconds(30)).until(() -> {
                for (var record : consumer.poll(Duration.ofMillis(250))) {
                    if (badKey.equals(record.key()) && record.value().equals("{broken")) return true;
                }
                return false;
            });
        }
    }

    private long stock(String sku) {
        return jdbc.queryForObject("SELECT available FROM stock WHERE sku = ?", Long.class, sku);
    }

    private Envelope reserve(String sku, int quantity) {
        return Envelope.create("ReserveInventory", UUID.randomUUID(), 1, null,
                new Payload(List.of(new Item(sku, quantity)), null, null, null, null));
    }
}
