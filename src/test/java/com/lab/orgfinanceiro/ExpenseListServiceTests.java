package com.lab.orgfinanceiro;

import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.CreateExpenseRequest;
import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.ExpenseType;
import com.lab.orgfinanceiro.api.dto.ExpenseListDtos.ExpenseListItem;
import com.lab.orgfinanceiro.api.dto.ExpenseListDtos.ItemKind;
import com.lab.orgfinanceiro.api.dto.ExpenseListDtos.ItemStatus;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.CreateFixedExpenseRequest;
import com.lab.orgfinanceiro.api.dto.SettingsDtos.UpdateSettingsRequest;
import com.lab.orgfinanceiro.service.CardInvoiceService;
import com.lab.orgfinanceiro.service.ExpenseBatchService;
import com.lab.orgfinanceiro.service.ExpenseListService;
import com.lab.orgfinanceiro.service.FixedExpenseService;
import com.lab.orgfinanceiro.service.SettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ordem da lista unificada: vencidas, a vencer (cronológico), pagas.
 * "Hoje" é passado como parâmetro; datas em 2099 e rollback.
 * Os testes filtram só os itens que criam, pois a lista também traz suas despesas fixas reais.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ExpenseListServiceTests {

    private static final String MONTH = "2099-07";
    private static final LocalDate TODAY = LocalDate.of(2099, 7, 8);
    private static final String INVOICE = "Fatura do cartão";

    @Autowired ExpenseListService list;
    @Autowired FixedExpenseService fixed;
    @Autowired ExpenseBatchService batch;
    @Autowired CardInvoiceService invoices;
    @Autowired SettingsService settings;

    @BeforeEach
    void invoiceDueOnDay12() {
        settings.update(new UpdateSettingsRequest(25, 12));
    }

    private void fixedExpense(String name, int dueDay) {
        fixed.create(new CreateFixedExpenseRequest(name, new BigDecimal("10.00"), dueDay, null));
    }

    private void cardPurchase(String name, String amount) {
        batch.create(new CreateExpenseRequest(ExpenseType.UNIQUE, name, new BigDecimal(amount),
                LocalDate.of(2099, 6, 10), null, null, null, null, null, null, MONTH));
    }

    private List<String> order(LocalDate today, String... names) {
        var wanted = Set.of(names);
        return list.list(MONTH, today).items().stream()
                .map(ExpenseListItem::description).filter(wanted::contains).toList();
    }

    @Test
    void vencidasPrimeiroDepoisAVencerPorDataEPagasNoFinal() {
        fixedExpense("Vencida-test", 5);
        fixedExpense("Proxima-test", 20);
        fixedExpense("Paga-test", 10);
        cardPurchase("Compra-test", "100.00");
        var paga = fixed.monthView(MONTH).instances().stream()
                .filter(i -> i.description().equals("Paga-test")).findFirst().orElseThrow();
        fixed.markPaid(paga.id(), true);

        assertThat(order(TODAY, "Vencida-test", "Proxima-test", "Paga-test", INVOICE))
                .containsExactly("Vencida-test", INVOICE, "Proxima-test", "Paga-test");
    }

    @Test
    void faturaPagaVaiParaOFimMesmoVencendoAntes() {
        fixedExpense("Vencida-test", 5);
        fixedExpense("Proxima-test", 20);
        cardPurchase("Compra-test", "100.00");
        invoices.setPaid(MONTH, true);

        assertThat(order(TODAY, "Vencida-test", "Proxima-test", INVOICE))
                .containsExactly("Vencida-test", "Proxima-test", INVOICE);
    }

    @Test
    void faturaTemValoresEStatusPeloVencimento() {
        cardPurchase("A-test", "100.00");
        cardPurchase("B-test", "50.00");

        var antes = fatura(TODAY);                         // vence dia 12, hoje é dia 8
        assertThat(antes.kind()).isEqualTo(ItemKind.CARD_INVOICE);
        assertThat(antes.amount()).isEqualByComparingTo("150.00");
        assertThat(antes.pendingAmount()).isEqualByComparingTo("150.00");
        assertThat(antes.purchaseCount()).isEqualTo(2);
        assertThat(antes.dueDate()).isEqualTo(LocalDate.of(2099, 7, 12));
        assertThat(antes.status()).isEqualTo(ItemStatus.UPCOMING);

        assertThat(fatura(LocalDate.of(2099, 7, 13)).status()).isEqualTo(ItemStatus.OVERDUE);
    }

    @Test
    void semComprasNaoHaLinhaDeFatura() {
        assertThat(list.list("2099-09", TODAY).items())
                .noneMatch(item -> item.kind() == ItemKind.CARD_INVOICE);
    }

    private ExpenseListItem fatura(LocalDate today) {
        return list.list(MONTH, today).items().stream()
                .filter(item -> item.kind() == ItemKind.CARD_INVOICE).findFirst().orElseThrow();
    }
}
