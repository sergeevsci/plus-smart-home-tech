package ru.yandex.practicum.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.yandex.practicum.inventory.exception.InsufficientStockException;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private Long productId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private int reservedQuantity;

    @Version
    @Getter(AccessLevel.NONE)
    private Long version;

    public Inventory(Long productId, int quantity) {
        this.productId = productId;
        this.quantity = quantity;
    }

    public int getAvailableQuantity() {
        return quantity - reservedQuantity;
    }

    public void updateQuantity(int quantity) {
        if (quantity < reservedQuantity) {
            throw new IllegalArgumentException("Общее количество не может быть меньше зарезервированного: "
                    + reservedQuantity);
        }
        this.quantity = quantity;
    }

    public void reserve(int quantity) {
        if (quantity > getAvailableQuantity()) {
            throw new InsufficientStockException("Недостаточно товара " + productId
                    + ": запрошено " + quantity + ", доступно " + getAvailableQuantity());
        }
        reservedQuantity += quantity;
    }

    public void release(int quantity) {
        if (quantity > reservedQuantity) {
            throw new IllegalArgumentException("Нельзя снять резерв для товара " + productId
                    + ": запрошено " + quantity + ", зарезервировано " + reservedQuantity);
        }
        reservedQuantity -= quantity;
    }
}
