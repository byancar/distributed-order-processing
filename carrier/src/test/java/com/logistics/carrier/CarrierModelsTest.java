package com.logistics.carrier;

import com.logistics.carrier.domain.CarrierModels.Shipment;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class CarrierModelsTest {
    @Test
    void usesDefinitiveOutcomesAndValidatesDestination() {
        UUID reference = UUID.randomUUID();
        assertThat(Shipment.forDestination(reference, "DEPOT").status()).isEqualTo("DISPATCHED");
        assertThat(Shipment.forDestination(reference, "LOST_RESPONSE").status()).isEqualTo("DISPATCHED");
        assertThat(Shipment.forDestination(reference, "REFUSE").reason()).isEqualTo("DESTINATION_REFUSED");
        assertThatThrownBy(() -> Shipment.forDestination(reference, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
