package com.logistics.shipping.domain;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ShippingModels {
    private ShippingModels() {}

    public record CarrierResult(String reference, String status, String reason) {
        public boolean definitive() {
            return "DISPATCHED".equals(status) || "REJECTED".equals(status);
        }
    }

    public record Job(UUID orderId, String destination, UUID requestId, UUID lease,
                      int attempts, boolean review, String traceContext) {
        public Retry retry() {
            boolean needsReview = review || attempts >= 5;
            long delay = needsReview ? 30 : (1L << Math.min(attempts, 5))
                    + ThreadLocalRandom.current().nextLong(2);
            return new Retry(needsReview, delay);
        }
    }

    public record Retry(boolean review, long delaySeconds) {
        public String status() {
            return review ? "MANUAL_REVIEW" : "PENDING";
        }
    }
}
