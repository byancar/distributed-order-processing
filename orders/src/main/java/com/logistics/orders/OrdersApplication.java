package com.logistics.orders;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.logistics.messaging.MessagingConfiguration;
import com.logistics.security.ApiSecurityConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@Import({MessagingConfiguration.class, ApiSecurityConfiguration.class})
@EnableScheduling
public class OrdersApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrdersApplication.class, args);
    }
}
