package com.logistics.carrier;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import com.logistics.carrier.application.CarrierService;

import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class CarrierIntegrationTest {
    private static final String TEST_SECRET = UUID.randomUUID().toString() + UUID.randomUUID();
    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17.6");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("JWT_SECRET", () -> TEST_SECRET);
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired CarrierService store;

    @Test
    void repeatedReferenceReturnsPersistedOutcome() {
        UUID reference = UUID.randomUUID();
        assertThat(store.submit(reference, "LOST_RESPONSE").first()).isTrue();
        assertThat(store.submit(reference, "LOST_RESPONSE").first()).isFalse();
        assertThat(store.get(reference).status()).isEqualTo("DISPATCHED");
        assertThatThrownBy(() -> store.submit(reference, "REFUSE"))
                .isInstanceOf(CarrierService.ReferenceConflict.class);
    }
}
