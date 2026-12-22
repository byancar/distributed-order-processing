package com.logistics.orders;

import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.orders.domain.OrderModels.Status;
import com.logistics.orders.domain.OrderModels.View;
import com.logistics.orders.domain.OrderSaga;
import com.logistics.orders.domain.OrderSaga.FollowUp;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class OrderSagaTest {
    private final UUID orderId = UUID.randomUUID();
    private final UUID reservationId = UUID.randomUUID();

    @Test
    void uncertainShipmentKeepsReservationUntilDefinitiveOutcome() {
        var uncertain = OrderSaga.decide(view(Status.SHIPMENT_PENDING, null), reservationId,
                event("ShipmentUncertain", Payload.shipment(null, "timeout")));
        assertThat(uncertain.status()).isEqualTo(Status.MANUAL_REVIEW);
        assertThat(uncertain.reservationId()).isEqualTo(reservationId);
        assertThat(uncertain.followUp()).isEqualTo(FollowUp.NONE);

        var rejected = OrderSaga.decide(view(Status.MANUAL_REVIEW, "timeout"), reservationId,
                event("ShipmentRejected", Payload.shipment(null, "refused")));
        assertThat(rejected.status()).isEqualTo(Status.COMPENSATING);
        assertThat(rejected.followUp()).isEqualTo(FollowUp.RELEASE_INVENTORY);

        var cancelled = OrderSaga.decide(view(Status.COMPENSATING, "refused"), reservationId,
                event("InventoryReleased", Payload.reservation(reservationId, null)));
        assertThat(cancelled.status()).isEqualTo(Status.CANCELLED);
        assertThat(cancelled.reason()).isEqualTo("refused");
    }

    @Test
    void dispatchConsumesReservationAndAcknowledgementDoesNotChangeOrder() {
        var dispatched = OrderSaga.decide(view(Status.MANUAL_REVIEW, null), reservationId,
                event("ShipmentDispatched", Payload.shipment(orderId.toString(), null)));
        assertThat(dispatched.status()).isEqualTo(Status.DISPATCHED);
        assertThat(dispatched.followUp()).isEqualTo(FollowUp.CONSUME_RESERVATION);
        assertThat(OrderSaga.decide(view(Status.DISPATCHED, null), reservationId,
                event("ReservationConsumed", Payload.reservation(reservationId, null)))).isNull();
    }

    @Test
    void rejectsUnexpectedEventsAndWrongReservation() {
        assertThatThrownBy(() -> OrderSaga.decide(view(Status.PENDING, null), reservationId,
                event("ShipmentRejected", Payload.shipment(null, "refused"))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> OrderSaga.decide(view(Status.COMPENSATING, null), reservationId,
                event("InventoryReleased", Payload.reservation(UUID.randomUUID(), null))))
                .isInstanceOf(IllegalStateException.class);
    }

    private View view(Status status, String reason) {
        return new View(orderId, status, 2, Instant.EPOCH, null, reason);
    }

    private Envelope event(String type, Payload payload) {
        return Envelope.create(type, orderId, 1, null, payload);
    }
}
