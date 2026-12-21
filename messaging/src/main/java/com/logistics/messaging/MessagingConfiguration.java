package com.logistics.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.backoff.BackOffExecution;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Configuration
public class MessagingConfiguration {
    @Bean
    Json json(ObjectMapper mapper) {
        return new Json(mapper);
    }

    @Bean
    TraceContext traceContext(ObjectMapper mapper, Json json) {
        return new TraceContext(mapper, json);
    }

    @Bean
    Outbox outbox(JdbcTemplate jdbc, Json json, MeterRegistry registry) {
        Gauge.builder("outbox.pending", jdbc, db -> db.queryForObject(
                "SELECT count(*) FROM outbox WHERE published_at IS NULL", Long.class))
                .register(registry);
        Gauge.builder("outbox.oldest.seconds", jdbc, db -> db.queryForObject("""
                SELECT coalesce(extract(epoch FROM now() - min(created_at)), 0)
                FROM outbox WHERE published_at IS NULL
                """, Double.class)).register(registry);
        return new Outbox(jdbc, json);
    }

    @Bean
    OutboxRelay outboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka,
                            PlatformTransactionManager manager, ObjectMapper mapper) {
        return new OutboxRelay(jdbc, kafka, new TransactionTemplate(manager), mapper);
    }

    @Bean
    KafkaAdmin.NewTopics topics() {
        List<NewTopic> topics = new ArrayList<>();
        for (String name : Topics.ALL) {
            topics.add(TopicBuilder.name(name).partitions(3).replicas(1).build());
            topics.add(TopicBuilder.name(name + ".DLQ").partitions(3).replicas(1).build());
        }
        return new KafkaAdmin.NewTopics(topics.toArray(NewTopic[]::new));
    }

    @Bean
    DefaultErrorHandler errorHandler(KafkaTemplate<String, String> kafka, MeterRegistry registry) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka,
                (record, error) -> new TopicPartition(record.topic() + ".DLQ", record.partition()));
        recoverer.setFailIfSendResultIsError(true);
        DefaultErrorHandler handler = new DefaultErrorHandler((record, error) -> {
            recoverer.accept(record, error);
            registry.counter("messaging.dead.letters").increment();
        }, () -> new BackOffExecution() {
            private int attempts;
            @Override
            public long nextBackOff() {
                if (attempts == 5) {
                    return STOP;
                }
                long base = 500L << attempts++;
                return ThreadLocalRandom.current().nextLong(base / 2, base + 1);
            }
        });
        handler.addNotRetryableExceptions(IllegalArgumentException.class);
        handler.setRetryListeners((record, exception, attempt) ->
                registry.counter("messaging.failures").increment());
        return handler;
    }
}
