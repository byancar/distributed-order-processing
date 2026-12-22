package com.logistics.orders.presentation;

import com.logistics.orders.application.OrderService;

import com.logistics.messaging.Envelope;
import com.logistics.messaging.Json;
import com.logistics.messaging.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEvents {
    private final Json json;
    private final OrderService orders;

    public OrderEvents(Json json, OrderService orders) {
        this.json = json;
        this.orders = orders;
    }

    @KafkaListener(topics = {Topics.INVENTORY_EVENTS, Topics.SHIPPING_EVENTS})
    public void receive(ConsumerRecord<String, String> record) {
        Envelope event = json.envelope(record.key(), record.value());
        boolean inventory = record.topic().equals(Topics.INVENTORY_EVENTS);
        if (inventory != switch (event.type()) {
            case "InventoryReserved", "InventoryRejected", "InventoryReleased", "ReservationConsumed" -> true;
            default -> false;
        }) {
            throw new IllegalArgumentException("Event on wrong topic");
        }
        orders.handle(event);
    }
}
