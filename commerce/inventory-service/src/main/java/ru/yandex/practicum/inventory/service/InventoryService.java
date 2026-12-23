package ru.yandex.practicum.inventory.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.inventory.dto.InventoryDto;
import ru.yandex.practicum.inventory.dto.ReleaseRequest;
import ru.yandex.practicum.inventory.dto.ReserveRequest;
import ru.yandex.practicum.inventory.dto.ReserveResponse;
import ru.yandex.practicum.inventory.dto.UpdateInventoryRequest;
import ru.yandex.practicum.inventory.entity.Inventory;
import ru.yandex.practicum.inventory.entity.StockReservation;
import ru.yandex.practicum.inventory.exception.InventoryAlreadyExistsException;
import ru.yandex.practicum.inventory.exception.NotFoundException;
import ru.yandex.practicum.inventory.repository.InventoryRepository;
import ru.yandex.practicum.inventory.repository.StockReservationRepository;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryService {

    private final InventoryRepository inventory;
    private final StockReservationRepository reservations;

    public List<InventoryDto> getAll() {
        return inventory.findAll().stream().map(InventoryService::toDto).toList();
    }

    public InventoryDto getByProductId(Long productId) {
        return toDto(inventory.findByProductId(productId).orElseThrow(() -> stockNotFound(productId)));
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
        Inventory record = lockInventory(request.productId());
        record.updateQuantity(request.quantity());
        return toDto(record);
    }

    @Transactional
    public ReserveResponse reserve(ReserveRequest request) {
        Inventory record = lockInventory(request.productId());
        if (request.reservationId() == null) {
            record.reserve(request.quantity());
        } else {
            StockReservation reservation = findReservation(request.reservationId(), request.productId());
            if (reservation == null) {
                record.reserve(request.quantity());
                reservations.save(new StockReservation(request.reservationId(), request.productId(), request.quantity()));
            } else if (reservation.isReleased()) {
                return new ReserveResponse(false, record.getAvailableQuantity(), "Резерв уже отменён");
            } else if (reservation.getQuantity() != request.quantity()) {
                throw new IllegalArgumentException("Для резерва уже указано другое количество товара");
            }
        }
        return new ReserveResponse(true, record.getAvailableQuantity(), "Товар зарезервирован");
    }

    @Transactional
    public ReserveResponse release(ReleaseRequest request) {
        if (request.reservationId() == null && request.quantity() == null) {
            throw new IllegalArgumentException("Укажите количество или ID резерва");
        }
        Inventory record = lockInventory(request.productId());
        if (request.reservationId() == null) {
            releaseQuantity(record, request.quantity());
        } else {
            releaseReservation(record, request);
        }
        return new ReserveResponse(true, record.getAvailableQuantity(), "Резерв снят");
    }

    private void releaseQuantity(Inventory record, int quantity) {
        int reservedBefore = record.getReservedQuantity();
        record.release(quantity);
        List<StockReservation> active = reservations.findByProductIdAndQuantityGreaterThanOrderById(
                record.getProductId(), 0);
        int trackedQuantity = active.stream().mapToInt(StockReservation::getQuantity).sum();
        // Release stock reserved without an ID first, then reconcile the remaining tracked reservations.
        int remaining = quantity - (reservedBefore - trackedQuantity);
        for (StockReservation reservation : active) {
            if (remaining <= 0) {
                break;
            }
            int released = Math.min(remaining, reservation.getQuantity());
            reservation.release(released);
            remaining -= released;
        }
    }

    private void releaseReservation(Inventory record, ReleaseRequest request) {
        StockReservation reservation = findReservation(request.reservationId(), request.productId());
        if (reservation == null) {
            // Keep the cancellation if a reserve request arrives after its compensation.
            reservations.save(new StockReservation(request.reservationId(), request.productId(), 0));
        } else if (!reservation.isReleased()) {
            int quantity = reservation.getQuantity();
            if (request.quantity() != null && request.quantity() != quantity) {
                throw new IllegalArgumentException("Количество для снятия должно совпадать с остатком резерва");
            }
            record.release(quantity);
            reservation.release(quantity);
        }
    }

    private Inventory lockInventory(Long productId) {
        return inventory.findForUpdateByProductId(productId).orElseThrow(() -> stockNotFound(productId));
    }

    private StockReservation findReservation(UUID reservationId, Long productId) {
        StockReservation reservation = reservations.findById(reservationId).orElse(null);
        if (reservation != null && !productId.equals(reservation.getProductId())) {
            throw new IllegalArgumentException("Резерв относится к другому товару");
        }
        return reservation;
    }

    private static NotFoundException stockNotFound(Long productId) {
        return new NotFoundException("Складская запись не найдена для товара " + productId);
    }

    private static InventoryDto toDto(Inventory record) {
        return new InventoryDto(record.getId(), record.getProductId(), record.getQuantity(),
                record.getReservedQuantity(), record.getAvailableQuantity());
    }
}
