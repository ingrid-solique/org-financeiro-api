package com.lab.orgfinanceiro.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class FixedExpenseDtos {

    private FixedExpenseDtos() {}

    public record CreateFixedExpenseRequest(
            @NotBlank @Size(max = 120) String description,
            @NotNull @Positive BigDecimal amount,
            @NotNull @Min(1) @Max(28) Integer dueDay,
            Long categoryId
    ) {}

    public record UpdateFixedExpenseRequest(
            @NotBlank @Size(max = 120) String description,
            @NotNull @Positive BigDecimal amount,
            @NotNull @Min(1) @Max(28) Integer dueDay,
            Long categoryId,
            boolean active
    ) {}

    public record FixedExpenseResponse(
            Long id, String description, BigDecimal amount, int dueDay,
            Long categoryId, String categoryName, boolean active
    ) {}

    public record InstanceResponse(
            Long id, Long fixedExpenseId, String description, String categoryName,
            BigDecimal amount, LocalDate dueDate, boolean paid, LocalDate paidDate
    ) {}

    public record MonthViewResponse(
            String month,
            List<InstanceResponse> instances,
            BigDecimal totalPaid,
            BigDecimal totalPending
    ) {}
}
