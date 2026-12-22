package com.logistics.inventory.presentation;

import com.logistics.inventory.application.InventoryService;
import com.logistics.inventory.domain.InventoryModels.Reservation;
import com.logistics.inventory.domain.InventoryModels.Stock;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class InventoryController {
    private final InventoryService inventory;

    public InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping("/inventory")
    public List<Stock> stock() {
        return inventory.stock();
    }

    @GetMapping("/inventory/reservations/{orderId}")
    public ResponseEntity<Reservation> reservation(@PathVariable UUID orderId) {
        return ResponseEntity.ofNullable(inventory.reservation(orderId));
    }
}
