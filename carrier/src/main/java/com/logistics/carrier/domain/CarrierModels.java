package com.logistics.carrier.domain;

import java.util.UUID;

public final class CarrierModels {
    private CarrierModels() {}

    public record Shipment(String reference, String status, String reason) {
        public static Shipment forDestination(UUID reference, String destination) {
            if (destination == null || destination.isBlank() || destination.length() > 200) {
                throw new IllegalArgumentException("Invalid destination");
            }
            boolean rejected = destination.equals("REFUSE");
            return new Shipment(reference.toString(), rejected ? "REJECTED" : "DISPATCHED",
                    rejected ? "DESTINATION_REFUSED" : null);
        }
    }

    public record Submission(Shipment shipment, boolean first) {}
}
