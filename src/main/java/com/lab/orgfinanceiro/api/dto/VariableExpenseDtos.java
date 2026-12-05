package com.lab.orgfinanceiro.api.dto;

import com.lab.orgfinanceiro.domain.ExpenseSource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class VariableExpenseDtos {

    private VariableExpenseDtos() {}

    public record CreateVariableExpenseRequest(
            @NotNull LocalDate date,
            @NotBlank @Size(max = 200) String description,
            @NotNull @Positive BigDecimal amount,
            Long categoryId,
            @Size(max = 20) String installmentInfo,
            /** Mês de pagamento — se omitido, calculado pela regra de fechamento. */
            String paymentMonth,
            @Size(max = 300) String notes
    ) {}

    public record UpdateVariableExpenseRequest(
            @NotNull LocalDate date,
            @NotBlank @Size(max = 200) String description,
            @NotNull @Positive BigDecimal amount,
            Long categoryId,
            @Size(max = 20) String installmentInfo,
            @NotBlank String paymentMonth,
            @Size(max = 300) String notes
    ) {}

    public record VariableExpenseResponse(
            Long id,
            LocalDate date,
            String description,
            BigDecimal amount,
            Long categoryId,
            String categoryName,
            String categoryColor,
            ExpenseSource source,
            String installmentInfo,
            String competenceMonth,
            String paymentMonth,
            String notes,
            boolean paid,
            LocalDate paidDate
    ) {}

    public record MonthViewMode(String mode) {
        public boolean isPayment() { return "PAYMENT".equalsIgnoreCase(mode); }
    }

    public record VariableMonthViewResponse(
            String month,
            String viewMode,
            List<VariableExpenseResponse> expenses,
            BigDecimal total
    ) {}
}
