package com.logistics.orders.presentation;

import com.logistics.orders.application.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.logistics.orders.domain.OrderModels.*;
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
        Accepted accepted;
        try {
            accepted = service.submit(key, request);
        } catch (OrderService.IdempotencyConflict ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
        return ResponseEntity.accepted().location(URI.create("/orders/" + accepted.orderId())).body(accepted);
    }

    @GetMapping("/{id}")
    public View get(@PathVariable UUID id) {
        try {
            return service.get(id);
        } catch (OrderService.UnknownOrder ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ex.getMessage());
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalid(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}
