package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.CreateVariableExpenseRequest;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.UpdateVariableExpenseRequest;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.VariableExpenseResponse;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.VariableMonthViewResponse;
import com.lab.orgfinanceiro.domain.ExpenseSource;
import com.lab.orgfinanceiro.domain.VariableExpense;
import com.lab.orgfinanceiro.repository.CategoryRepository;
import com.lab.orgfinanceiro.repository.VariableExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class VariableExpenseService {

    private static final Pattern MONTH_RE = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

    private final VariableExpenseRepository repository;
    private final CategoryRepository categoryRepository;
    private final SettingsService settingsService;

    public VariableExpenseService(VariableExpenseRepository repository,
                                  CategoryRepository categoryRepository,
                                  SettingsService settingsService) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
        this.settingsService = settingsService;
    }

    /** Lista do mês com suporte a dois modos: COMPETENCE (default) ou PAYMENT. */
    @Transactional(readOnly = true)
    public VariableMonthViewResponse monthView(String month, String viewMode, Long categoryId) {
        validateMonth(month);
        boolean byPayment = "PAYMENT".equalsIgnoreCase(viewMode);
        List<VariableExpense> expenses = byPayment
                ? repository.findByPaymentMonth(month, categoryId)
                : repository.findByCompetenceMonth(month, categoryId);

        BigDecimal total = expenses.stream()
                .map(VariableExpense::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new VariableMonthViewResponse(
                month,
                byPayment ? "PAYMENT" : "COMPETENCE",
                expenses.stream().map(this::toResponse).toList(),
                total
        );
    }

    @Transactional
    public VariableExpenseResponse create(CreateVariableExpenseRequest request) {
        var category = request.categoryId() != null
                ? categoryRepository.findById(request.categoryId())
                        .orElseThrow(() -> new IllegalArgumentException("Categoria " + request.categoryId() + " não encontrada"))
                : null;

        // Mês de competência derivado da data da compra
        String competenceMonth = SettingsService.formatMonth(YearMonth.from(request.date()));

        // Mês de pagamento: usa o informado ou calcula pela regra
        String paymentMonth = (request.paymentMonth() != null && !request.paymentMonth().isBlank())
                ? request.paymentMonth()
                : settingsService.calculatePaymentMonth(request.date());

        var expense = new VariableExpense(
                request.date(), request.description(), request.amount(),
                category, ExpenseSource.MANUAL, competenceMonth, paymentMonth);
        expense.setInstallmentInfo(request.installmentInfo());
        expense.setNotes(request.notes());

        return toResponse(repository.save(expense));
    }

    @Transactional
    public VariableExpenseResponse update(Long id, UpdateVariableExpenseRequest request) {
        var expense = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Despesa variável " + id + " não encontrada"));

        var category = request.categoryId() != null
                ? categoryRepository.findById(request.categoryId())
                        .orElseThrow(() -> new IllegalArgumentException("Categoria " + request.categoryId() + " não encontrada"))
                : null;

        expense.setDate(request.date());
        expense.setDescription(request.description());
        expense.setAmount(request.amount());
        expense.setCategory(category);
        expense.setInstallmentInfo(request.installmentInfo());
        expense.setCompetenceMonth(SettingsService.formatMonth(YearMonth.from(request.date())));
        expense.setPaymentMonth(request.paymentMonth());
        expense.setNotes(request.notes());

        return toResponse(expense);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new IllegalArgumentException("Despesa variável " + id + " não encontrada");
        }
        repository.deleteById(id);
    }

    private void validateMonth(String month) {
        if (month == null || !MONTH_RE.matcher(month).matches()) {
            throw new IllegalArgumentException("Parâmetro 'month' obrigatório no formato YYYY-MM");
        }
    }

    VariableExpenseResponse toResponse(VariableExpense v) {
        var cat = v.getCategory();
        return new VariableExpenseResponse(
                v.getId(), v.getDate(), v.getDescription(), v.getAmount(),
                cat != null ? cat.getId() : null,
                cat != null ? cat.getName() : null,
                cat != null ? cat.getColor() : null,
                v.getSource(), v.getInstallmentInfo(),
                v.getCompetenceMonth(), v.getPaymentMonth(),
                v.getNotes(), v.isPaid(), v.getPaidDate()
        );
    }
}
