package com.lab.orgfinanceiro.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CategoryDtos {

    private CategoryDtos() {}

    public record CreateCategoryRequest(
            @NotBlank @Size(max = 80) String name,
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "color deve ser um hex, ex: #64748B")
            String color
    ) {}

    public record CategoryResponse(Long id, String name, String color) {}
}
