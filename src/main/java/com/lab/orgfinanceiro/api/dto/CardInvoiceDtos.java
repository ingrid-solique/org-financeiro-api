package com.lab.orgfinanceiro.api.dto;

import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.VariableExpenseResponse;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class CardInvoiceDtos {

    private CardInvoiceDtos() {}

    public record CategoryTotal(Long categoryId, String categoryName, String categoryColor, BigDecimal total) {}

    /**
     * Fatura do cartão de um mês de pagamento: soma de todas as compras
     * com paymentMonth = month.
     */
    public record CardInvoiceResponse(
            String month,
            LocalDate dueDate,
            BigDecimal total,
            BigDecimal pendingTotal,
            boolean paid,
            LocalDate paidDate,
            List<VariableExpenseResponse> purchases,
            List<CategoryTotal> byCategory
    ) {}

    public record PayInvoiceRequest(@NotNull Boolean paid) {}
}
