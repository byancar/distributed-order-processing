package com.logistics.orders;

import com.logistics.messaging.Envelope.Item;
import com.logistics.orders.domain.OrderModels.Request;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class OrderModelsTest {
    @Test
    void canonicalizesEquivalentBaskets() {
        Request request = new Request(List.of(new Item("PALLET", 1), new Item("BOX", 2),
                new Item("BOX", 3)), " DEPOT ");
        assertThat(request.normalized()).isEqualTo(new Request(
                List.of(new Item("BOX", 5), new Item("PALLET", 1)), "DEPOT"));
    }

    @Test
    void rejectsInvalidQuantitiesAndDestination() {
        assertThatThrownBy(() -> new Request(List.of(new Item("BOX", 0)), "DEPOT").normalized())
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Request(List.of(new Item("BOX", 1)), " ").normalized())
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Request(List.of(new Item("BOX", 1000000),
                new Item("BOX", 1)), "DEPOT").normalized()).isInstanceOf(IllegalArgumentException.class);
    }
}
