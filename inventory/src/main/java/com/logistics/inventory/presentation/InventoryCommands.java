package com.logistics.inventory.presentation;

import com.logistics.inventory.application.InventoryService;
import com.logistics.messaging.Json;
import com.logistics.messaging.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class InventoryCommands {
    private final InventoryService inventory;
    private final Json json;

    public InventoryCommands(InventoryService inventory, Json json) {
        this.inventory = inventory;
        this.json = json;
    }

    @KafkaListener(topics = Topics.INVENTORY_COMMANDS)
    public void receive(ConsumerRecord<String, String> record) {
        inventory.handle(json.envelope(record.key(), record.value()));
    }
}
