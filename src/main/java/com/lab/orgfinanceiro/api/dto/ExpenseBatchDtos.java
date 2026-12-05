package com.lab.orgfinanceiro.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * DTOs do endpoint unificado POST /api/expenses
 * Suporta três tipos de lançamento:
 *   UNIQUE      — ocorrência única (vai para variable_expense)
 *   FIXED       — despesa fixa recorrente (vai para fixed_expense)
 *   INSTALLMENT — parcelada (cria N lançamentos em variable_expense)
 */
public final class ExpenseBatchDtos {

    private ExpenseBatchDtos() {}

    public enum ExpenseType { UNIQUE, FIXED, INSTALLMENT }

    public record InstallmentValue(
            @Min(1) int number,
            @NotNull @Positive BigDecimal amount
    ) {}

    public record CreateExpenseRequest(
            @NotNull ExpenseType type,

            @NotBlank @Size(max = 200) String description,

            /** Valor total (UNIQUE/FIXED) ou valor de cada parcela quando todas iguais. */
            @NotNull @Positive BigDecimal amount,

            @NotNull LocalDate date,

            Long categoryId,

            @Size(max = 300) String notes,

            // ---- FIXED only ----
            /** Dia do vencimento (1–28), obrigatório quando type=FIXED. */
            @Min(1) @Max(28) Integer dueDay,

            // ---- INSTALLMENT only ----
            /** Número total de parcelas, obrigatório quando type=INSTALLMENT. */
            @Min(2) @Max(360) Integer installments,

            /**
             * Quando true, todas as parcelas usam `amount`.
             * Quando false, `installmentValues` deve ter exatamente `installments` entradas.
             */
            Boolean equalInstallments,

            /**
             * Valores individuais de cada parcela (usado quando equalInstallments=false).
             * O índice 0 corresponde à parcela 1.
             */
            List<@NotNull @Positive BigDecimal> installmentValues,

            /** Mês de pagamento da 1ª parcela (ou da despesa única). Calculado se omitido. */
            String paymentMonth
    ) {}
}
