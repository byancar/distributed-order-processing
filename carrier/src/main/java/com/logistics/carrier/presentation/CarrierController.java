package com.logistics.carrier.presentation;

import com.logistics.carrier.application.CarrierService;
import com.logistics.carrier.domain.CarrierModels.Shipment;
import com.logistics.carrier.domain.CarrierModels.Submission;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/shipments")
public class CarrierController {
    public record Request(String destination) {}

    private final CarrierService service;

    public CarrierController(CarrierService service) {
        this.service = service;
    }

    @PutMapping("/{reference}")
    public Shipment submit(@PathVariable UUID reference, @RequestBody Request request)
            throws InterruptedException {
        Submission submission;
        try {
            submission = service.submit(reference, request.destination());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (CarrierService.ReferenceConflict ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
        // Commit the outcome before simulating the lost HTTP response.
        if (submission.first() && "LOST_RESPONSE".equals(request.destination())) {
            Thread.sleep(4000);
        }
        return submission.shipment();
    }

    @GetMapping("/{reference}")
    public Shipment get(@PathVariable UUID reference) {
        try {
            return service.get(reference);
        } catch (CarrierService.UnknownShipment ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
