package com.logistics.carrier.infrastructure;

import com.logistics.carrier.domain.CarrierModels.Shipment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class CarrierRepository {
    private final JdbcTemplate jdbc;

    public CarrierRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean insert(UUID reference, String destination, Shipment shipment) {
        return jdbc.update("""
                INSERT INTO carrier_shipments(reference, destination, status, reason)
                VALUES (?, ?, ?, ?) ON CONFLICT (reference) DO NOTHING
                """, reference, destination, shipment.status(), shipment.reason()) == 1;
    }

    public String destination(UUID reference) {
        return jdbc.queryForObject("SELECT destination FROM carrier_shipments WHERE reference = ?",
                String.class, reference);
    }

    public Shipment find(UUID reference) {
        return jdbc.query("SELECT reference, status, reason FROM carrier_shipments WHERE reference = ?",
                (rs, n) -> new Shipment(rs.getString(1), rs.getString(2), rs.getString(3)), reference)
                .stream().findFirst().orElse(null);
    }
}
