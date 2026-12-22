package com.logistics.shipping.application;

import com.logistics.messaging.Envelope;
import com.logistics.messaging.Envelope.Payload;
import com.logistics.messaging.Outbox;
import com.logistics.messaging.Topics;
import com.logistics.messaging.TraceContext;
import com.logistics.shipping.domain.ShippingModels.CarrierResult;
import com.logistics.shipping.domain.ShippingModels.Job;
import com.logistics.shipping.domain.ShippingModels.Retry;
import com.logistics.shipping.infrastructure.ShippingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ShippingJobs {
    private final ShippingRepository repository;
    private final Outbox outbox;
    private final TraceContext tracing;

    public ShippingJobs(ShippingRepository repository, Outbox outbox, TraceContext tracing) {
        this.repository = repository;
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
        if (!repository.insert(command.orderId(), command.payload().destination(), command.payload().reservationId(),
                command.messageId(), tracing.capture())
                && !repository.matches(command.orderId(), command.payload().destination(),
                command.payload().reservationId())) {
            throw new IllegalArgumentException("Conflicting shipment request");
        }
    }

    @Transactional
    public Job claim() {
        return repository.claim(UUID.randomUUID());
    }

    @Transactional
    public void complete(Job job, CarrierResult result) {
        if (!result.definitive()) {
            throw new IllegalArgumentException("Unknown carrier outcome");
        }
        String status = result.status();
        if (repository.complete(job, status)) {
            publish(job, job.review() ? 3 : 2,
                    status.equals("DISPATCHED") ? "ShipmentDispatched" : "ShipmentRejected",
                    Payload.shipment(result.reference(), result.reason()));
        }
    }

    @Transactional
    public void uncertain(Job job) {
        Retry retry = job.retry();
        if (repository.reschedule(job, retry) && retry.review() && !job.review()) {
            publish(job, 2, "ShipmentUncertain", Payload.shipment(null, "CARRIER_OUTCOME_UNKNOWN"));
        }
    }

    private void publish(Job job, long version, String type, Payload payload) {
        outbox.append(Topics.SHIPPING_EVENTS,
                Envelope.create(type, job.orderId(), version, job.requestId(), payload));
    }
}
