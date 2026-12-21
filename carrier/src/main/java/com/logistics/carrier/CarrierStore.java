package com.logistics.carrier;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class CarrierStore {
    public record Shipment(String reference, String status, String reason) {}
    public record Submission(Shipment shipment, boolean first) {}

    private final JdbcTemplate jdbc;

    public CarrierStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Submission submit(UUID reference, String destination) {
        if (destination == null || destination.isBlank() || destination.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid destination");
        }
        boolean reject = destination.equals("REFUSE");
        boolean first = jdbc.update("""
                INSERT INTO carrier_shipments(reference, destination, status, reason)
                VALUES (?, ?, ?, ?) ON CONFLICT (reference) DO NOTHING
                """, reference, destination, reject ? "REJECTED" : "DISPATCHED",
                reject ? "DESTINATION_REFUSED" : null) == 1;
        String stored = jdbc.queryForObject("SELECT destination FROM carrier_shipments WHERE reference = ?",
                String.class, reference);
        if (!destination.equals(stored)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reference already used");
        }
        return new Submission(get(reference), first);
    }

    public Shipment get(UUID reference) {
        return jdbc.query("SELECT reference, status, reason FROM carrier_shipments WHERE reference = ?",
                (rs, n) -> new Shipment(rs.getString(1), rs.getString(2), rs.getString(3)), reference)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
