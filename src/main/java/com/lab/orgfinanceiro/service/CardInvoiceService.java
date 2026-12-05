package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.CardInvoiceDtos.CardInvoiceResponse;
import com.lab.orgfinanceiro.api.dto.CardInvoiceDtos.CategoryTotal;
import com.lab.orgfinanceiro.domain.VariableExpense;
import com.lab.orgfinanceiro.repository.VariableExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Fatura do cartão: agrega as compras (despesas variáveis) de um mês de pagamento.
 * Pagar a fatura marca todas as compras como pagas; o status da fatura é derivado delas.
 */
@Service
public class CardInvoiceService {

    private static final String NO_CATEGORY_NAME = "Sem categoria";
    private static final String NO_CATEGORY_COLOR = "#94A3B8";

    private final VariableExpenseRepository repository;
    private final VariableExpenseService variableExpenseService;
    private final SettingsService settingsService;

    public CardInvoiceService(VariableExpenseRepository repository,
                              VariableExpenseService variableExpenseService,
                              SettingsService settingsService) {
        this.repository = repository;
        this.variableExpenseService = variableExpenseService;
        this.settingsService = settingsService;
    }

    @Transactional(readOnly = true)
    public CardInvoiceResponse get(String month) {
        var yearMonth = Months.parse(month);
        return build(yearMonth, purchases(month));
    }

    @Transactional
    public CardInvoiceResponse setPaid(String month, boolean paid) {
        var yearMonth = Months.parse(month);
        var purchases = purchases(month);
        if (purchases.isEmpty()) {
            throw new IllegalArgumentException("Não há compras na fatura de " + month);
        }
        for (VariableExpense purchase : purchases) {
            if (!paid) {
                purchase.markUnpaid();
            } else if (!purchase.isPaid()) {
                purchase.markPaid(); // preserva a data de quem já estava pago
            }
        }
        return build(yearMonth, purchases);
    }

    private List<VariableExpense> purchases(String month) {
        return repository.findByPaymentMonth(month, null).stream()
                .sorted(Comparator.comparing(VariableExpense::getDate).thenComparing(VariableExpense::getId))
                .toList();
    }

    private CardInvoiceResponse build(YearMonth yearMonth, List<VariableExpense> purchases) {
        BigDecimal total = sum(purchases);
        BigDecimal pending = sum(purchases.stream().filter(p -> !p.isPaid()).toList());
        boolean paid = !purchases.isEmpty() && pending.signum() == 0;
        LocalDate paidDate = paid
                ? purchases.stream().map(VariableExpense::getPaidDate).filter(Objects::nonNull)
                        .max(Comparator.naturalOrder()).orElse(null)
                : null;
        LocalDate dueDate = LocalDate.of(yearMonth.getYear(), yearMonth.getMonth(),
                settingsService.get().invoiceDueDay());

        return new CardInvoiceResponse(
                Months.format(yearMonth), dueDate, total, pending, paid, paidDate,
                purchases.stream().map(variableExpenseService::toResponse).toList(),
                totalsByCategory(purchases));
    }

    private List<CategoryTotal> totalsByCategory(List<VariableExpense> purchases) {
        Map<Long, CategoryTotal> byCategory = new LinkedHashMap<>();
        for (VariableExpense purchase : purchases) {
            var category = purchase.getCategory();
            Long id = category == null ? null : category.getId();
            var entry = new CategoryTotal(id,
                    category == null ? NO_CATEGORY_NAME : category.getName(),
                    category == null ? NO_CATEGORY_COLOR : category.getColor(),
                    purchase.getAmount());
            byCategory.merge(id, entry, (a, b) ->
                    new CategoryTotal(a.categoryId(), a.categoryName(), a.categoryColor(), a.total().add(b.total())));
        }
        return byCategory.values().stream()
                .sorted(Comparator.comparing(CategoryTotal::total).reversed())
                .toList();
    }

    private BigDecimal sum(List<VariableExpense> purchases) {
        return purchases.stream().map(VariableExpense::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
