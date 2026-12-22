package com.logistics.orders.application;

import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.messaging.Json;
import com.logistics.messaging.Outbox;
import com.logistics.messaging.Topics;
import com.logistics.orders.domain.OrderModels.*;
import com.logistics.orders.domain.OrderSaga;
import com.logistics.orders.domain.OrderSaga.Decision;
import com.logistics.orders.infrastructure.OrderCache;
import com.logistics.orders.infrastructure.OrderRepository;
import com.logistics.orders.infrastructure.OrderRepository.OrderRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Coordinates durable order transitions and the transactional outbox. */
@Service
public class OrderService {
    public static final class IdempotencyConflict extends RuntimeException {
        public IdempotencyConflict() {
            super("Idempotency key already used");
        }
    }

    public static final class UnknownOrder extends RuntimeException {
        public UnknownOrder() {
            super("Unknown order");
        }
    }

    private final OrderRepository repository;
    private final Json json;
    private final Outbox outbox;
    private final OrderCache cache;

    public OrderService(OrderRepository repository, Json json, Outbox outbox, OrderCache cache) {
        this.repository = repository;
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
        if (!repository.insert(id, key, canonical)) {
            OrderRow existing = repository.findByKey(key);
            if (!existing.request().equals(canonical)) {
                throw new IdempotencyConflict();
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
        View view = repository.find(id);
        if (view == null) {
            throw new UnknownOrder();
        }
        cache.put(view);
        return view;
    }

    @Transactional
    public void handle(Envelope event) {
        if (!outbox.firstDelivery(event.messageId())) {
            return;
        }
        OrderRow order = repository.lock(event.orderId());
        if (order == null) {
            throw new IllegalArgumentException("Unknown order");
        }
        Decision decision = OrderSaga.decide(order.view(), order.reservationId(), event);
        if (decision == null) {
            return;
        }
        if (!repository.transition(event.orderId(), order.view().version(), decision)) {
            throw new IllegalStateException("Concurrent transition");
        }
        cache.invalidateAfterCommit(event.orderId());

        switch (decision.followUp()) {
            case REQUEST_SHIPMENT -> {
                Request request = json.read(order.request(), Request.class);
                command(order, event, Topics.SHIPPING_COMMANDS, "RequestShipment",
                        new Payload(null, request.destination(), decision.reservationId(), null, null));
            }
            case CONSUME_RESERVATION -> command(order, event, Topics.INVENTORY_COMMANDS, "ConsumeReservation",
                    Payload.reservation(decision.reservationId(), null));
            case RELEASE_INVENTORY -> command(order, event, Topics.INVENTORY_COMMANDS, "ReleaseInventory",
                    Payload.reservation(decision.reservationId(), null));
            case NONE -> { }
        }
    }

    private void command(OrderRow order, Envelope event, String topic, String type, Payload payload) {
        outbox.append(topic, Envelope.create(type, event.orderId(), order.view().version() + 1,
                event.messageId(), payload));
    }
}
