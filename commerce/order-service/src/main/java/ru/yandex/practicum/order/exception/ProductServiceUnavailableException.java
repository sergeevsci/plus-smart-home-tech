package ru.yandex.practicum.order.exception;

public class ProductServiceUnavailableException extends OrderDependencyException {

    public ProductServiceUnavailableException(Long productId, Throwable cause) {
        super("Каталог недоступен для товара с id=" + productId, cause);
    }
}
