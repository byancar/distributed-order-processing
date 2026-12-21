package com.logistics.messaging;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.context.Context;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class Outbox {
    private final JdbcTemplate jdbc;
    private final Json json;

    public Outbox(JdbcTemplate jdbc, Json json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public void append(String topic, Envelope event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Outbox requires a business transaction");
        }
        Map<String, String> trace = new HashMap<>();
        GlobalOpenTelemetry.getPropagators().getTextMapPropagator()
                .inject(Context.current(), trace, Map::put);
        jdbc.update("""
                INSERT INTO outbox(message_id, order_id, topic, body, trace_context)
                VALUES (?, ?, ?, ?, ?)
                """, event.messageId(), event.orderId(), topic, json.write(event), json.write(trace));
    }

    public boolean firstDelivery(UUID messageId) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Deduplication requires a business transaction");
        }
        return jdbc.update("INSERT INTO processed_events(message_id) VALUES (?) ON CONFLICT DO NOTHING",
                messageId) == 1;
    }
}
