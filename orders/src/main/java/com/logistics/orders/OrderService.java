package com.logistics.orders;

import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.messaging.Json;
import com.logistics.messaging.Outbox;
import com.logistics.messaging.Topics;
import com.logistics.orders.OrderModels.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Coordinates the dispatch Saga through durable order transitions and the transactional outbox.
 * Cached order views are used only for status queries.
 */
@Service
public class OrderService {
    private record OrderRow(View view, String request, UUID reservationId) {}

    private static final RowMapper<View> VIEW = (rs, n) -> new View(
            rs.getObject("id", UUID.class), Status.valueOf(rs.getString("status")),
            rs.getLong("version"), rs.getTimestamp("updated_at").toInstant(),
            rs.getString("carrier_reference"), rs.getString("reason"));

    private final JdbcTemplate jdbc;
    private final Json json;
    private final Outbox outbox;
    private final OrderCache cache;

    public OrderService(JdbcTemplate jdbc, Json json, Outbox outbox, OrderCache cache) {
        this.jdbc = jdbc;
        this.json = json;
        this.outbox = outbox;
        this.cache = cache;
    }

    @Transactional
    public Accepted submit(String key, Request input) {
        if (key == null || key.isBlank() || key.length() > 200) {
            throw new IllegalArgumentException("Idempotency-Key must contain 1-200 characters");
        }
        Request request = input.normalized();
        String canonical = json.write(request);
        UUID id = UUID.randomUUID();
        int inserted = jdbc.update("""
                INSERT INTO orders(id, idempotency_key, request_body, status, version)
                VALUES (?, ?, ?, 'PENDING', 1) ON CONFLICT (idempotency_key) DO NOTHING
                """, id, key, canonical);
        if (inserted == 0) {
            var existing = jdbc.queryForObject("SELECT * FROM orders WHERE idempotency_key = ?",
                    (rs, n) -> new OrderRow(VIEW.mapRow(rs, n), rs.getString("request_body"),
                            rs.getObject("reservation_id", UUID.class)), key);
            if (!existing.request().equals(canonical)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency key already used");
            }
            return new Accepted(existing.view().orderId(), Status.PENDING);
        }
        outbox.append(Topics.INVENTORY_COMMANDS, Envelope.create("ReserveInventory", id, 1, null,
                new Payload(request.items(), null, null, null, null)));
        return new Accepted(id, Status.PENDING);
    }

    public View get(UUID id) {
        View cached = cache.get(id);
        if (cached != null) {
            return cached;
        }
        View view = jdbc.query("SELECT * FROM orders WHERE id = ?", VIEW, id).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown order"));
        cache.put(view);
        return view;
    }

    @Transactional
    public void handle(Envelope event) {
        if (!outbox.firstDelivery(event.messageId())) {
            return;
        }
        OrderRow order = jdbc.query("SELECT * FROM orders WHERE id = ? FOR UPDATE",
                (rs, n) -> new OrderRow(VIEW.mapRow(rs, n), rs.getString("request_body"),
                        rs.getObject("reservation_id", UUID.class)), event.orderId())
                .stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown order"));
        Status state = order.view().status();
        Payload payload = event.payload();
        switch (event.type()) {
            case "InventoryReserved" -> {
                require(state == Status.PENDING, event);
                if (payload.reservationId() == null) {
                    throw new IllegalArgumentException("Missing reservation");
                }
                Request request = json.read(order.request(), Request.class);
                transition(order, event, Status.SHIPMENT_PENDING, payload.reservationId(), null, null);
                command(order, event, Topics.SHIPPING_COMMANDS, "RequestShipment",
                        new Payload(null, request.destination(), payload.reservationId(), null, null));
            }
            case "InventoryRejected" -> {
                require(state == Status.PENDING, event);
                transition(order, event, Status.REJECTED, null, null, payload.reason());
            }
            case "ShipmentUncertain" -> {
                require(state == Status.SHIPMENT_PENDING, event);
                transition(order, event, Status.MANUAL_REVIEW, order.reservationId(), null, payload.reason());
            }
            case "ShipmentDispatched" -> {
                require(state == Status.SHIPMENT_PENDING || state == Status.MANUAL_REVIEW, event);
                if (payload.carrierReference() == null || payload.carrierReference().isBlank()) {
                    throw new IllegalArgumentException("Missing carrier reference");
                }
                transition(order, event, Status.DISPATCHED, order.reservationId(), payload.carrierReference(), null);
                command(order, event, Topics.INVENTORY_COMMANDS, "ConsumeReservation",
                        Payload.reservation(order.reservationId(), null));
            }
            case "ShipmentRejected" -> {
                require(state == Status.SHIPMENT_PENDING || state == Status.MANUAL_REVIEW, event);
                transition(order, event, Status.COMPENSATING, order.reservationId(), null, payload.reason());
                command(order, event, Topics.INVENTORY_COMMANDS, "ReleaseInventory",
                        Payload.reservation(order.reservationId(), null));
            }
            case "InventoryReleased" -> {
                require(state == Status.COMPENSATING && order.reservationId().equals(payload.reservationId()), event);
                transition(order, event, Status.CANCELLED, order.reservationId(), null, order.view().reason());
            }
            case "ReservationConsumed" -> require(state == Status.DISPATCHED
                    && order.reservationId().equals(payload.reservationId()), event);
            default -> throw new IllegalArgumentException("Unknown event " + event.type());
        }
    }

    private void transition(OrderRow order, Envelope cause, Status status, UUID reservation,
                            String reference, String reason) {
        int changed = jdbc.update("""
                UPDATE orders SET status = ?, version = version + 1, reservation_id = ?,
                    carrier_reference = ?, reason = ?, updated_at = now()
                WHERE id = ? AND version = ?
                """, status.name(), reservation, reference, reason, cause.orderId(), order.view().version());
        if (changed != 1) {
            throw new IllegalStateException("Concurrent transition");
        }
        cache.invalidateAfterCommit(cause.orderId());
    }

    private void command(OrderRow order, Envelope event, String topic, String type, Payload payload) {
        outbox.append(topic, Envelope.create(type, event.orderId(), order.view().version() + 1,
                event.messageId(), payload));
    }

    private void require(boolean valid, Envelope event) {
        if (!valid) {
            throw new IllegalStateException("Unexpected transition for " + event.type());
        }
    }
}
