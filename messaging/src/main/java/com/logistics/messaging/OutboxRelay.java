package com.logistics.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.concurrent.TimeUnit;

public class OutboxRelay {
    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final TextMapGetter<Map<String, String>> GETTER = new TextMapGetter<>() {
        public Iterable<String> keys(Map<String, String> source) { return source.keySet(); }
        public String get(Map<String, String> source, String key) { return source.get(key); }
    };

    private record Pending(long id, String topic, String key, String body, String trace) {}

    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transactions;
    private final ObjectMapper mapper;

    public OutboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka,
                       TransactionTemplate transactions, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.transactions = transactions;
        this.mapper = mapper;
    }

    @Scheduled(fixedDelayString = "${OUTBOX_DELAY_MS:200}")
    public void poll() {
        try {
            for (int i = 0; i < 100; i++) {
                if (!Boolean.TRUE.equals(transactions.execute(status -> publishOne()))) {
                    return;
                }
            }
        } catch (RuntimeException ex) {
            log.warn("Outbox publication delayed: {}", ex.toString());
        }
    }

    private boolean publishOne() {
        var rows = jdbc.query("""
                SELECT o.id, o.topic, o.order_id, o.body, o.trace_context
                FROM outbox o WHERE o.published_at IS NULL
                  AND NOT EXISTS (SELECT 1 FROM outbox p WHERE p.order_id = o.order_id
                      AND p.id < o.id AND p.published_at IS NULL)
                ORDER BY o.id LIMIT 1 FOR UPDATE OF o SKIP LOCKED
                """, (rs, n) -> new Pending(rs.getLong(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5)));
        if (rows.isEmpty()) {
            return false;
        }
        Pending pending = rows.getFirst();
        try {
            Map<String, String> trace = mapper.readValue(pending.trace(), new TypeReference<>() {});
            Context parent = GlobalOpenTelemetry.getPropagators().getTextMapPropagator()
                    .extract(Context.root(), trace, GETTER);
            try (Scope ignored = parent.makeCurrent()) {
                kafka.send(pending.topic(), pending.key(), pending.body()).get(15, TimeUnit.SECONDS);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Relay interrupted", ex);
        } catch (Exception ex) {
            throw new IllegalStateException("Broker acknowledgement failed", ex);
        }
        jdbc.update("UPDATE outbox SET published_at = now() WHERE id = ? ", pending.id());
        return true;
    }
}
