package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.CategoryDtos.CategoryResponse;
import com.lab.orgfinanceiro.api.dto.CategoryDtos.CreateCategoryRequest;
import com.lab.orgfinanceiro.domain.Category;
import com.lab.orgfinanceiro.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<CategoryResponse> findAll() {
        return categoryRepository.findAll().stream()
                .map(c -> new CategoryResponse(c.getId(), c.getName(), c.getColor()))
                .toList();
    }

    @Transactional
    public CategoryResponse create(CreateCategoryRequest request) {
        if (categoryRepository.existsByNameIgnoreCase(request.name())) {
            throw new IllegalArgumentException("Já existe uma categoria com o nome '" + request.name() + "'");
        }
        var category = new Category(request.name(), request.color() != null ? request.color() : "#64748B");
        category = categoryRepository.save(category);
        return new CategoryResponse(category.getId(), category.getName(), category.getColor());
    }

    @Transactional
    public void delete(Long id) {
        if (!categoryRepository.existsById(id)) {
            throw new IllegalArgumentException("Categoria " + id + " não encontrada");
        }
        categoryRepository.deleteById(id);
    }

    @Transactional
    public CategoryResponse update(Long id, CreateCategoryRequest request) {
        var category = categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Categoria " + id + " não encontrada"));
        categoryRepository.findByNameIgnoreCase(request.name())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new IllegalArgumentException("Já existe uma categoria com o nome '" + request.name() + "'");
                });
        category.setName(request.name());
        if (request.color() != null) {
            category.setColor(request.color());
        }
        return new CategoryResponse(category.getId(), category.getName(), category.getColor());
    }
}
