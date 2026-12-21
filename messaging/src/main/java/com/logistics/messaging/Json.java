package com.logistics.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class Json {
    private final ObjectMapper mapper;

    public Json(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot encode record", ex);
        }
    }

    public <T> T read(String value, Class<T> type) {
        try {
            return mapper.readValue(value, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Invalid JSON", ex);
        }
    }

    public Envelope envelope(String key, String value) {
        Envelope event = read(value, Envelope.class);
        if (event == null || event.messageId() == null || event.orderId() == null
                || !event.orderId().toString().equals(key) || event.type() == null
                || event.schemaVersion() != 1 || event.aggregateVersion() < 1
                || event.correlationId() == null || event.payload() == null || event.occurredAt() == null) {
            throw new IllegalArgumentException("Invalid event envelope");
        }
        return event;
    }
}
