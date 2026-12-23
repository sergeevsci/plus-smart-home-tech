package ru.yandex.practicum.order.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.order.dto.OrderDto;
import ru.yandex.practicum.order.dto.OrderItemDto;
import ru.yandex.practicum.order.entity.Order;
import ru.yandex.practicum.order.entity.OrderItem;
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.repository.OrderRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orders;

    @Transactional
    public OrderDto saveOrder(Order order) {
        return toDto(orders.save(order));
    }

    public OrderDto getById(Long id) {
        return orders.findById(id).map(OrderService::toDto)
                .orElseThrow(() -> new NotFoundException("Заказ не найден: " + id));
    }

    public List<OrderDto> getAll() {
        return orders.findAll().stream().map(OrderService::toDto).toList();
    }

    public List<OrderDto> getByEmail(String email) {
        return orders.findAllByCustomerEmailIgnoreCase(email).stream().map(OrderService::toDto).toList();
    }

    private static OrderDto toDto(Order order) {
        List<OrderItemDto> items = order.getItems().stream()
                .map(item -> new OrderItemDto(item.getId(), item.getProductId(), item.getProductName(),
                        item.getQuantity(), item.getPrice()))
                .toList();
        return new OrderDto(order.getId(), order.getCustomerName(), order.getCustomerEmail(),
                order.getStatus().name(), order.getTotalPrice(), order.getStatusDetails(), order.getCreatedAt(), items);
    }
}
