package com.logistics.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Envelope(UUID messageId, String type, int schemaVersion, long aggregateVersion,
                       UUID orderId, UUID correlationId, UUID causationId, Instant occurredAt,
                       Payload payload) {
    public record Item(String sku, int quantity) {}
    public record Payload(List<Item> items, String destination, UUID reservationId,
                          String carrierReference, String reason) {
        public static Payload reservation(UUID id, String reason) {
            return new Payload(null, null, id, null, reason);
        }
        public static Payload shipment(String reference, String reason) {
            return new Payload(null, null, null, reference, reason);
        }
    }

    public static Envelope create(String type, UUID orderId, long version, UUID cause, Payload payload) {
        return new Envelope(UUID.randomUUID(), type, 1, version, orderId, orderId, cause, Instant.now(), payload);
    }
}
