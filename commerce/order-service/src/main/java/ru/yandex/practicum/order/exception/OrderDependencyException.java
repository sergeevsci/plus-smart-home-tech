package ru.yandex.practicum.order.exception;

public class OrderDependencyException extends RuntimeException {

    public OrderDependencyException(String message, Throwable cause) {
        super(message, cause);
    }
}
