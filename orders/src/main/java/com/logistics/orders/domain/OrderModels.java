package com.logistics.orders.domain;

import com.logistics.messaging.Envelope.Item;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

public final class OrderModels {
    private OrderModels() {}

    public record Request(List<Item> items, String destination) {
        public Request normalized() {
            if (items == null || items.isEmpty() || items.size() > 100
                    || destination == null || destination.isBlank() || destination.length() > 200) {
                throw new IllegalArgumentException("Provide a destination and 1-100 items");
            }
            var quantities = new TreeMap<String, Integer>();
            for (Item item : items) {
                if (item == null || item.sku() == null || !item.sku().matches("[A-Z0-9_-]{1,64}")
                        || item.quantity() < 1 || item.quantity() > 1000000) {
                    throw new IllegalArgumentException("Invalid SKU or quantity");
                }
                int total = quantities.merge(item.sku(), item.quantity(), Integer::sum);
                if (total > 1000000) {
                    throw new IllegalArgumentException("Total quantity per SKU exceeds limit");
                }
            }
            List<Item> canonical = new ArrayList<>();
            quantities.forEach((sku, qty) -> canonical.add(new Item(sku, qty)));
            return new Request(List.copyOf(canonical), destination.strip());
        }
    }

    public enum Status {
        PENDING, SHIPMENT_PENDING, REJECTED, COMPENSATING, CANCELLED, DISPATCHED, MANUAL_REVIEW
    }

    public record Accepted(UUID orderId, Status status) {}
    public record View(UUID orderId, Status status, long version, Instant updatedAt,
                       String carrierReference, String reason) {}
}
