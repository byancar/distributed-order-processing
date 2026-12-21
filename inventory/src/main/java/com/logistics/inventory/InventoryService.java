package com.logistics.inventory;

import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Item;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.messaging.Json;
import com.logistics.messaging.Outbox;
import com.logistics.messaging.Topics;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class InventoryService {
    public record Stock(String sku, long available) {}
    public record Reservation(UUID id, UUID orderId, String status, String items) {}

    private final JdbcTemplate jdbc;
    private final Json json;
    private final Outbox outbox;
    private final MeterRegistry metrics;

    public InventoryService(JdbcTemplate jdbc, Json json, Outbox outbox, MeterRegistry metrics) {
        this.jdbc = jdbc;
        this.json = json;
        this.outbox = outbox;
        this.metrics = metrics;
    }

    @Transactional
    public void handle(Envelope command) {
        if (!outbox.firstDelivery(command.messageId())) {
            return;
        }
        switch (command.type()) {
            case "ReserveInventory" -> reserve(command);
            case "ReleaseInventory" -> finish(command, false);
            case "ConsumeReservation" -> finish(command, true);
            default -> throw new IllegalArgumentException("Unknown inventory command");
        }
    }

    private void reserve(Envelope command) {
        List<Item> items = command.payload().items();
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
        UUID reservationId = UUID.randomUUID();
        String canonical = json.write(quantities.entrySet().stream()
                .map(e -> new Item(e.getKey(), e.getValue())).toList());
        if (jdbc.update("""
                INSERT INTO reservations(id, order_id, status, items)
                VALUES (?, ?, 'HELD', ?) ON CONFLICT (order_id) DO NOTHING
                """, reservationId, command.orderId(), canonical) == 0) {
            if (!reservation(command.orderId()).items().equals(canonical)) {
                throw new IllegalArgumentException("Conflicting reservation payload");
            }
            return;
        }

        // Acquire locks in SKU order. Check the entire basket before changing any stock.
        boolean enough = true;
        for (var line : quantities.entrySet()) {
            var available = jdbc.query("SELECT available FROM stock WHERE sku = ? FOR UPDATE",
                    (rs, n) -> rs.getLong(1), line.getKey());
            if (available.isEmpty() || available.getFirst() < line.getValue()) {
                enough = false;
                break;
            }
        }
        if (!enough) {
            jdbc.update("UPDATE reservations SET status = 'REJECTED' WHERE id = ?", reservationId);
            metrics.counter("inventory.rejected").increment();
            reply(command, 1, "InventoryRejected", Payload.reservation(reservationId, "INSUFFICIENT_STOCK"));
            return;
        }
        for (var line : quantities.entrySet()) {
            if (jdbc.update("UPDATE stock SET available = available - ? WHERE sku = ? AND available >= ?",
                    line.getValue(), line.getKey(), line.getValue()) != 1) {
                throw new IllegalStateException("Stock changed while locked");
            }
        }
        reply(command, 1, "InventoryReserved", Payload.reservation(reservationId, null));
    }

    private void finish(Envelope command, boolean consume) {
        Reservation reservation = jdbc.query("SELECT * FROM reservations WHERE order_id = ? FOR UPDATE",
                (rs, n) -> new Reservation(rs.getObject("id", UUID.class), rs.getObject("order_id", UUID.class),
                        rs.getString("status"), rs.getString("items")), command.orderId())
                .stream().findFirst().orElseThrow(() -> new IllegalStateException("Reservation not found"));
        if (!reservation.id().equals(command.payload().reservationId())) {
            throw new IllegalArgumentException("Reservation ID mismatch");
        }
        String target = consume ? "CONSUMED" : "RELEASED";
        if (reservation.status().equals(target)) {
            return;
        }
        if (!reservation.status().equals("HELD")) {
            throw new IllegalArgumentException("Reservation is " + reservation.status());
        }
        if (!consume) {
            Item[] items = json.read(reservation.items(), Item[].class);
            for (Item item : items) {
                jdbc.update("UPDATE stock SET available = available + ? WHERE sku = ?",
                        item.quantity(), item.sku());
            }
        }
        jdbc.update("UPDATE reservations SET status = ? WHERE id = ?", target, reservation.id());
        reply(command, 2, consume ? "ReservationConsumed" : "InventoryReleased",
                Payload.reservation(reservation.id(), null));
    }

    private void reply(Envelope command, long version, String type, Payload payload) {
        outbox.append(Topics.INVENTORY_EVENTS, Envelope.create(type, command.orderId(), version,
                command.messageId(), payload));
    }

    public List<Stock> stock() {
        return jdbc.query("SELECT sku, available FROM stock ORDER BY sku",
                (rs, n) -> new Stock(rs.getString(1), rs.getLong(2)));
    }

    public Reservation reservation(UUID orderId) {
        return jdbc.query("SELECT * FROM reservations WHERE order_id = ?",
                (rs, n) -> new Reservation(rs.getObject("id", UUID.class), rs.getObject("order_id", UUID.class),
                        rs.getString("status"), rs.getString("items")), orderId)
                .stream().findFirst().orElse(null);
    }
}
