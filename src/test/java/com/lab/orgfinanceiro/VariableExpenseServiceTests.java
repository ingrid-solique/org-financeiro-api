package com.lab.orgfinanceiro;

import com.lab.orgfinanceiro.api.dto.CategoryDtos.CreateCategoryRequest;
import com.lab.orgfinanceiro.api.dto.SettingsDtos.UpdateSettingsRequest;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.CreateVariableExpenseRequest;
import com.lab.orgfinanceiro.service.CategoryService;
import com.lab.orgfinanceiro.service.SettingsService;
import com.lab.orgfinanceiro.service.VariableExpenseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testes focados na regra de fechamento de fatura e nos filtros por mês.
 * Usam datas com ano 2099 para não colidir com dados reais.
 * @Transactional garante rollback: nada persiste após cada teste.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class VariableExpenseServiceTests {

    @Autowired VariableExpenseService service;
    @Autowired SettingsService settingsService;
    @Autowired CategoryService categoryService;

    // -------------------------------------------------------------------------
    // Regra de fechamento de fatura (invoiceClosingDay = 25)
    // -------------------------------------------------------------------------

    @Test
    void compraAteFechamentoVaiParaMesSeguinte() {
        // closingDay = 25 (default), compra no dia 25 → pagamento em mês+1
        settingsService.update(new UpdateSettingsRequest(25, null));
        LocalDate compra = LocalDate.of(2099, 6, 25);

        String paymentMonth = settingsService.calculatePaymentMonth(compra);

        assertThat(paymentMonth).isEqualTo("2099-07");
    }

    @Test
    void compraAposFechwamentoVaiParaSubsequente() {
        // closingDay = 25, compra no dia 26 → fatura do mês seguinte → paga no subsequente
        settingsService.update(new UpdateSettingsRequest(25, null));
        LocalDate compra = LocalDate.of(2099, 6, 26);

        String paymentMonth = settingsService.calculatePaymentMonth(compra);

        assertThat(paymentMonth).isEqualTo("2099-08");
    }

    @Test
    void mudancaDoClosingDayEhRefletidaNoCalculo() {
        settingsService.update(new UpdateSettingsRequest(10, null));
        // dia 10 → pagamento mês+1; dia 11 → pagamento mês+2
        assertThat(settingsService.calculatePaymentMonth(LocalDate.of(2099, 3, 10))).isEqualTo("2099-04");
        assertThat(settingsService.calculatePaymentMonth(LocalDate.of(2099, 3, 11))).isEqualTo("2099-05");
    }

    // -------------------------------------------------------------------------
    // CRUD e filtros
    // -------------------------------------------------------------------------

    @Test
    void criarDespesaCalculaCompetenceEPaymentMonth() {
        settingsService.update(new UpdateSettingsRequest(25, null));
        var req = new CreateVariableExpenseRequest(
                LocalDate.of(2099, 11, 20), "Supermercado-test",
                new BigDecimal("150.00"), null, null, null, null);

        var resp = service.create(req);

        // competence = mês da data
        assertThat(resp.competenceMonth()).isEqualTo("2099-11");
        // dia 20 <= 25 → pagamento 2099-12
        assertThat(resp.paymentMonth()).isEqualTo("2099-12");
    }

    @Test
    void paymentMonthExplicitoNaoEhSobrescrito() {
        var req = new CreateVariableExpenseRequest(
                LocalDate.of(2099, 11, 20), "Teste-explicit",
                new BigDecimal("50.00"), null, null, "2100-02", null);

        var resp = service.create(req);

        assertThat(resp.paymentMonth()).isEqualTo("2100-02");
    }

    @Test
    void filtroCompetenceRetornaSoDoMesCorreto() {
        var r1 = new CreateVariableExpenseRequest(LocalDate.of(2099, 7, 1), "A-comp",
                new BigDecimal("10.00"), null, null, null, null);
        var r2 = new CreateVariableExpenseRequest(LocalDate.of(2099, 8, 1), "B-comp",
                new BigDecimal("20.00"), null, null, null, null);
        service.create(r1);
        service.create(r2);

        var view = service.monthView("2099-07", "COMPETENCE", null);

        assertThat(view.expenses().stream().anyMatch(e -> e.description().equals("A-comp"))).isTrue();
        assertThat(view.expenses().stream().noneMatch(e -> e.description().equals("B-comp"))).isTrue();
    }

    @Test
    void filtroPaymentRetornaSoDoMesCorreto() {
        settingsService.update(new UpdateSettingsRequest(25, null));
        // dia 20 de setembro → payment = outubro
        var req = new CreateVariableExpenseRequest(LocalDate.of(2099, 9, 20), "C-pay",
                new BigDecimal("30.00"), null, null, null, null);
        service.create(req);

        var byOct = service.monthView("2099-10", "PAYMENT", null);
        var bySep = service.monthView("2099-09", "PAYMENT", null);

        assertThat(byOct.expenses().stream().anyMatch(e -> e.description().equals("C-pay"))).isTrue();
        assertThat(bySep.expenses().stream().noneMatch(e -> e.description().equals("C-pay"))).isTrue();
    }

    @Test
    void filtroCategoria() {
        var cat = categoryService.create(new CreateCategoryRequest("Cat-var-test", "#6366f1"));
        var r1 = new CreateVariableExpenseRequest(LocalDate.of(2099, 5, 1), "Com-cat",
                new BigDecimal("40.00"), cat.id(), null, null, null);
        var r2 = new CreateVariableExpenseRequest(LocalDate.of(2099, 5, 1), "Sem-cat",
                new BigDecimal("40.00"), null, null, null, null);
        service.create(r1);
        service.create(r2);

        var comCat = service.monthView("2099-05", "COMPETENCE", cat.id());
        var todas  = service.monthView("2099-05", "COMPETENCE", null);

        assertThat(comCat.expenses().stream().allMatch(e -> cat.id().equals(e.categoryId()))).isTrue();
        assertThat(todas.expenses().size()).isGreaterThanOrEqualTo(comCat.expenses().size());
    }

    @Test
    void mesInvalidoLancaExcecao() {
        assertThatThrownBy(() -> service.monthView(null, "COMPETENCE", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.monthView("2099-13", "COMPETENCE", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
