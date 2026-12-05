package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.CreateFixedExpenseRequest;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.FixedExpenseResponse;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.InstanceResponse;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.MonthViewResponse;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.UpdateFixedExpenseRequest;
import com.lab.orgfinanceiro.domain.FixedExpense;
import com.lab.orgfinanceiro.domain.FixedExpenseInstance;
import com.lab.orgfinanceiro.repository.CategoryRepository;
import com.lab.orgfinanceiro.repository.FixedExpenseInstanceRepository;
import com.lab.orgfinanceiro.repository.FixedExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class FixedExpenseService {

    private static final Pattern MONTH_PATTERN = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

    private final FixedExpenseRepository fixedExpenseRepository;
    private final FixedExpenseInstanceRepository instanceRepository;
    private final CategoryRepository categoryRepository;

    public FixedExpenseService(FixedExpenseRepository fixedExpenseRepository,
                               FixedExpenseInstanceRepository instanceRepository,
                               CategoryRepository categoryRepository) {
        this.fixedExpenseRepository = fixedExpenseRepository;
        this.instanceRepository = instanceRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<FixedExpenseResponse> findAll() {
        return fixedExpenseRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public FixedExpenseResponse create(CreateFixedExpenseRequest request) {
        var category = resolveCategory(request.categoryId());
        var expense = new FixedExpense(request.description(), request.amount(), request.dueDay(), category);
        expense = fixedExpenseRepository.save(expense);
        return toResponse(expense);
    }

    @Transactional
    public FixedExpenseResponse update(Long id, UpdateFixedExpenseRequest request) {
        var expense = fixedExpenseRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Despesa fixa " + id + " não encontrada"));
        var category = resolveCategory(request.categoryId());
        expense.setDescription(request.description());
        expense.setAmount(request.amount());
        expense.setDueDay(request.dueDay());
        expense.setCategory(category);
        expense.setActive(request.active());
        return toResponse(expense);
    }

    @Transactional
    public void delete(Long id) {
        if (!fixedExpenseRepository.existsById(id)) {
            throw new IllegalArgumentException("Despesa fixa " + id + " não encontrada");
        }
        fixedExpenseRepository.deleteById(id);
    }

    /**
     * Retorna a visão do mês, gerando (de forma idempotente) as instâncias
     * das despesas fixas ativas que ainda não existem para o mês informado.
     */
    @Transactional
    public MonthViewResponse monthView(String month) {
        var yearMonth = parseMonth(month);

        ensureInstancesForMonth(yearMonth);

        var instances = instanceRepository.findByMonthOrderByDueDate(month);
        var totalPaid = sum(instances.stream().filter(FixedExpenseInstance::isPaid).toList());
        var totalPending = sum(instances.stream().filter(i -> !i.isPaid()).toList());

        return new MonthViewResponse(
                month,
                instances.stream().map(this::toInstanceResponse).toList(),
                totalPaid,
                totalPending
        );
    }

    @Transactional
    public InstanceResponse markPaid(Long instanceId, boolean paid) {
        var instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new IllegalArgumentException("Instância " + instanceId + " não encontrada"));
        if (paid) {
            instance.markPaid();
        } else {
            instance.markUnpaid();
        }
        return toInstanceResponse(instance);
    }

    private void ensureInstancesForMonth(YearMonth yearMonth) {
        var month = String.format("%04d-%02d", yearMonth.getYear(), yearMonth.getMonthValue());
        var activeExpenses = fixedExpenseRepository.findByActiveTrue();

        for (FixedExpense expense : activeExpenses) {
            if (instanceRepository.findByFixedExpenseIdAndMonth(expense.getId(), month).isEmpty()) {
                var dueDate = LocalDate.of(yearMonth.getYear(), yearMonth.getMonth(), expense.getDueDay());
                instanceRepository.save(new FixedExpenseInstance(expense, month, dueDate, expense.getAmount()));
            }
        }
    }

    private YearMonth parseMonth(String month) {
        if (month == null || !MONTH_PATTERN.matcher(month).matches()) {
            throw new IllegalArgumentException("Parâmetro 'month' obrigatório no formato YYYY-MM, ex: 2026-12");
        }
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Mês inválido: " + month);
        }
    }

    private com.lab.orgfinanceiro.domain.Category resolveCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("Categoria " + categoryId + " não encontrada"));
    }

    private BigDecimal sum(List<FixedExpenseInstance> instances) {
        return instances.stream()
                .map(FixedExpenseInstance::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private FixedExpenseResponse toResponse(FixedExpense e) {
        return new FixedExpenseResponse(
                e.getId(), e.getDescription(), e.getAmount(), e.getDueDay(),
                e.getCategory() != null ? e.getCategory().getId() : null,
                e.getCategory() != null ? e.getCategory().getName() : null,
                e.isActive()
        );
    }

    private InstanceResponse toInstanceResponse(FixedExpenseInstance i) {
        var expense = i.getFixedExpense();
        return new InstanceResponse(
                i.getId(), expense.getId(), expense.getDescription(),
                expense.getCategory() != null ? expense.getCategory().getName() : null,
                i.getAmount(), i.getDueDate(), i.isPaid(), i.getPaidDate()
        );
    }
}
