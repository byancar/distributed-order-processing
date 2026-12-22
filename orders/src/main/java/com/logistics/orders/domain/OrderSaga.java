package com.logistics.orders.domain;

import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.orders.domain.OrderModels.Status;
import com.logistics.orders.domain.OrderModels.View;

import java.util.UUID;

/** Validates lifecycle events and determines their business effects. */
public final class OrderSaga {
    private OrderSaga() {}

    public enum FollowUp {
        NONE, REQUEST_SHIPMENT, CONSUME_RESERVATION, RELEASE_INVENTORY
    }

    public record Decision(Status status, UUID reservationId, String carrierReference,
                           String reason, FollowUp followUp) {}

    // An acknowledgement of consumption requires no order transition.
    public static Decision decide(View order, UUID reservationId, Envelope event) {
        Status state = order.status();
        Payload payload = event.payload();
        return switch (event.type()) {
            case "InventoryReserved" -> {
                require(state == Status.PENDING, event);
                if (payload.reservationId() == null) {
                    throw new IllegalArgumentException("Missing reservation");
                }
                yield new Decision(Status.SHIPMENT_PENDING, payload.reservationId(), null, null,
                        FollowUp.REQUEST_SHIPMENT);
            }
            case "InventoryRejected" -> {
                require(state == Status.PENDING, event);
                yield new Decision(Status.REJECTED, null, null, payload.reason(), FollowUp.NONE);
            }
            case "ShipmentUncertain" -> {
                require(state == Status.SHIPMENT_PENDING, event);
                yield new Decision(Status.MANUAL_REVIEW, reservationId, null, payload.reason(), FollowUp.NONE);
            }
            case "ShipmentDispatched" -> {
                require(state == Status.SHIPMENT_PENDING || state == Status.MANUAL_REVIEW, event);
                if (payload.carrierReference() == null || payload.carrierReference().isBlank()) {
                    throw new IllegalArgumentException("Missing carrier reference");
                }
                yield new Decision(Status.DISPATCHED, reservationId, payload.carrierReference(), null,
                        FollowUp.CONSUME_RESERVATION);
            }
            case "ShipmentRejected" -> {
                require(state == Status.SHIPMENT_PENDING || state == Status.MANUAL_REVIEW, event);
                yield new Decision(Status.COMPENSATING, reservationId, null, payload.reason(),
                        FollowUp.RELEASE_INVENTORY);
            }
            case "InventoryReleased" -> {
                require(state == Status.COMPENSATING && reservationId.equals(payload.reservationId()), event);
                yield new Decision(Status.CANCELLED, reservationId, null, order.reason(), FollowUp.NONE);
            }
            case "ReservationConsumed" -> {
                require(state == Status.DISPATCHED && reservationId.equals(payload.reservationId()), event);
                yield null;
            }
            default -> throw new IllegalArgumentException("Unknown event " + event.type());
        };
    }

    private static void require(boolean valid, Envelope event) {
        if (!valid) {
            throw new IllegalStateException("Unexpected transition for " + event.type());
        }
    }
}
