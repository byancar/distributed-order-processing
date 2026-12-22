package com.logistics.inventory.application;

import com.logistics.inventory.domain.InventoryModels;
import com.logistics.inventory.domain.InventoryModels.Reservation;
import com.logistics.inventory.domain.InventoryModels.Stock;
import com.logistics.inventory.infrastructure.InventoryRepository;
import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Item;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.messaging.Json;
import com.logistics.messaging.Outbox;
import com.logistics.messaging.Topics;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class InventoryService {
    private final InventoryRepository repository;
    private final Json json;
    private final Outbox outbox;
    private final MeterRegistry metrics;

    public InventoryService(InventoryRepository repository, Json json, Outbox outbox, MeterRegistry metrics) {
        this.repository = repository;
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
        var quantities = InventoryModels.quantities(command.payload().items());
        UUID reservationId = UUID.randomUUID();
        String canonical = json.write(quantities.entrySet().stream()
                .map(e -> new Item(e.getKey(), e.getValue())).toList());
        if (!repository.insertReservation(reservationId, command.orderId(), canonical)) {
            if (!reservation(command.orderId()).items().equals(canonical)) {
                throw new IllegalArgumentException("Conflicting reservation payload");
            }
            return;
        }

        // Acquire locks in SKU order. Check the entire basket before changing any stock.
        boolean enough = true;
        for (var line : quantities.entrySet()) {
            Long available = repository.lockAvailable(line.getKey());
            if (available == null || available < line.getValue()) {
                enough = false;
                break;
            }
        }
        if (!enough) {
            repository.setStatus(reservationId, "REJECTED");
            metrics.counter("inventory.rejected").increment();
            reply(command, 1, "InventoryRejected", Payload.reservation(reservationId, "INSUFFICIENT_STOCK"));
            return;
        }
        for (var line : quantities.entrySet()) {
            if (!repository.decrease(line.getKey(), line.getValue())) {
                throw new IllegalStateException("Stock changed while locked");
            }
        }
        reply(command, 1, "InventoryReserved", Payload.reservation(reservationId, null));
    }

    private void finish(Envelope command, boolean consume) {
        Reservation reservation = repository.lockReservation(command.orderId());
        if (reservation == null) {
            throw new IllegalStateException("Reservation not found");
        }
        String target = consume ? "CONSUMED" : "RELEASED";
        if (!reservation.shouldFinish(command.payload().reservationId(), target)) {
            return;
        }
        if (!consume) {
            Item[] items = json.read(reservation.items(), Item[].class);
            for (Item item : items) {
                repository.increase(item.sku(), item.quantity());
            }
        }
        repository.setStatus(reservation.id(), target);
        reply(command, 2, consume ? "ReservationConsumed" : "InventoryReleased",
                Payload.reservation(reservation.id(), null));
    }

    private void reply(Envelope command, long version, String type, Payload payload) {
        outbox.append(Topics.INVENTORY_EVENTS, Envelope.create(type, command.orderId(), version,
                command.messageId(), payload));
    }

    public List<Stock> stock() {
        return repository.stock();
    }

    public Reservation reservation(UUID orderId) {
        return repository.reservation(orderId);
    }
}
