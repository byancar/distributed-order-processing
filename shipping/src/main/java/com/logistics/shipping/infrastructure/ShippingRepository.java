package com.logistics.shipping.infrastructure;

import com.logistics.shipping.domain.ShippingModels.Job;
import com.logistics.shipping.domain.ShippingModels.Retry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class ShippingRepository {
    private final JdbcTemplate jdbc;

    public ShippingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean insert(UUID orderId, String destination, UUID reservationId, UUID requestId, String traceContext) {
        return jdbc.update("""
                INSERT INTO shipments(order_id, destination, reservation_id, request_id, trace_context)
                VALUES (?, ?, ?, ?, ?) ON CONFLICT (order_id) DO NOTHING
                """, orderId, destination, reservationId, requestId, traceContext) == 1;
    }

    public boolean matches(UUID orderId, String destination, UUID reservationId) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM shipments WHERE order_id = ? AND destination = ? AND reservation_id = ?
                """, Integer.class, orderId, destination, reservationId) == 1;
    }

    public Job claim(UUID lease) {
        return jdbc.query("""
                WITH next AS (
                    SELECT order_id FROM shipments
                    WHERE status IN ('PENDING', 'MANUAL_REVIEW') AND next_attempt <= now()
                      AND (lease_until IS NULL OR lease_until < now())
                    ORDER BY next_attempt, order_id LIMIT 1 FOR UPDATE SKIP LOCKED
                )
                UPDATE shipments s SET lease_token = ?, lease_until = now() + interval '30 seconds',
                    attempts = attempts + 1
                FROM next WHERE s.order_id = next.order_id
                RETURNING s.order_id, destination, request_id, attempts, status, trace_context
                """, (rs, n) -> new Job(rs.getObject(1, UUID.class), rs.getString(2),
                rs.getObject(3, UUID.class), lease, rs.getInt(4),
                rs.getString(5).equals("MANUAL_REVIEW"), rs.getString(6)), lease)
                .stream().findFirst().orElse(null);
    }

    public boolean complete(Job job, String status) {
        return jdbc.update("""
                UPDATE shipments SET status = ?, lease_token = NULL, lease_until = NULL
                WHERE order_id = ? AND lease_token = ?
                """, status, job.orderId(), job.lease()) == 1;
    }

    public boolean reschedule(Job job, Retry retry) {
        return jdbc.update("""
                UPDATE shipments SET status = ?, lease_token = NULL, lease_until = NULL,
                    next_attempt = now() + (? * interval '1 second')
                WHERE order_id = ? AND lease_token = ?
                """, retry.status(), retry.delaySeconds(), job.orderId(), job.lease()) == 1;
    }
}
