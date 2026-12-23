package ru.yandex.practicum.order.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderDto;
import ru.yandex.practicum.order.dto.OrderItemRequest;
import ru.yandex.practicum.order.entity.Order;
import ru.yandex.practicum.order.entity.OrderItem;
import ru.yandex.practicum.order.exception.InventoryServiceUnavailableException;
import ru.yandex.practicum.order.exception.OrderDependencyException;
import ru.yandex.practicum.order.exception.OrderProcessingException;
import ru.yandex.practicum.order.exception.ProductServiceUnavailableException;
import ru.yandex.practicum.order.feign.InventoryClient;
import ru.yandex.practicum.order.feign.InventoryClient.ReleaseRequest;
import ru.yandex.practicum.order.feign.InventoryClient.ReserveRequest;
import ru.yandex.practicum.order.feign.InventoryClient.ReserveResponse;
import ru.yandex.practicum.order.feign.ProductClient;
import ru.yandex.practicum.order.feign.ProductClient.ProductDto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderOrchestrationService {

    private final OrderService orders;
    private final ProductClient products;
    private final InventoryClient inventory;

    public OrderDto create(CreateOrderRequest request) {
        Map<Long, Long> quantities = new LinkedHashMap<>();
        for (OrderItemRequest item : request.items()) {
            quantities.merge(item.productId(), item.quantity().longValue(), Long::sum);
        }

        Map<Long, ProductDto> catalog = new LinkedHashMap<>();
        quantities.forEach((productId, quantity) -> {
            if (quantity > Integer.MAX_VALUE) {
                throw new OrderProcessingException("Слишком большое количество товара с id=" + productId);
            }
            try {
                catalog.put(productId, getActiveProduct(productId));
            } catch (ProductServiceUnavailableException e) {
                // Проверяем остальные товары: известный бизнес-отказ должен остановить оформление.
                log.debug("Данные товара {} нужно проверить вручную", productId, e);
            }
        });
        List<OrderItem> items = request.items().stream()
                .map(item -> snapshot(item, catalog.get(item.productId())))
                .toList();
        if (catalog.size() < quantities.size()) {
            return orders.saveOrder(Order.pendingConfirmation(request.customerName(), request.customerEmail(), items,
                    "Каталог недоступен. Требуется ручная проверка данных товаров и остатков."));
        }

        List<ReleaseRequest> releases = new ArrayList<>();
        try {
            reserveAll(quantities, releases);
            return orders.saveOrder(new Order(request.customerName(), request.customerEmail(), items));
        } catch (InventoryServiceUnavailableException e) {
            compensate(releases);
            return orders.saveOrder(Order.pendingConfirmation(request.customerName(), request.customerEmail(), items,
                    "Резервирование на складе не подтверждено. Требуется ручная проверка остатков."));
        } catch (RuntimeException e) {
            compensate(releases);
            throw e;
        }
    }

    private static OrderItem snapshot(OrderItemRequest item, ProductDto product) {
        if (product == null) {
            return new OrderItem(item.productId(), "Товар #%d (ожидает проверки)".formatted(item.productId()),
                    item.quantity(), BigDecimal.ZERO);
        }
        return new OrderItem(product.id(), product.name(), item.quantity(), product.price());
    }

    private void reserveAll(Map<Long, Long> quantities, List<ReleaseRequest> releases) {
        for (var entry : quantities.entrySet()) {
            Long productId = entry.getKey();
            UUID reservationId = UUID.randomUUID();
            // Резерв мог пройти даже при таймауте, поэтому сохраняем его ID до вызова.
            releases.add(new ReleaseRequest(productId, reservationId));
            try {
                reserve(new ReserveRequest(productId, entry.getValue().intValue(), reservationId));
            } catch (OrderProcessingException e) {
                releases.removeLast();
                throw e;
            } catch (InventoryServiceUnavailableException e) {
                if (e.wasCallBlocked()) {
                    releases.removeLast();
                }
                throw e;
            }
        }
    }

    private void compensate(List<ReleaseRequest> releases) {
        for (ReleaseRequest release : releases.reversed()) {
            try {
                inventory.release(release);
            } catch (RuntimeException releaseError) {
                log.error("Не удалось снять резерв {} для товара {}",
                        release.reservationId(), release.productId(), releaseError);
            }
        }
    }

    private ProductDto getActiveProduct(Long productId) {
        ProductDto product;
        try {
            product = products.getProductById(productId);
        } catch (FeignException.NotFound e) {
            throw new OrderProcessingException("Товар с id=%d не найден".formatted(productId));
        } catch (FeignException e) {
            throw new OrderDependencyException("Не удалось получить данные товара из каталога", e);
        }
        if (product == null || !productId.equals(product.id()) || product.active() == null) {
            throw new OrderDependencyException("Каталог вернул неполные данные товара", null);
        }
        if (!product.active()) {
            throw new OrderProcessingException("Товар с id=%d снят с продажи".formatted(productId));
        }
        if (product.name() == null || product.price() == null) {
            throw new OrderDependencyException("Каталог вернул неполные данные товара", null);
        }
        return product;
    }

    private void reserve(ReserveRequest request) {
        ReserveResponse response;
        try {
            response = inventory.reserve(request);
        } catch (FeignException.NotFound e) {
            throw new OrderProcessingException("Складская запись для товара id=%d не найдена"
                    .formatted(request.productId()));
        } catch (FeignException.Conflict e) {
            throw new OrderProcessingException("Недостаточно товара id=%d на складе".formatted(request.productId()));
        } catch (FeignException e) {
            throw new OrderDependencyException("Не удалось зарезервировать товар на складе", e);
        }
        if (response == null || response.success() == null) {
            throw new OrderDependencyException("Склад вернул неполные данные о резерве", null);
        }
        if (!response.success()) {
            throw new OrderProcessingException("Не удалось зарезервировать товар id=%d".formatted(request.productId()));
        }
    }
}
