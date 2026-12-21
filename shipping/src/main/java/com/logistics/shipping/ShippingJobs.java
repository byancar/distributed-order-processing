package com.logistics.shipping;

import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.messaging.Outbox;
import com.logistics.messaging.Topics;
import com.logistics.messaging.TraceContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class ShippingJobs {
    public record Job(UUID orderId, String destination, UUID requestId, UUID lease,
                      int attempts, boolean review, String traceContext) {}

    private final JdbcTemplate jdbc;
    private final Outbox outbox;
    private final TraceContext tracing;

    public ShippingJobs(JdbcTemplate jdbc, Outbox outbox, TraceContext tracing) {
        this.jdbc = jdbc;
        this.outbox = outbox;
        this.tracing = tracing;
    }

    @Transactional
    public void accept(Envelope command) {
        if (!command.type().equals("RequestShipment") || command.payload().destination() == null
                || command.payload().destination().isBlank() || command.payload().reservationId() == null) {
            throw new IllegalArgumentException("Invalid shipment command");
        }
        if (!outbox.firstDelivery(command.messageId())) {
            return;
        }
        if (jdbc.update("""
                INSERT INTO shipments(order_id, destination, reservation_id, request_id, trace_context)
                VALUES (?, ?, ?, ?, ?) ON CONFLICT (order_id) DO NOTHING
                """, command.orderId(), command.payload().destination(), command.payload().reservationId(),
                command.messageId(), tracing.capture()) == 0) {
            int same = jdbc.queryForObject("""
                    SELECT count(*) FROM shipments WHERE order_id = ? AND destination = ? AND reservation_id = ?
                    """, Integer.class, command.orderId(), command.payload().destination(),
                    command.payload().reservationId());
            if (same != 1) {
                throw new IllegalArgumentException("Conflicting shipment request");
            }
        }
    }

    @Transactional
    public Job claim() {
        UUID lease = UUID.randomUUID();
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

    @Transactional
    public void complete(Job job, CarrierClient.Result result) {
        String status = result.status();
        if (!status.equals("DISPATCHED") && !status.equals("REJECTED")) {
            throw new IllegalArgumentException("Unknown carrier outcome");
        }
        if (jdbc.update("""
                UPDATE shipments SET status = ?, lease_token = NULL, lease_until = NULL
                WHERE order_id = ? AND lease_token = ?
                """, status, job.orderId(), job.lease()) == 1) {
            publish(job, job.review() ? 3 : 2,
                    status.equals("DISPATCHED") ? "ShipmentDispatched" : "ShipmentRejected",
                    Payload.shipment(result.reference(), result.reason()));
        }
    }

    @Transactional
    public void uncertain(Job job) {
        boolean review = job.review() || job.attempts() >= 5;
        long delay = review ? 30 : (1L << Math.min(job.attempts(), 5))
                + ThreadLocalRandom.current().nextLong(2);
        if (jdbc.update("""
                UPDATE shipments SET status = ?, lease_token = NULL, lease_until = NULL,
                    next_attempt = now() + (? * interval '1 second')
                WHERE order_id = ? AND lease_token = ?
                """, review ? "MANUAL_REVIEW" : "PENDING", delay, job.orderId(), job.lease()) == 1
                && review && !job.review()) {
            publish(job, 2, "ShipmentUncertain", Payload.shipment(null, "CARRIER_OUTCOME_UNKNOWN"));
        }
    }

    private void publish(Job job, long version, String type, Payload payload) {
        outbox.append(Topics.SHIPPING_EVENTS,
                Envelope.create(type, job.orderId(), version, job.requestId(), payload));
    }
}
