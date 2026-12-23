package ru.yandex.practicum.order.feign;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.order.exception.InventoryServiceUnavailableException;

@Slf4j
@Component
public class InventoryClientFallbackFactory implements FallbackFactory<InventoryClient> {

    @Override
    public InventoryClient create(Throwable cause) {
        FeignFallback.propagateUnlessUnavailable(cause);
        return new InventoryClient() {
            @Override
            public ReserveResponse reserve(ReserveRequest request) {
                log.warn("inventory-service: не удалось создать резерв {} для товара {}: {}",
                        request.reservationId(), request.productId(), cause.toString());
                throw new InventoryServiceUnavailableException(request.productId(), cause);
            }

            @Override
            public void release(ReleaseRequest request) {
                log.warn("inventory-service: не удалось снять резерв {} для товара {}: {}",
                        request.reservationId(), request.productId(), cause.toString());
                throw new InventoryServiceUnavailableException(request.productId(), cause);
            }
        };
    }
}
