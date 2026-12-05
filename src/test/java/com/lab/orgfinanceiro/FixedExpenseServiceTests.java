package com.lab.orgfinanceiro;

import com.lab.orgfinanceiro.api.dto.CategoryDtos.CreateCategoryRequest;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.CreateFixedExpenseRequest;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.UpdateFixedExpenseRequest;
import com.lab.orgfinanceiro.service.CategoryService;
import com.lab.orgfinanceiro.service.FixedExpenseService;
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
 * Testes de integração: validam lógica de negócio que não é trivial via API.
 * - Usam mês 2099-xx para não colidir com dados reais do banco.
 * - @Transactional garante rollback automático: nada persiste após cada teste.
 * - Filtram sempre pelo fixedExpenseId da despesa criada no próprio teste.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FixedExpenseServiceTests {

    @Autowired FixedExpenseService fixedExpenseService;
    @Autowired CategoryService categoryService;

    // -------------------------------------------------------------------------
    // Geração de instâncias mensais
    // -------------------------------------------------------------------------

    @Test
    void geracaoDeInstanciasEhIdempotente() {
        var cat = categoryService.create(new CreateCategoryRequest("Cat-idemp", "#EF4444"));
        var def = fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Fixa-idemp", new BigDecimal("2500.00"), 10, cat.id()));

        // Duas chamadas consecutivas para o mesmo mês
        var v1 = fixedExpenseService.monthView("2099-01");
        var v2 = fixedExpenseService.monthView("2099-01");

        // A instância desta fixa específica aparece exatamente 1x nas duas chamadas
        long count1 = v1.instances().stream().filter(i -> i.fixedExpenseId().equals(def.id())).count();
        long count2 = v2.instances().stream().filter(i -> i.fixedExpenseId().equals(def.id())).count();
        assertThat(count1).isEqualTo(1);
        assertThat(count2).isEqualTo(1);
    }

    @Test
    void dueDateUsaDueDayDoMes() {
        var cat = categoryService.create(new CreateCategoryRequest("Cat-dueday", "#EF4444"));
        var def = fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Fixa-dueday", new BigDecimal("1000.00"), 15, cat.id()));

        var view = fixedExpenseService.monthView("2099-03");

        var instance = view.instances().stream()
                .filter(i -> i.fixedExpenseId().equals(def.id()))
                .findFirst().orElseThrow();
        assertThat(instance.dueDate()).isEqualTo(LocalDate.of(2099, 3, 15));
    }

    @Test
    void despesaInativaNaoGeraInstancia() {
        var cat = categoryService.create(new CreateCategoryRequest("Cat-inativa", "#EF4444"));
        var def = fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Fixa-inativa", new BigDecimal("39.90"), 5, cat.id()));
        fixedExpenseService.update(def.id(),
                new UpdateFixedExpenseRequest("Fixa-inativa", new BigDecimal("39.90"), 5, cat.id(), false));

        var view = fixedExpenseService.monthView("2099-02");

        long count = view.instances().stream()
                .filter(i -> i.fixedExpenseId().equals(def.id()))
                .count();
        assertThat(count).isZero();
    }

    // -------------------------------------------------------------------------
    // Pagamento
    // -------------------------------------------------------------------------

    @Test
    void marcarPagoAlteraStatusEGravaPaidDate() {
        var cat = categoryService.create(new CreateCategoryRequest("Cat-pago", "#EF4444"));
        var def = fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Fixa-pago", new BigDecimal("2500.00"), 10, cat.id()));
        var view = fixedExpenseService.monthView("2099-04");
        var instance = view.instances().stream()
                .filter(i -> i.fixedExpenseId().equals(def.id()))
                .findFirst().orElseThrow();

        var paid = fixedExpenseService.markPaid(instance.id(), true);
        assertThat(paid.paid()).isTrue();
        assertThat(paid.paidDate()).isEqualTo(LocalDate.now());

        var unpaid = fixedExpenseService.markPaid(instance.id(), false);
        assertThat(unpaid.paid()).isFalse();
        assertThat(unpaid.paidDate()).isNull();
    }

    // -------------------------------------------------------------------------
    // Validações de entrada
    // -------------------------------------------------------------------------

    @Test
    void mesInvalidoLancaExcecao() {
        assertThatThrownBy(() -> fixedExpenseService.monthView("2099-13"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixedExpenseService.monthView(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixedExpenseService.monthView("dezembro"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findAllResolveCategoriaSemLazyException() {
        var cat = categoryService.create(new CreateCategoryRequest("Cat-lazy", "#EF4444"));
        var def = fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Fixa-lazy", new BigDecimal("1000.00"), 10, cat.id()));

        // findAll é @Transactional(readOnly=true); acessar categoryName não pode lançar LazyInitializationException
        var all = fixedExpenseService.findAll();
        assertThat(all.stream().anyMatch(r -> r.id().equals(def.id()) && "Cat-lazy".equals(r.categoryName()))).isTrue();
    }
}
