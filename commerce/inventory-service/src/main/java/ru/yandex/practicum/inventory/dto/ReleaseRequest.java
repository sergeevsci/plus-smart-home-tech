package ru.yandex.practicum.inventory.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReleaseRequest(

        @NotNull(message = "ID товара обязателен")
        Long productId,

        @NotNull(message = "ID резерва обязателен")
        UUID reservationId
) {
}
