package ru.yandex.practicum.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReleaseRequest(

        @NotNull(message = "ID товара обязателен")
        Long productId,

        @Min(value = 1, message = "Количество должно быть не менее 1")
        Integer quantity,

        UUID reservationId
) {
}
