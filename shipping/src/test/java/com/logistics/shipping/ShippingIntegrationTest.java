package com.logistics.shipping;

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
import com.logistics.shipping.application.ShippingJobs;
import com.logistics.shipping.domain.ShippingModels.CarrierResult;
import com.logistics.shipping.infrastructure.CarrierClient;
import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Payload;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.awaitility.Awaitility.await;
import java.time.Duration;

@SpringBootTest(properties = "SHIPPING_DELAY_MS=100")
@Testcontainers(disabledWithoutDocker = true)
class ShippingIntegrationTest {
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
    @Autowired ShippingJobs jobs;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean CarrierClient carrier;

    @Test
    void lostResponseRetriesAndPublishesOnlyOneDefinitiveResult() {
        UUID order = UUID.randomUUID();
        when(carrier.reconcileOrSubmit(any(), any())).thenThrow(new IllegalStateException("timeout"))
                .thenReturn(new CarrierResult(order.toString(), "DISPATCHED", null));
        Envelope command = Envelope.create("RequestShipment", order, 2, null,
                new Payload(null, "DEPOT", UUID.randomUUID(), null, null));
        jobs.accept(command);
        jobs.accept(command);
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            assertThat(jdbc.queryForObject("SELECT status FROM shipments WHERE order_id = ?", String.class, order))
                    .isEqualTo("DISPATCHED");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE order_id = ?", Integer.class, order))
                    .isEqualTo(1);
        });
    }
}
