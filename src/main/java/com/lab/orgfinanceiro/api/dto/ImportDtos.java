package com.lab.orgfinanceiro.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ImportDtos {

    private ImportDtos() {}

    /** PURCHASE: compra. PAYMENT: pagamento da fatura anterior. REFUND: estorno/crédito. */
    public enum RowKind { PURCHASE, PAYMENT, REFUND }

    /** NEW: será importada. DUPLICATE: já importada. IGNORED: não é compra. INVALID: linha com erro. */
    public enum RowStatus { NEW, DUPLICATE, IGNORED, INVALID }

    public record PreviewRow(
            int line,
            LocalDate date,
            String title,
            String description,
            BigDecimal amount,
            String installmentInfo,
            RowKind kind,
            RowStatus status,
            String statusReason,
            Long suggestedCategoryId,
            String suggestedCategoryName,
            /** HISTORY (já categorizou esse estabelecimento) ou KEYWORD (palavra comum). */
            String suggestionSource,
            String paymentMonth,
            String externalId
    ) {}

    public record PreviewSummary(int newCount, int duplicateCount, int ignoredCount, int invalidCount,
                                 BigDecimal newTotal) {}

    public record ImportPreviewResponse(
            String fileName,
            /** Mês de pagamento sugerido para a fatura inteira (YYYY-MM). */
            String paymentMonth,
            List<PreviewRow> rows,
            PreviewSummary summary
    ) {}

    public record ImportRowRequest(
            @NotNull LocalDate date,
            @NotBlank @Size(max = 200) String description,
            @NotNull @Positive BigDecimal amount,
            @Size(max = 20) String installmentInfo,
            Long categoryId,
            @NotBlank @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "use o formato YYYY-MM")
            String paymentMonth,
            @NotBlank @Pattern(regexp = "^[0-9a-f]{64}$", message = "identificador inválido")
            String externalId
    ) {}

    public record ConfirmImportRequest(
            @NotBlank @Size(max = 200) String fileName,
            @NotEmpty @Size(max = 5000) List<@Valid ImportRowRequest> rows
    ) {}

    public record ImportResultResponse(Long batchId, int imported, int skippedDuplicates, BigDecimal total) {}

    public record ImportBatchResponse(Long id, String fileName, Instant importedAt, int rowCount, BigDecimal total) {}
}
