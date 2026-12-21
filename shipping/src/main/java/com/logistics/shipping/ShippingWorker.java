package com.logistics.shipping;

import com.logistics.messaging.Json;
import com.logistics.messaging.Topics;
import com.logistics.messaging.TraceContext;
import io.opentelemetry.context.Scope;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ShippingWorker {
    private static final Logger log = LoggerFactory.getLogger(ShippingWorker.class);
    private final ShippingJobs jobs;
    private final CarrierClient carrier;
    private final Json json;
    private final TraceContext tracing;

    public ShippingWorker(ShippingJobs jobs, CarrierClient carrier, Json json, TraceContext tracing) {
        this.jobs = jobs;
        this.carrier = carrier;
        this.json = json;
        this.tracing = tracing;
    }

    @KafkaListener(topics = Topics.SHIPPING_COMMANDS)
    public void receive(ConsumerRecord<String, String> record) {
        jobs.accept(json.envelope(record.key(), record.value()));
    }

    @Scheduled(fixedDelayString = "${SHIPPING_DELAY_MS:100}")
    public void poll() {
        for (int i = 0; i < 30; i++) {
            ShippingJobs.Job job = jobs.claim();
            if (job == null) {
                return;
            }
            try (Scope ignored = tracing.restore(job.traceContext()).makeCurrent()) {
                CarrierClient.Result outcome;
                try {
                    outcome = carrier.reconcileOrSubmit(job.orderId(), job.destination());
                } catch (RuntimeException ex) {
                    log.warn("Carrier lookup/submit uncertain for order {}: {}", job.orderId(), ex.toString());
                    jobs.uncertain(job);
                    continue;
                }
                jobs.complete(job, outcome);
            }
        }
    }
}
