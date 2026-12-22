package com.logistics.shipping;

import com.logistics.shipping.domain.ShippingModels.Job;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ShippingModelsTest {
    @Test
    void usesExponentialBackoffUntilReviewThreshold() {
        var retry = job(4, false).retry();
        assertThat(retry.status()).isEqualTo("PENDING");
        assertThat(retry.delaySeconds()).isBetween(16L, 17L);

        var review = job(5, false).retry();
        assertThat(review.status()).isEqualTo("MANUAL_REVIEW");
        assertThat(review.delaySeconds()).isEqualTo(30);
        assertThat(job(6, true).retry()).isEqualTo(review);
    }

    private Job job(int attempts, boolean review) {
        return new Job(UUID.randomUUID(), "DEPOT", UUID.randomUUID(), UUID.randomUUID(), attempts, review, null);
    }
}
