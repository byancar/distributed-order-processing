package com.logistics.shipping.application;

import com.logistics.messaging.TraceContext;
import com.logistics.shipping.domain.ShippingModels.CarrierResult;
import com.logistics.shipping.domain.ShippingModels.Job;
import com.logistics.shipping.infrastructure.CarrierClient;
import io.opentelemetry.context.Scope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ShippingProcessor {
    private static final Logger log = LoggerFactory.getLogger(ShippingProcessor.class);
    private final ShippingJobs jobs;
    private final CarrierClient carrier;
    private final TraceContext tracing;

    public ShippingProcessor(ShippingJobs jobs, CarrierClient carrier, TraceContext tracing) {
        this.jobs = jobs;
        this.carrier = carrier;
        this.tracing = tracing;
    }

    public void poll() {
        for (int i = 0; i < 30; i++) {
            Job job = jobs.claim();
            if (job == null) {
                return;
            }
            try (Scope ignored = tracing.restore(job.traceContext()).makeCurrent()) {
                CarrierResult outcome;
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
