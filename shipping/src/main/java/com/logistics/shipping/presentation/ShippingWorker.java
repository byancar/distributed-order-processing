package com.logistics.shipping.presentation;

import com.logistics.messaging.Json;
import com.logistics.messaging.Topics;
import com.logistics.shipping.application.ShippingJobs;
import com.logistics.shipping.application.ShippingProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ShippingWorker {
    private final ShippingJobs jobs;
    private final ShippingProcessor processor;
    private final Json json;

    public ShippingWorker(ShippingJobs jobs, ShippingProcessor processor, Json json) {
        this.jobs = jobs;
        this.processor = processor;
        this.json = json;
    }

    @KafkaListener(topics = Topics.SHIPPING_COMMANDS)
    public void receive(ConsumerRecord<String, String> record) {
        jobs.accept(json.envelope(record.key(), record.value()));
    }

    @Scheduled(fixedDelayString = "${SHIPPING_DELAY_MS:100}")
    public void poll() {
        processor.poll();
    }
}
