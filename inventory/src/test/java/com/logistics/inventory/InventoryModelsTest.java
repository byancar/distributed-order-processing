package com.logistics.inventory;

import com.logistics.inventory.domain.InventoryModels;
import com.logistics.inventory.domain.InventoryModels.Reservation;
import com.logistics.messaging.Envelope.Item;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class InventoryModelsTest {
    @Test
    void validatesAndSortsBasketForOrderedLocks() {
        var quantities = InventoryModels.quantities(List.of(new Item("PALLET", 1), new Item("BOX", 2)));
        assertThat(quantities.keySet()).containsExactly("BOX", "PALLET");
        assertThatThrownBy(() -> InventoryModels.quantities(List.of(new Item("BOX", 1), new Item("BOX", 2))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void onlyHeldReservationsMayChangeToATerminalState() {
        UUID id = UUID.randomUUID();
        UUID order = UUID.randomUUID();
        assertThat(new Reservation(id, order, "HELD", "[]").shouldFinish(id, "RELEASED")).isTrue();
        var released = new Reservation(id, order, "RELEASED", "[]");
        assertThat(released.shouldFinish(id, "RELEASED")).isFalse();
        assertThatThrownBy(() -> released.shouldFinish(id, "CONSUMED"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> released.shouldFinish(UUID.randomUUID(), "RELEASED"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
