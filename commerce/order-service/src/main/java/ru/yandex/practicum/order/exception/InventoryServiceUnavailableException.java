package ru.yandex.practicum.order.exception;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;

public class InventoryServiceUnavailableException extends OrderDependencyException {

    public InventoryServiceUnavailableException(Long productId, Throwable cause) {
        super("Склад недоступен для товара с id=" + productId, cause);
    }

    public boolean wasCallBlocked() {
        return getCause() instanceof CallNotPermittedException;
    }
}
