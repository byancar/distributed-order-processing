package com.logistics.shipping;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.logistics.messaging.MessagingConfiguration;
import com.logistics.security.ApiSecurityConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@Import({MessagingConfiguration.class, ApiSecurityConfiguration.class})
@EnableScheduling
public class ShippingApplication {
    public static void main(String[] args) {
        SpringApplication.run(ShippingApplication.class, args);
    }
}
