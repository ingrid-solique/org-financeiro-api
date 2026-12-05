package com.lab.orgfinanceiro.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ExpenseListDtos {

    private ExpenseListDtos() {}

    public enum ItemKind { FIXED, CARD_INVOICE }

    /** A ordem das constantes é a ordem da lista: vencidas, a vencer, pagas. */
    public enum ItemStatus { OVERDUE, UPCOMING, PAID }

    /**
     * Linha da lista unificada de despesas do mês.
     * FIXED: instância mensal de uma despesa fixa (id = id da instância).
     * CARD_INVOICE: fatura do cartão do mês (id nulo; as compras vêm em /api/card-invoices/{month}).
     */
    public record ExpenseListItem(
            ItemKind kind,
            String key,
            Long id,
            Long fixedExpenseId,
            String description,
            String categoryName,
            BigDecimal amount,
            BigDecimal pendingAmount,
            LocalDate dueDate,
            boolean paid,
            LocalDate paidDate,
            ItemStatus status,
            Integer purchaseCount
    ) {}

    public record ExpenseListResponse(
            String month,
            List<ExpenseListItem> items,
            BigDecimal totalPaid,
            BigDecimal totalPending
    ) {}
}
