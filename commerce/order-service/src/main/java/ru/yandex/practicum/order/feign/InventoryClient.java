package ru.yandex.practicum.order.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.UUID;

@FeignClient(name = "inventory-service", fallbackFactory = InventoryClientFallbackFactory.class)
public interface InventoryClient {

    @PostMapping("/api/inventory/reserve")
    ReserveResponse reserve(@RequestBody ReserveRequest request);

    @PostMapping("/api/inventory/release")
    void release(@RequestBody ReleaseRequest request);

    record ReserveRequest(Long productId, int quantity, UUID reservationId) {
    }

    record ReserveResponse(Boolean success) {
    }

    record ReleaseRequest(Long productId, UUID reservationId) {
    }
}
