package com.lab.orgfinanceiro;

import com.lab.orgfinanceiro.api.dto.CategoryDtos.CreateCategoryRequest;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.CreateFixedExpenseRequest;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.InstanceResponse;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.MonthViewResponse;
import com.lab.orgfinanceiro.repository.FixedExpenseInstanceRepository;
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

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FixedExpenseServiceTests {

    @Autowired
    private FixedExpenseService fixedExpenseService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private FixedExpenseInstanceRepository instanceRepository;

    private Long createCategory(String name) {
        return categoryService.create(new CreateCategoryRequest(name, "#EF4444")).id();
    }

    @Test
    void monthViewGeneratesInstancesIdempotently() {
        var categoryId = createCategory("Moradia");
        fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Aluguel", new BigDecimal("2500.00"), 10, categoryId));
        fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Internet", new BigDecimal("99.90"), 15, categoryId));

        // Primeira chamada gera as instâncias
        MonthViewResponse view1 = fixedExpenseService.monthView("2026-12");

        // Segunda chamada NÃO deve duplicar
        MonthViewResponse view2 = fixedExpenseService.monthView("2026-12");

        assertThat(view1.instances()).hasSize(2);
        assertThat(view2.instances()).hasSize(2);
        assertThat(view2.totalPending()).isEqualByComparingTo(new BigDecimal("2599.90"));
        assertThat(view2.totalPaid()).isEqualByComparingTo(BigDecimal.ZERO);

        // Outro mês gera instâncias independentes
        MonthViewResponse jan = fixedExpenseService.monthView("2027-01");
        assertThat(jan.instances()).hasSize(2);
    }

    @Test
    void instanceDueDateUsesDueDayOfMonth() {
        var categoryId = createCategory("Moradia");
        fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Aluguel", new BigDecimal("1000.00"), 10, categoryId));

        var view = fixedExpenseService.monthView("2026-12");

        assertThat(view.instances()).hasSize(1);
        assertThat(view.instances().get(0).dueDate()).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    @Test
    void markPaidPersistsPayment() {
        var categoryId = createCategory("Moradia");
        fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Aluguel", new BigDecimal("2500.00"), 10, categoryId));

        var view = fixedExpenseService.monthView("2026-12");
        var instanceId = view.instances().get(0).id();

        // marca pago
        InstanceResponse paid = fixedExpenseService.markPaid(instanceId, true);
        assertThat(paid.paid()).isTrue();
        assertThat(paid.paidDate()).isEqualTo(LocalDate.now());

        // o repositório reflete a persistência
        var stored = instanceRepository.findById(instanceId).orElseThrow();
        assertThat(stored.isPaid()).isTrue();
        assertThat(stored.getPaidDate()).isEqualTo(LocalDate.now());

        // desmarca
        InstanceResponse unpaid = fixedExpenseService.markPaid(instanceId, false);
        assertThat(unpaid.paid()).isFalse();
        assertThat(unpaid.paidDate()).isNull();

        var storedUnpaid = instanceRepository.findById(instanceId).orElseThrow();
        assertThat(storedUnpaid.isPaid()).isFalse();
    }

    @Test
    void inactiveFixedExpensesDoNotGenerateInstances() {
        var categoryId = createCategory("Moradia");
        var created = fixedExpenseService.create(new CreateFixedExpenseRequest(
                "Streaming", new BigDecimal("39.90"), 5, categoryId));
        fixedExpenseService.update(created.id(), new com.lab.orgfinanceiro.api.dto
                .FixedExpenseDtos.UpdateFixedExpenseRequest("Streaming", new BigDecimal("39.90"), 5, categoryId, false));

        var view = fixedExpenseService.monthView("2026-12");
        assertThat(view.instances()).isEmpty();
    }

    @Test
    void invalidMonthIsRejected() {
        assertThatThrownBy(() -> fixedExpenseService.monthView("2026-13"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixedExpenseService.monthView(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixedExpenseService.monthView("dezembro"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
