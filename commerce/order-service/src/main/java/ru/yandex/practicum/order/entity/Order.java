package ru.yandex.practicum.order.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {

    public enum Status {
        CREATED,
        CONFIRMED,
        PENDING_CONFIRMATION
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String customerName;

    @Column(nullable = false, columnDefinition = "text")
    private String customerEmail;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(columnDefinition = "text")
    private String statusDetails;

    @Column(nullable = false, precision = 58, scale = 12)
    private BigDecimal totalPrice;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    @OrderColumn(name = "item_position")
    private List<OrderItem> items = new ArrayList<>();

    public Order(String customerName, String customerEmail, List<OrderItem> items) {
        this(customerName, customerEmail, items, Status.CONFIRMED, null);
    }

    public static Order pendingConfirmation(String customerName, String customerEmail, List<OrderItem> items,
                                            String statusDetails) {
        return new Order(customerName, customerEmail, items, Status.PENDING_CONFIRMATION, statusDetails);
    }

    private Order(String customerName, String customerEmail, List<OrderItem> items, Status status,
                  String statusDetails) {
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.status = status;
        this.statusDetails = statusDetails;
        this.createdAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.totalPrice = items.stream().map(OrderItem::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        for (OrderItem item : items) {
            item.setOrder(this);
            this.items.add(item);
        }
    }
}
