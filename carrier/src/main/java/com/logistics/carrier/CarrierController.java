package com.logistics.carrier;

import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/shipments")
public class CarrierController {
    public record Request(String destination) {}

    private final CarrierStore store;

    public CarrierController(CarrierStore store) {
        this.store = store;
    }

    @PutMapping("/{reference}")
    public CarrierStore.Shipment submit(@PathVariable UUID reference, @RequestBody Request request)
            throws InterruptedException {
        CarrierStore.Submission submission = store.submit(reference, request.destination());
        // Commit the outcome before simulating the lost HTTP response.
        if (submission.first() && "LOST_RESPONSE".equals(request.destination())) {
            Thread.sleep(4000);
        }
        return submission.shipment();
    }

    @GetMapping("/{reference}")
    public CarrierStore.Shipment get(@PathVariable UUID reference) {
        return store.get(reference);
    }
}
