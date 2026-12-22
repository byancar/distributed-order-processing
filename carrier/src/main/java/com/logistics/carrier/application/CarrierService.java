package com.logistics.carrier.application;

import com.logistics.carrier.domain.CarrierModels.Shipment;
import com.logistics.carrier.domain.CarrierModels.Submission;
import com.logistics.carrier.infrastructure.CarrierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CarrierService {
    public static final class ReferenceConflict extends RuntimeException {
        public ReferenceConflict() {
            super("Reference already used");
        }
    }

    public static final class UnknownShipment extends RuntimeException {}

    private final CarrierRepository repository;

    public CarrierService(CarrierRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Submission submit(UUID reference, String destination) {
        Shipment outcome = Shipment.forDestination(reference, destination);
        boolean first = repository.insert(reference, destination, outcome);
        if (!destination.equals(repository.destination(reference))) {
            throw new ReferenceConflict();
        }
        return new Submission(get(reference), first);
    }

    public Shipment get(UUID reference) {
        Shipment shipment = repository.find(reference);
        if (shipment == null) {
            throw new UnknownShipment();
        }
        return shipment;
    }
}
