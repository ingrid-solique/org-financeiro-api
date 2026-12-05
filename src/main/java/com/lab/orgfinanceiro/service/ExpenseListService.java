package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.CardInvoiceDtos.CardInvoiceResponse;
import com.lab.orgfinanceiro.api.dto.ExpenseListDtos.ExpenseListItem;
import com.lab.orgfinanceiro.api.dto.ExpenseListDtos.ExpenseListResponse;
import com.lab.orgfinanceiro.api.dto.ExpenseListDtos.ItemKind;
import com.lab.orgfinanceiro.api.dto.ExpenseListDtos.ItemStatus;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.InstanceResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;

/**
 * Lista única de despesas do mês de vencimento: despesas fixas + fatura do cartão,
 * ordenadas por vencidas, a vencer (cronológico) e pagas.
 */
@Service
public class ExpenseListService {

    private static final Comparator<ExpenseListItem> ORDER = Comparator
            .comparing((ExpenseListItem item) -> item.status().ordinal())
            .thenComparing(ExpenseListItem::dueDate)
            .thenComparing(ExpenseListItem::description);

    private final FixedExpenseService fixedExpenseService;
    private final CardInvoiceService cardInvoiceService;

    public ExpenseListService(FixedExpenseService fixedExpenseService, CardInvoiceService cardInvoiceService) {
        this.fixedExpenseService = fixedExpenseService;
        this.cardInvoiceService = cardInvoiceService;
    }

    @Transactional
    public ExpenseListResponse list(String month) {
        return list(month, LocalDate.now());
    }

    /** Versão com "hoje" explícito, para testar vencimento sem depender do relógio. */
    @Transactional
    public ExpenseListResponse list(String month, LocalDate today) {
        var fixed = fixedExpenseService.monthView(month);
        var invoice = cardInvoiceService.get(month);

        var items = new ArrayList<ExpenseListItem>();
        fixed.instances().forEach(instance -> items.add(fromInstance(instance, today)));
        if (!invoice.purchases().isEmpty()) {
            items.add(fromInvoice(invoice, today));
        }
        items.sort(ORDER);

        BigDecimal total = items.stream().map(ExpenseListItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pending = items.stream().map(ExpenseListItem::pendingAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ExpenseListResponse(month, items, total.subtract(pending), pending);
    }

    static ItemStatus statusOf(boolean paid, LocalDate dueDate, LocalDate today) {
        if (paid) return ItemStatus.PAID;
        return dueDate.isBefore(today) ? ItemStatus.OVERDUE : ItemStatus.UPCOMING;
    }

    private ExpenseListItem fromInstance(InstanceResponse i, LocalDate today) {
        return new ExpenseListItem(ItemKind.FIXED, "fixed-" + i.id(), i.id(), i.fixedExpenseId(),
                i.description(), i.categoryName(), i.amount(),
                i.paid() ? BigDecimal.ZERO : i.amount(),
                i.dueDate(), i.paid(), i.paidDate(),
                statusOf(i.paid(), i.dueDate(), today), null);
    }

    private ExpenseListItem fromInvoice(CardInvoiceResponse inv, LocalDate today) {
        return new ExpenseListItem(ItemKind.CARD_INVOICE, "invoice-" + inv.month(), null, null,
                "Fatura do cartão", null, inv.total(), inv.pendingTotal(),
                inv.dueDate(), inv.paid(), inv.paidDate(),
                statusOf(inv.paid(), inv.dueDate(), today), inv.purchases().size());
    }
}
