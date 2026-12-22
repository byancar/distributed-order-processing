package com.logistics.orders.infrastructure;

import com.logistics.orders.domain.OrderModels;

import com.logistics.messaging.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.UUID;

@Component
public class OrderCache {
    private static final Logger log = LoggerFactory.getLogger(OrderCache.class);
    private final StringRedisTemplate redis;
    private final Json json;

    public OrderCache(StringRedisTemplate redis, Json json) {
        this.redis = redis;
        this.json = json;
    }

    public OrderModels.View get(UUID id) {
        try {
            String value = redis.opsForValue().get(key(id));
            return value == null ? null : json.read(value, OrderModels.View.class);
        } catch (RuntimeException ex) {
            log.debug("Cache read unavailable", ex);
            return null;
        }
    }

    public void put(OrderModels.View view) {
        try {
            redis.opsForValue().set(key(view.orderId()), json.write(view), Duration.ofSeconds(2));
        } catch (RuntimeException ex) {
            log.debug("Cache write unavailable", ex);
        }
    }

    public void invalidateAfterCommit(UUID id) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    redis.delete(key(id));
                } catch (RuntimeException ex) {
                    log.debug("Cache invalidation unavailable", ex);
                }
            }
        });
    }

    private String key(UUID id) {
        return "order:" + id;
    }
}
