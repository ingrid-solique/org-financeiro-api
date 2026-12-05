package com.lab.orgfinanceiro;

import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.CreateExpenseRequest;
import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.ExpenseType;
import com.lab.orgfinanceiro.api.dto.SettingsDtos.UpdateSettingsRequest;
import com.lab.orgfinanceiro.service.ExpenseBatchService;
import com.lab.orgfinanceiro.service.SettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testes do lançamento unificado. Usam datas em 2099 e rollback automático,
 * então não deixam nada no banco.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ExpenseBatchServiceTests {

    @Autowired ExpenseBatchService service;
    @Autowired SettingsService settingsService;

    private CreateExpenseRequest installment(String amount, int n, boolean equal, List<BigDecimal> values) {
        return new CreateExpenseRequest(ExpenseType.INSTALLMENT, "Parcelada-test",
                new BigDecimal(amount), LocalDate.of(2099, 1, 10), null, null,
                null, n, equal, values, null);
    }

    @Test
    void parcelasIguaisDividemOTotalEPagamentoAvancaUmMesPorParcela() {
        settingsService.update(new UpdateSettingsRequest(25, null));

        var result = service.create(installment("100.00", 3, true, null));

        var parcelas = result.variableExpenses();
        assertThat(parcelas).hasSize(3);
        assertThat(parcelas.get(0).installmentInfo()).isEqualTo("1/3");
        assertThat(parcelas.get(2).installmentInfo()).isEqualTo("3/3");
        // dia 10 <= 25 -> 1ª parcela paga em 2099-02, depois 03 e 04
        assertThat(parcelas.get(0).paymentMonth()).isEqualTo("2099-02");
        assertThat(parcelas.get(1).paymentMonth()).isEqualTo("2099-03");
        assertThat(parcelas.get(2).paymentMonth()).isEqualTo("2099-04");
        // soma preservada: 33.33 + 33.33 + 33.34
        BigDecimal soma = parcelas.stream().map(p -> p.amount()).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(soma).isEqualByComparingTo("100.00");
        assertThat(parcelas.get(2).amount()).isEqualByComparingTo("33.34");
        // competência também avança: cada parcela fica no seu mês
        assertThat(parcelas.get(0).competenceMonth()).isEqualTo("2099-01");
        assertThat(parcelas.get(1).competenceMonth()).isEqualTo("2099-02");
        assertThat(parcelas.get(2).competenceMonth()).isEqualTo("2099-03");
    }

    @Test
    void compraNoDia31NaoQuebraNosMesesCurtos() {
        var req = new CreateExpenseRequest(ExpenseType.INSTALLMENT, "Dia31-test",
                new BigDecimal("30.00"), LocalDate.of(2099, 1, 31), null, null,
                null, 3, true, null, null);

        var parcelas = service.create(req).variableExpenses();

        assertThat(parcelas.get(0).date()).isEqualTo(LocalDate.of(2099, 1, 31));
        assertThat(parcelas.get(1).date()).isEqualTo(LocalDate.of(2099, 2, 28));
        assertThat(parcelas.get(2).date()).isEqualTo(LocalDate.of(2099, 3, 31));
        assertThat(parcelas.get(1).competenceMonth()).isEqualTo("2099-02");
    }

    @Test
    void parcelasComValoresInformadosUsamCadaValor() {
        var valores = List.of(new BigDecimal("50.00"), new BigDecimal("30.00"), new BigDecimal("20.00"));

        var result = service.create(installment("100.00", 3, false, valores));

        var parcelas = result.variableExpenses();
        assertThat(parcelas.get(0).amount()).isEqualByComparingTo("50.00");
        assertThat(parcelas.get(1).amount()).isEqualByComparingTo("30.00");
        assertThat(parcelas.get(2).amount()).isEqualByComparingTo("20.00");
    }

    @Test
    void quantidadeDeValoresDiferenteDoNumeroDeParcelasEhRejeitada() {
        var valores = List.of(new BigDecimal("50.00"), new BigDecimal("50.00"));

        assertThatThrownBy(() -> service.create(installment("100.00", 3, false, valores)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void virada_de_ano_no_pagamento_das_parcelas() {
        settingsService.update(new UpdateSettingsRequest(25, null));
        var req = new CreateExpenseRequest(ExpenseType.INSTALLMENT, "Virada-test",
                new BigDecimal("40.00"), LocalDate.of(2099, 11, 10), null, null,
                null, 3, true, null, null);

        var parcelas = service.create(req).variableExpenses();

        // dia 10 <= 25 -> 1ª paga em 2099-12, depois 2100-01 e 2100-02
        assertThat(parcelas.get(0).paymentMonth()).isEqualTo("2099-12");
        assertThat(parcelas.get(1).paymentMonth()).isEqualTo("2100-01");
        assertThat(parcelas.get(2).paymentMonth()).isEqualTo("2100-02");
    }

    @Test
    void despesaUnicaCriaUmaVariavel() {
        var req = new CreateExpenseRequest(ExpenseType.UNIQUE, "Unica-test",
                new BigDecimal("15.00"), LocalDate.of(2099, 5, 5), null, null,
                null, null, null, null, null);

        var result = service.create(req);

        assertThat(result.variableExpenses()).hasSize(1);
        assertThat(result.fixedExpense()).isNull();
    }

    @Test
    void despesaFixaExigeDiaDeVencimento() {
        var req = new CreateExpenseRequest(ExpenseType.FIXED, "Fixa-test",
                new BigDecimal("80.00"), LocalDate.of(2099, 5, 5), null, null,
                null, null, null, null, null);

        assertThatThrownBy(() -> service.create(req)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void despesaFixaCriaDefinicaoSemLancamentoVariavel() {
        var req = new CreateExpenseRequest(ExpenseType.FIXED, "Fixa-ok-test",
                new BigDecimal("80.00"), LocalDate.of(2099, 5, 5), null, null,
                12, null, null, null, null);

        var result = service.create(req);

        assertThat(result.fixedExpense()).isNotNull();
        assertThat(result.variableExpenses()).isEmpty();
    }
}
