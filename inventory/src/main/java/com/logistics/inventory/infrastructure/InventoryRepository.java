package com.logistics.inventory.infrastructure;

import com.logistics.inventory.domain.InventoryModels.Reservation;
import com.logistics.inventory.domain.InventoryModels.Stock;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class InventoryRepository {
    private static final RowMapper<Reservation> RESERVATION = (rs, n) -> new Reservation(
            rs.getObject("id", UUID.class), rs.getObject("order_id", UUID.class),
            rs.getString("status"), rs.getString("items"));

    private final JdbcTemplate jdbc;

    public InventoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean insertReservation(UUID id, UUID orderId, String items) {
        return jdbc.update("""
                INSERT INTO reservations(id, order_id, status, items)
                VALUES (?, ?, 'HELD', ?) ON CONFLICT (order_id) DO NOTHING
                """, id, orderId, items) == 1;
    }

    public Long lockAvailable(String sku) {
        return jdbc.query("SELECT available FROM stock WHERE sku = ? FOR UPDATE",
                (rs, n) -> rs.getLong(1), sku).stream().findFirst().orElse(null);
    }

    public boolean decrease(String sku, int quantity) {
        return jdbc.update("UPDATE stock SET available = available - ? WHERE sku = ? AND available >= ?",
                quantity, sku, quantity) == 1;
    }

    public void increase(String sku, int quantity) {
        jdbc.update("UPDATE stock SET available = available + ? WHERE sku = ?", quantity, sku);
    }

    public void setStatus(UUID id, String status) {
        jdbc.update("UPDATE reservations SET status = ? WHERE id = ?", status, id);
    }

    public Reservation lockReservation(UUID orderId) {
        return jdbc.query("SELECT * FROM reservations WHERE order_id = ? FOR UPDATE", RESERVATION, orderId)
                .stream().findFirst().orElse(null);
    }

    public List<Stock> stock() {
        return jdbc.query("SELECT sku, available FROM stock ORDER BY sku",
                (rs, n) -> new Stock(rs.getString(1), rs.getLong(2)));
    }

    public Reservation reservation(UUID orderId) {
        return jdbc.query("SELECT * FROM reservations WHERE order_id = ?", RESERVATION, orderId)
                .stream().findFirst().orElse(null);
    }
}
