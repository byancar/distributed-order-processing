package com.logistics.inventory.domain;

import com.logistics.messaging.Envelope.Item;

import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;

public final class InventoryModels {
    private InventoryModels() {}

    public record Stock(String sku, long available) {}

    public record Reservation(UUID id, UUID orderId, String status, String items) {
        public boolean shouldFinish(UUID expectedId, String target) {
            if (!id.equals(expectedId)) {
                throw new IllegalArgumentException("Reservation ID mismatch");
            }
            if (status.equals(target)) {
                return false;
            }
            if (!status.equals("HELD")) {
                throw new IllegalArgumentException("Reservation is " + status);
            }
            return true;
        }
    }

    public static SortedMap<String, Integer> quantities(List<Item> items) {
        if (items == null || items.isEmpty() || items.size() > 100) {
            throw new IllegalArgumentException("Missing inventory items");
        }
        var quantities = new TreeMap<String, Integer>();
        for (Item item : items) {
            if (item == null || item.sku() == null || !item.sku().matches("[A-Z0-9_-]{1,64}")
                    || item.quantity() < 1 || item.quantity() > 1000000
                    || quantities.putIfAbsent(item.sku(), item.quantity()) != null) {
                throw new IllegalArgumentException("Invalid inventory items");
            }
        }
        return quantities;
    }
}
