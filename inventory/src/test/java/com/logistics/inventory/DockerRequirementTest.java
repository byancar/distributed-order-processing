package com.logistics.inventory;

import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;

import static org.assertj.core.api.Assertions.assertThat;

class DockerRequirementTest {
    @Test
    void dockerMustBeAvailableWhenRequired() {
        if ("true".equalsIgnoreCase(System.getenv("REQUIRE_DOCKER_TESTS"))) {
            assertThat(DockerClientFactory.instance().isDockerAvailable()).isTrue();
        }
    }
}
