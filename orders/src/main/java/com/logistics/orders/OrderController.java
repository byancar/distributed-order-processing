package com.logistics.orders;

import com.logistics.orders.OrderModels.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/orders")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Accepted> submit(@RequestHeader("Idempotency-Key") String key,
                                           @RequestBody Request request) {
        Accepted accepted = service.submit(key, request);
        return ResponseEntity.accepted().location(URI.create("/orders/" + accepted.orderId())).body(accepted);
    }

    @GetMapping("/{id}")
    public View get(@PathVariable UUID id) {
        return service.get(id);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalid(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}
