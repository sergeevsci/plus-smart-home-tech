package ru.yandex.practicum.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockReservation {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private Long productId;

    @Column(nullable = false)
    private int quantity;

    @Version
    @Getter(AccessLevel.NONE)
    private Long version;

    public StockReservation(UUID id, Long productId, int quantity) {
        this.id = id;
        this.productId = productId;
        this.quantity = quantity;
    }

    public boolean isReleased() {
        return quantity == 0;
    }

    public void releaseFrom(Inventory inventory) {
        inventory.release(quantity);
        quantity = 0;
    }
}
