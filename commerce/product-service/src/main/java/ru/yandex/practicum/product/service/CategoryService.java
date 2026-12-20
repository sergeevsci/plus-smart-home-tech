package ru.yandex.practicum.product.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.product.dto.CategoryDto;
import ru.yandex.practicum.product.dto.CreateCategoryRequest;
import ru.yandex.practicum.product.entity.Category;
import ru.yandex.practicum.product.exception.NotFoundException;
import ru.yandex.practicum.product.repository.CategoryRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categories;

    public List<CategoryDto> getAll() {
        return categories.findAll().stream().map(CategoryService::toDto).toList();
    }

    public CategoryDto getById(Long id) {
        return toDto(findCategory(id));
    }

    @Transactional
    public CategoryDto create(CreateCategoryRequest request) {
        return toDto(categories.save(new Category(request.name(), request.description())));
    }

    Category findCategory(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> new NotFoundException("Категория не найдена: " + id));
    }

    static CategoryDto toDto(Category category) {
        return new CategoryDto(category.getId(), category.getName(), category.getDescription());
    }
}
