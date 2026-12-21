package com.logistics.inventory;

import com.logistics.messaging.Json;
import com.logistics.messaging.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class InventoryAdapter {
    private final InventoryService inventory;
    private final Json json;

    public InventoryAdapter(InventoryService inventory, Json json) {
        this.inventory = inventory;
        this.json = json;
    }

    @KafkaListener(topics = Topics.INVENTORY_COMMANDS)
    public void receive(ConsumerRecord<String, String> record) {
        inventory.handle(json.envelope(record.key(), record.value()));
    }

    @GetMapping("/inventory")
    public List<InventoryService.Stock> stock() {
        return inventory.stock();
    }

    @GetMapping("/inventory/reservations/{orderId}")
    public ResponseEntity<InventoryService.Reservation> reservation(@PathVariable UUID orderId) {
        return ResponseEntity.ofNullable(inventory.reservation(orderId));
    }
}
