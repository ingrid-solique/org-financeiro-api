package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.ImportDtos.ConfirmImportRequest;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportBatchResponse;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportResultResponse;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportRowRequest;
import com.lab.orgfinanceiro.domain.Category;
import com.lab.orgfinanceiro.domain.ExpenseSource;
import com.lab.orgfinanceiro.domain.ImportBatch;
import com.lab.orgfinanceiro.domain.VariableExpense;
import com.lab.orgfinanceiro.repository.CategoryRepository;
import com.lab.orgfinanceiro.repository.ImportBatchRepository;
import com.lab.orgfinanceiro.repository.VariableExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Grava a importação confirmada, lista os lotes e desfaz um lote inteiro. */
@Service
public class ImportService {

    private final VariableExpenseRepository expenseRepository;
    private final ImportBatchRepository batchRepository;
    private final CategoryRepository categoryRepository;

    public ImportService(VariableExpenseRepository expenseRepository, ImportBatchRepository batchRepository,
                         CategoryRepository categoryRepository) {
        this.expenseRepository = expenseRepository;
        this.batchRepository = batchRepository;
        this.categoryRepository = categoryRepository;
    }

    /**
     * Revalida tudo (o cliente não é confiável) e ignora linhas já importadas.
     * A constraint UNIQUE em external_id é a rede de segurança contra corrida.
     */
    @Transactional
    public ImportResultResponse confirm(ConfirmImportRequest request) {
        Map<Long, Category> categories = loadCategories(request.rows());
        Set<String> existing = new HashSet<>(expenseRepository.findExistingExternalIds(
                request.rows().stream().map(ImportRowRequest::externalId).toList()));

        Set<String> seen = new HashSet<>();
        List<VariableExpense> toSave = new ArrayList<>();
        int skipped = 0;
        for (ImportRowRequest row : request.rows()) {
            if (existing.contains(row.externalId()) || !seen.add(row.externalId())) {
                skipped++;
            } else {
                toSave.add(toEntity(row, categories));
            }
        }
        if (toSave.isEmpty()) {
            return new ImportResultResponse(null, 0, skipped, BigDecimal.ZERO);
        }

        BigDecimal total = toSave.stream().map(VariableExpense::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        var batch = batchRepository.save(
                new ImportBatch(ImportText.baseName(request.fileName()), toSave.size(), total));
        toSave.forEach(expense -> expense.setImportBatchId(batch.getId()));
        expenseRepository.saveAll(toSave);
        return new ImportResultResponse(batch.getId(), toSave.size(), skipped, total);
    }

    @Transactional(readOnly = true)
    public List<ImportBatchResponse> list() {
        return batchRepository.findAllByOrderByImportedAtDesc().stream()
                .map(b -> new ImportBatchResponse(b.getId(), b.getFileName(), b.getImportedAt(),
                        b.getRowCount(), b.getTotal()))
                .toList();
    }

    /** Desfaz a importação: remove as compras do lote e o próprio lote. */
    @Transactional
    public void delete(Long batchId) {
        if (!batchRepository.existsById(batchId)) {
            throw new IllegalArgumentException("Importação " + batchId + " não encontrada");
        }
        expenseRepository.deleteByImportBatchId(batchId);
        batchRepository.deleteById(batchId);
    }

    private Map<Long, Category> loadCategories(List<ImportRowRequest> rows) {
        Set<Long> ids = rows.stream().map(ImportRowRequest::categoryId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Category> found = categoryRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        for (Long id : ids) {
            if (!found.containsKey(id)) {
                throw new IllegalArgumentException("Categoria " + id + " não encontrada");
            }
        }
        return found;
    }

    private VariableExpense toEntity(ImportRowRequest row, Map<Long, Category> categories) {
        var expense = new VariableExpense(
                row.date(), row.description(), row.amount(),
                row.categoryId() == null ? null : categories.get(row.categoryId()),
                ExpenseSource.NUBANK,
                Months.format(YearMonth.from(row.date())), row.paymentMonth());
        expense.setInstallmentInfo(row.installmentInfo());
        expense.setExternalId(row.externalId());
        return expense;
    }
}
