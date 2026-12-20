package ru.yandex.practicum.inventory.exception;

public class InventoryAlreadyExistsException extends RuntimeException {

    public InventoryAlreadyExistsException(Long productId, Throwable cause) {
        super("Складская запись уже существует для товара " + productId, cause);
    }
}
