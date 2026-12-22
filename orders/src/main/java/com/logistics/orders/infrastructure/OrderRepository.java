package com.logistics.orders.infrastructure;

import com.logistics.orders.domain.OrderModels.Status;
import com.logistics.orders.domain.OrderModels.View;
import com.logistics.orders.domain.OrderSaga.Decision;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class OrderRepository {
    public record OrderRow(View view, String request, UUID reservationId) {}

    private static final RowMapper<View> VIEW = (rs, n) -> new View(
            rs.getObject("id", UUID.class), Status.valueOf(rs.getString("status")),
            rs.getLong("version"), rs.getTimestamp("updated_at").toInstant(),
            rs.getString("carrier_reference"), rs.getString("reason"));
    private static final RowMapper<OrderRow> ORDER = (rs, n) -> new OrderRow(
            VIEW.mapRow(rs, n), rs.getString("request_body"), rs.getObject("reservation_id", UUID.class));

    private final JdbcTemplate jdbc;

    public OrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean insert(UUID id, String key, String canonical) {
        return jdbc.update("""
                INSERT INTO orders(id, idempotency_key, request_body, status, version)
                VALUES (?, ?, ?, 'PENDING', 1) ON CONFLICT (idempotency_key) DO NOTHING
                """, id, key, canonical) == 1;
    }

    public OrderRow findByKey(String key) {
        return jdbc.queryForObject("SELECT * FROM orders WHERE idempotency_key = ?", ORDER, key);
    }

    public View find(UUID id) {
        return jdbc.query("SELECT * FROM orders WHERE id = ?", VIEW, id)
                .stream().findFirst().orElse(null);
    }

    public OrderRow lock(UUID id) {
        return jdbc.query("SELECT * FROM orders WHERE id = ? FOR UPDATE", ORDER, id)
                .stream().findFirst().orElse(null);
    }

    public boolean transition(UUID id, long version, Decision decision) {
        return jdbc.update("""
                UPDATE orders SET status = ?, version = version + 1, reservation_id = ?,
                    carrier_reference = ?, reason = ?, updated_at = now()
                WHERE id = ? AND version = ?
                """, decision.status().name(), decision.reservationId(), decision.carrierReference(),
                decision.reason(), id, version) == 1;
    }
}
