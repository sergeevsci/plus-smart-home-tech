package ru.yandex.practicum.inventory.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.inventory.dto.InventoryDto;
import ru.yandex.practicum.inventory.dto.ReserveRequest;
import ru.yandex.practicum.inventory.dto.ReserveResponse;
import ru.yandex.practicum.inventory.dto.UpdateInventoryRequest;
import ru.yandex.practicum.inventory.entity.Inventory;
import ru.yandex.practicum.inventory.exception.InventoryAlreadyExistsException;
import ru.yandex.practicum.inventory.exception.NotFoundException;
import ru.yandex.practicum.inventory.repository.InventoryRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryService {

    private final InventoryRepository inventory;

    public List<InventoryDto> getAll() {
        return inventory.findAll().stream().map(InventoryService::toDto).toList();
    }

    public InventoryDto getByProductId(Long productId) {
        return toDto(findInventory(productId));
    }

    @Transactional
    public InventoryDto create(UpdateInventoryRequest request) {
        try {
            return toDto(inventory.saveAndFlush(new Inventory(request.productId(), request.quantity())));
        } catch (DataIntegrityViolationException e) {
            throw new InventoryAlreadyExistsException(request.productId(), e);
        }
    }

    @Transactional
    public InventoryDto update(UpdateInventoryRequest request) {
        Inventory record = findInventory(request.productId());
        record.updateQuantity(request.quantity());
        return toDto(record);
    }

    @Transactional
    public ReserveResponse reserve(ReserveRequest request) {
        Inventory record = findInventory(request.productId());
        record.reserve(request.quantity());
        return new ReserveResponse(true, record.getAvailableQuantity(), "Товар зарезервирован");
    }

    private Inventory findInventory(Long productId) {
        return inventory.findByProductId(productId)
                .orElseThrow(() -> new NotFoundException("Складская запись не найдена для товара " + productId));
    }

    private static InventoryDto toDto(Inventory record) {
        return new InventoryDto(record.getId(), record.getProductId(), record.getQuantity(),
                record.getReservedQuantity(), record.getAvailableQuantity());
    }
}
