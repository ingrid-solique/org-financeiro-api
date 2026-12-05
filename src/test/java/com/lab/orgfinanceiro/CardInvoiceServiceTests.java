package com.lab.orgfinanceiro;

import com.lab.orgfinanceiro.api.dto.CategoryDtos.CreateCategoryRequest;
import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.CreateExpenseRequest;
import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.ExpenseType;
import com.lab.orgfinanceiro.api.dto.SettingsDtos.UpdateSettingsRequest;
import com.lab.orgfinanceiro.service.CardInvoiceService;
import com.lab.orgfinanceiro.service.CategoryService;
import com.lab.orgfinanceiro.service.ExpenseBatchService;
import com.lab.orgfinanceiro.service.SettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Fatura do cartão: soma, pagamento em bloco e totais por categoria. Datas em 2099, com rollback. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CardInvoiceServiceTests {

    private static final String MONTH = "2099-06";

    @Autowired CardInvoiceService invoices;
    @Autowired ExpenseBatchService batch;
    @Autowired SettingsService settings;
    @Autowired CategoryService categories;

    private void purchase(String name, String amount, String paymentMonth, Long categoryId) {
        batch.create(new CreateExpenseRequest(ExpenseType.UNIQUE, name, new BigDecimal(amount),
                LocalDate.of(2099, 5, 10), categoryId, null, null, null, null, null, paymentMonth));
    }

    @Test
    void faturaSomaSoAsComprasDoMesDePagamentoEVenceNoDiaConfigurado() {
        settings.update(new UpdateSettingsRequest(25, 12));
        purchase("A-inv", "100.00", MONTH, null);
        purchase("B-inv", "50.50", MONTH, null);
        purchase("C-inv", "999.00", "2099-07", null); // outra fatura

        var invoice = invoices.get(MONTH);

        assertThat(invoice.purchases()).hasSize(2);
        assertThat(invoice.total()).isEqualByComparingTo("150.50");
        assertThat(invoice.pendingTotal()).isEqualByComparingTo("150.50");
        assertThat(invoice.dueDate()).isEqualTo(LocalDate.of(2099, 6, 12));
        assertThat(invoice.paid()).isFalse();
    }

    @Test
    void pagarFaturaMarcaTodasAsComprasEDesfazerReverte() {
        purchase("A-pay", "10.00", MONTH, null);
        purchase("B-pay", "20.00", MONTH, null);

        var paid = invoices.setPaid(MONTH, true);
        assertThat(paid.paid()).isTrue();
        assertThat(paid.pendingTotal()).isEqualByComparingTo("0");
        assertThat(paid.paidDate()).isEqualTo(LocalDate.now());
        assertThat(paid.purchases()).allMatch(p -> p.paid());

        var reopened = invoices.setPaid(MONTH, false);
        assertThat(reopened.paid()).isFalse();
        assertThat(reopened.paidDate()).isNull();
        assertThat(reopened.purchases()).noneMatch(p -> p.paid());
    }

    @Test
    void compraNovaDepoisDoPagamentoReabreAFaturaSoComOResto() {
        purchase("A-reopen", "100.00", MONTH, null);
        invoices.setPaid(MONTH, true);

        purchase("B-reopen", "30.00", MONTH, null);
        var invoice = invoices.get(MONTH);

        assertThat(invoice.paid()).isFalse();
        assertThat(invoice.total()).isEqualByComparingTo("130.00");
        assertThat(invoice.pendingTotal()).isEqualByComparingTo("30.00");
    }

    @Test
    void totaisPorCategoriaSomamAFatura() {
        var food = categories.create(new CreateCategoryRequest("Cat-inv-food", "#22c55e"));
        var fun = categories.create(new CreateCategoryRequest("Cat-inv-fun", "#ec4899"));
        purchase("F1", "60.00", MONTH, food.id());
        purchase("F2", "40.00", MONTH, food.id());
        purchase("L1", "30.00", MONTH, fun.id());
        purchase("S1", "5.00", MONTH, null);

        var invoice = invoices.get(MONTH);

        var byCategory = invoice.byCategory();
        assertThat(byCategory).hasSize(3);
        assertThat(byCategory.get(0).categoryName()).isEqualTo("Cat-inv-food"); // maior primeiro
        assertThat(byCategory.get(0).total()).isEqualByComparingTo("100.00");
        assertThat(byCategory.stream().map(c -> c.total()).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(invoice.total());
    }

    @Test
    void pagarFaturaSemComprasEhRejeitado() {
        assertThatThrownBy(() -> invoices.setPaid("2099-08", true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void atualizarConfiguracaoSemDiaDeVencimentoMantemOAtual() {
        settings.update(new UpdateSettingsRequest(20, 15));
        var updated = settings.update(new UpdateSettingsRequest(22, null));

        assertThat(updated.invoiceClosingDay()).isEqualTo(22);
        assertThat(updated.invoiceDueDay()).isEqualTo(15);
    }
}
