package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.CreateExpenseRequest;
import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.ExpenseType;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.CreateFixedExpenseRequest;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.FixedExpenseResponse;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.CreateVariableExpenseRequest;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.VariableExpenseResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Fachada que roteia o lançamento unificado para o service correto.
 * UNIQUE / INSTALLMENT → VariableExpenseService
 * FIXED               → FixedExpenseService
 */
@Service
public class ExpenseBatchService {

    private final VariableExpenseService variableExpenseService;
    private final FixedExpenseService fixedExpenseService;
    private final SettingsService settingsService;

    public ExpenseBatchService(VariableExpenseService variableExpenseService,
                               FixedExpenseService fixedExpenseService,
                               SettingsService settingsService) {
        this.variableExpenseService = variableExpenseService;
        this.fixedExpenseService = fixedExpenseService;
        this.settingsService = settingsService;
    }

    public record BatchResult(
            ExpenseType type,
            List<VariableExpenseResponse> variableExpenses,
            FixedExpenseResponse fixedExpense
    ) {}

    @Transactional
    public BatchResult create(CreateExpenseRequest req) {
        return switch (req.type()) {
            case UNIQUE      -> createUnique(req);
            case FIXED       -> createFixed(req);
            case INSTALLMENT -> createInstallments(req);
        };
    }

    // -------------------------------------------------------------------------

    private BatchResult createUnique(CreateExpenseRequest req) {
        var resp = variableExpenseService.create(new CreateVariableExpenseRequest(
                req.date(), req.description(), req.amount(),
                req.categoryId(), null, req.paymentMonth(), req.notes()));
        return new BatchResult(ExpenseType.UNIQUE, List.of(resp), null);
    }

    private BatchResult createFixed(CreateExpenseRequest req) {
        if (req.dueDay() == null) {
            throw new IllegalArgumentException("dueDay é obrigatório para despesas fixas.");
        }
        var resp = fixedExpenseService.create(new CreateFixedExpenseRequest(
                req.description(), req.amount(), req.dueDay(), req.categoryId()));
        return new BatchResult(ExpenseType.FIXED, List.of(), resp);
    }

    private BatchResult createInstallments(CreateExpenseRequest req) {
        if (req.installments() == null || req.installments() < 2) {
            throw new IllegalArgumentException("installments deve ser ≥ 2 para despesas parceladas.");
        }
        int n = req.installments();
        boolean equal = req.equalInstallments() == null || req.equalInstallments();

        List<BigDecimal> values = resolveInstallmentValues(req, n, equal);

        // Mês de pagamento da 1ª parcela
        String firstPayment = (req.paymentMonth() != null && !req.paymentMonth().isBlank())
                ? req.paymentMonth()
                : settingsService.calculatePaymentMonth(req.date());

        List<VariableExpenseResponse> created = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String paymentMonth = shiftMonth(firstPayment, i);
            String installmentInfo = (i + 1) + "/" + n;
            // cada parcela pertence ao seu próprio mês (competência avança junto)
            LocalDate installmentDate = req.date().plusMonths(i);
            var resp = variableExpenseService.create(new CreateVariableExpenseRequest(
                    installmentDate, req.description(), values.get(i),
                    req.categoryId(), installmentInfo, paymentMonth, req.notes()));
            created.add(resp);
        }
        return new BatchResult(ExpenseType.INSTALLMENT, created, null);
    }

    private List<BigDecimal> resolveInstallmentValues(CreateExpenseRequest req, int n, boolean equal) {
        if (equal) {
            // divide igualmente; sobra de centavos vai para a última parcela
            BigDecimal each = req.amount().divide(BigDecimal.valueOf(n), 2, RoundingMode.DOWN);
            BigDecimal last = req.amount().subtract(each.multiply(BigDecimal.valueOf(n - 1)));
            List<BigDecimal> values = new ArrayList<>();
            for (int i = 0; i < n - 1; i++) values.add(each);
            values.add(last);
            return values;
        }
        // valores individuais fornecidos pelo usuário
        if (req.installmentValues() == null || req.installmentValues().size() != n) {
            throw new IllegalArgumentException(
                    "installmentValues deve ter exatamente " + n + " entradas quando equalInstallments=false.");
        }
        return req.installmentValues();
    }

    /** Avança um mês no formato YYYY-MM. */
    static String shiftMonth(String ym, int months) {
        if (months == 0) return ym;
        int year  = Integer.parseInt(ym.substring(0, 4));
        int month = Integer.parseInt(ym.substring(5, 7));
        int total = (year * 12 + month - 1) + months;
        int ny = total / 12;
        int nm = total % 12 + 1;
        return String.format("%04d-%02d", ny, nm);
    }
}
