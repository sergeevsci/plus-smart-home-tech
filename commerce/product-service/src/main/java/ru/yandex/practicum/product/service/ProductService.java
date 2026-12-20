package ru.yandex.practicum.product.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.product.dto.CreateProductRequest;
import ru.yandex.practicum.product.dto.ProductDto;
import ru.yandex.practicum.product.dto.UpdateProductRequest;
import ru.yandex.practicum.product.entity.Category;
import ru.yandex.practicum.product.entity.Product;
import ru.yandex.practicum.product.exception.NotFoundException;
import ru.yandex.practicum.product.repository.ProductRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository products;
    private final CategoryService categories;

    public List<ProductDto> getAll() {
        return products.findAllByActiveTrue().stream().map(ProductService::toDto).toList();
    }

    public ProductDto getById(Long id) {
        return toDto(findProduct(id));
    }

    public List<ProductDto> getByCategory(Long categoryId) {
        categories.findCategory(categoryId);
        return products.findAllByCategoryIdAndActiveTrue(categoryId).stream().map(ProductService::toDto).toList();
    }

    public List<ProductDto> search(String query) {
        return products.findAllByNameContainingIgnoreCaseAndActiveTrue(query).stream()
                .map(ProductService::toDto)
                .toList();
    }

    @Transactional
    public ProductDto create(CreateProductRequest request) {
        Category category = request.categoryId() == null ? null : categories.findCategory(request.categoryId());
        Product product = new Product(request.name(), request.description(), request.price(), category, request.imageUrl());
        return toDto(products.save(product));
    }

    @Transactional
    public ProductDto update(Long id, UpdateProductRequest request) {
        Product product = findProduct(id);
        if (request.name() != null) {
            product.setName(request.name());
        }
        if (request.description() != null) {
            product.setDescription(request.description());
        }
        if (request.price() != null) {
            product.setPrice(request.price());
        }
        if (request.categoryId() != null) {
            product.setCategory(categories.findCategory(request.categoryId()));
        }
        if (request.imageUrl() != null) {
            product.setImageUrl(request.imageUrl());
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }
        return toDto(product);
    }

    private Product findProduct(Long id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("Товар не найден: " + id));
    }

    private static ProductDto toDto(Product product) {
        Category category = product.getCategory();
        return new ProductDto(product.getId(), product.getName(), product.getDescription(), product.getPrice(),
                category == null ? null : CategoryService.toDto(category), product.getImageUrl(), product.isActive());
    }
}
