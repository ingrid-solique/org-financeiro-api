package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportPreviewResponse;
import com.lab.orgfinanceiro.api.dto.ImportDtos.PreviewRow;
import com.lab.orgfinanceiro.api.dto.ImportDtos.PreviewSummary;
import com.lab.orgfinanceiro.api.dto.ImportDtos.RowKind;
import com.lab.orgfinanceiro.api.dto.ImportDtos.RowStatus;
import com.lab.orgfinanceiro.repository.VariableExpenseRepository;
import com.lab.orgfinanceiro.service.CategorySuggester.Suggestion;
import com.lab.orgfinanceiro.service.NubankCsvParser.ParsedRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Monta a pré-visualização da importação sem gravar nada. */
@Service
public class ImportPreviewService {

    /** O Nubank nomeia o arquivo com a data de vencimento: Nubank_2027-01-08.csv. */
    private static final Pattern FILE_DUE_DATE =
            Pattern.compile("Nubank_(\\d{4})-(0[1-9]|1[0-2])-\\d{2}", Pattern.CASE_INSENSITIVE);

    private final NubankCsvParser parser;
    private final CategorySuggester suggester;
    private final VariableExpenseRepository expenseRepository;
    private final SettingsService settingsService;

    public ImportPreviewService(NubankCsvParser parser, CategorySuggester suggester,
                                VariableExpenseRepository expenseRepository, SettingsService settingsService) {
        this.parser = parser;
        this.suggester = suggester;
        this.expenseRepository = expenseRepository;
        this.settingsService = settingsService;
    }

    @Transactional(readOnly = true)
    public ImportPreviewResponse preview(String fileName, byte[] content) {
        String name = ImportText.baseName(fileName);
        List<ParsedRow> parsed = parser.parse(new String(content, StandardCharsets.UTF_8));
        String paymentMonth = resolvePaymentMonth(name, parsed);

        List<String> ids = externalIds(parsed);
        Set<String> alreadyImported = existing(ids);
        var lookup = suggester.buildLookup();

        List<PreviewRow> rows = new ArrayList<>();
        for (int i = 0; i < parsed.size(); i++) {
            rows.add(toRow(parsed.get(i), ids.get(i), alreadyImported, lookup, paymentMonth));
        }
        return new ImportPreviewResponse(name, paymentMonth, rows, summarize(rows));
    }

    private PreviewRow toRow(ParsedRow p, String externalId, Set<String> alreadyImported,
                             Function<String, Optional<Suggestion>> lookup, String paymentMonth) {
        if (!p.valid()) {
            return new PreviewRow(p.line(), null, p.raw(), null, null, null, null,
                    RowStatus.INVALID, p.error(), null, null, null, null, null);
        }
        var split = ImportText.splitInstallment(p.title());
        String description = ImportText.truncate(split.description(), 200);
        var base = new RowBase(p, description, split.installmentInfo(), paymentMonth, externalId);

        if (p.amount().signum() == 0) {
            return base.with(RowKind.PURCHASE, RowStatus.INVALID, "Valor zero", null);
        }
        if (p.amount().signum() < 0) {
            boolean payment = ImportText.fold(p.title()).contains("pagamento");
            return base.with(payment ? RowKind.PAYMENT : RowKind.REFUND, RowStatus.IGNORED,
                    payment ? "Pagamento da fatura anterior, não é despesa"
                            : "Estorno ou crédito: ainda não é importado", null);
        }
        if (alreadyImported.contains(externalId)) {
            return base.with(RowKind.PURCHASE, RowStatus.DUPLICATE, "Já importada antes", null);
        }
        return base.with(RowKind.PURCHASE, RowStatus.NEW, null, lookup.apply(description).orElse(null));
    }

    /** Campos comuns de uma linha válida; só tipo, status e sugestão variam. */
    private record RowBase(ParsedRow parsed, String description, String installmentInfo,
                           String paymentMonth, String externalId) {
        PreviewRow with(RowKind kind, RowStatus status, String reason, Suggestion suggestion) {
            return new PreviewRow(parsed.line(), parsed.date(), parsed.title(), description, parsed.amount(),
                    installmentInfo, kind, status, reason,
                    suggestion == null ? null : suggestion.category().getId(),
                    suggestion == null ? null : suggestion.category().getName(),
                    suggestion == null ? null : suggestion.source(),
                    paymentMonth, externalId);
        }
    }

    /** Mesma linha repetida no arquivo (duas compras iguais no mesmo dia) ganha ordinal próprio. */
    private List<String> externalIds(List<ParsedRow> parsed) {
        Map<String, Integer> seen = new HashMap<>();
        List<String> ids = new ArrayList<>();
        for (ParsedRow p : parsed) {
            if (!p.valid()) {
                ids.add(null);
                continue;
            }
            String key = "nubank|" + p.date() + "|" + p.title() + "|" + p.amount().toPlainString();
            ids.add(sha256(key + "|" + seen.merge(key, 1, Integer::sum)));
        }
        return ids;
    }

    private Set<String> existing(List<String> ids) {
        List<String> real = ids.stream().filter(java.util.Objects::nonNull).toList();
        return real.isEmpty() ? Set.of() : new HashSet<>(expenseRepository.findExistingExternalIds(real));
    }

    private String resolvePaymentMonth(String fileName, List<ParsedRow> parsed) {
        Matcher matcher = FILE_DUE_DATE.matcher(fileName);
        if (matcher.find()) {
            return matcher.group(1) + "-" + matcher.group(2);
        }
        return parsed.stream()
                .filter(p -> p.valid() && p.amount().signum() > 0)
                .map(ParsedRow::date).max(LocalDate::compareTo)
                .map(settingsService::calculatePaymentMonth)
                .orElseGet(() -> Months.format(YearMonth.now()));
    }

    private PreviewSummary summarize(List<PreviewRow> rows) {
        int[] counts = new int[RowStatus.values().length];
        BigDecimal total = BigDecimal.ZERO;
        for (PreviewRow r : rows) {
            counts[r.status().ordinal()]++;
            if (r.status() == RowStatus.NEW) total = total.add(r.amount());
        }
        return new PreviewSummary(counts[RowStatus.NEW.ordinal()], counts[RowStatus.DUPLICATE.ordinal()],
                counts[RowStatus.IGNORED.ordinal()], counts[RowStatus.INVALID.ordinal()], total);
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
