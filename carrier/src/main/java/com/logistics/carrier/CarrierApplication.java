package com.logistics.carrier;

import com.logistics.security.ApiSecurityConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(ApiSecurityConfiguration.class)

public class CarrierApplication {
    public static void main(String[] args) {
        SpringApplication.run(CarrierApplication.class, args);
    }
}
