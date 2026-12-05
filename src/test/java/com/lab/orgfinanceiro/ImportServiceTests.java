package com.lab.orgfinanceiro;

import com.lab.orgfinanceiro.api.dto.CategoryDtos.CreateCategoryRequest;
import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.CreateExpenseRequest;
import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.ExpenseType;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ConfirmImportRequest;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportPreviewResponse;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportResultResponse;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportRowRequest;
import com.lab.orgfinanceiro.api.dto.ImportDtos.PreviewRow;
import com.lab.orgfinanceiro.api.dto.ImportDtos.RowKind;
import com.lab.orgfinanceiro.api.dto.ImportDtos.RowStatus;
import com.lab.orgfinanceiro.api.dto.SettingsDtos.UpdateSettingsRequest;
import com.lab.orgfinanceiro.domain.ExpenseSource;
import com.lab.orgfinanceiro.service.CardInvoiceService;
import com.lab.orgfinanceiro.service.CategoryService;
import com.lab.orgfinanceiro.service.ExpenseBatchService;
import com.lab.orgfinanceiro.service.ImportPreviewService;
import com.lab.orgfinanceiro.service.ImportService;
import com.lab.orgfinanceiro.service.SettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Importação do Nubank ponta a ponta no serviço. Usa CSVs com datas em 2099 e rollback:
 * não depende do que já existe no banco nem deixa nada nele.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ImportServiceTests {

    private static final String FILE = "Nubank_2099-03-08.csv";
    private static final String CSV = csv(
            "2099-02-10,Loja Zzteste Um - Parcela 2/3,\"120,50\"",
            "2099-02-11,Loja Zzteste Dois,\"30,00\"",
            "2099-02-12,Pagamento recebido,\"- 500,00\"",
            "2099-02-13,Estorno Loja Zzteste,\"- 10,00\"");

    @Autowired ImportPreviewService preview;
    @Autowired ImportService imports;
    @Autowired CardInvoiceService invoices;
    @Autowired CategoryService categories;
    @Autowired ExpenseBatchService batch;
    @Autowired SettingsService settings;

    private static String csv(String... lines) {
        return "date,title,amount\n" + String.join("\n", lines) + "\n";
    }

    private ImportPreviewResponse preview(String fileName, String content) {
        return preview.preview(fileName, content.getBytes(StandardCharsets.UTF_8));
    }

    private ImportResultResponse confirmNewRows(ImportPreviewResponse p) {
        List<ImportRowRequest> rows = p.rows().stream().filter(r -> r.status() == RowStatus.NEW)
                .map(r -> new ImportRowRequest(r.date(), r.description(), r.amount(), r.installmentInfo(),
                        r.suggestedCategoryId(), r.paymentMonth(), r.externalId()))
                .toList();
        return imports.confirm(new ConfirmImportRequest(p.fileName(), rows));
    }

    @Test
    void previewClassificaALinhasEUsaOMesDoNomeDoArquivo() {
        var p = preview(FILE, CSV);

        assertThat(p.paymentMonth()).isEqualTo("2099-03");
        PreviewRow compra = p.rows().get(0);
        assertThat(compra.description()).isEqualTo("Loja Zzteste Um");
        assertThat(compra.installmentInfo()).isEqualTo("2/3");
        assertThat(compra.status()).isEqualTo(RowStatus.NEW);
        assertThat(compra.paymentMonth()).isEqualTo("2099-03");
        assertThat(p.rows().get(2).kind()).isEqualTo(RowKind.PAYMENT);
        assertThat(p.rows().get(2).status()).isEqualTo(RowStatus.IGNORED);
        assertThat(p.rows().get(3).kind()).isEqualTo(RowKind.REFUND);
        assertThat(p.summary().newCount()).isEqualTo(2);
        assertThat(p.summary().ignoredCount()).isEqualTo(2);
        assertThat(p.summary().newTotal()).isEqualByComparingTo("150.50");
    }

    @Test
    void semDataNoNomeUsaARegraDoFechamento() {
        settings.update(new UpdateSettingsRequest(25, null));

        var p = preview("fatura.csv", csv("2099-05-10,Loja Zzteste,\"10,00\""));

        assertThat(p.paymentMonth()).isEqualTo("2099-06"); // dia 10 <= 25: vence no mês seguinte
    }

    @Test
    void linhaInvalidaApareceComMotivoEAsOutrasContinuam() {
        var p = preview(FILE, csv("2099-13-40,A,\"1,00\"", "2099-02-10,B Zzteste,\"2,00\""));

        assertThat(p.rows().get(0).status()).isEqualTo(RowStatus.INVALID);
        assertThat(p.rows().get(0).statusReason()).contains("Data inválida");
        assertThat(p.rows().get(1).status()).isEqualTo(RowStatus.NEW);
    }

    @Test
    void sugereCategoriaPeloHistoricoDoEstabelecimento() {
        var cat = categories.create(new CreateCategoryRequest("Cat-hist-imp", "#6366f1"));
        batch.create(new CreateExpenseRequest(ExpenseType.UNIQUE, "Padaria Zzteste", new BigDecimal("10.00"),
                LocalDate.of(2099, 1, 5), cat.id(), null, null, null, null, null, "2099-02"));

        var row = preview(FILE, csv("2099-02-10,PADARIA ZZTESTE,\"20,00\"")).rows().get(0);

        assertThat(row.suggestedCategoryId()).isEqualTo(cat.id());
        assertThat(row.suggestionSource()).isEqualTo("HISTORY");
    }

    @Test
    void sugereCategoriaPorPalavraComumQuandoACategoriaExiste() {
        var transporte = categories.findAll().stream().filter(c -> c.name().equalsIgnoreCase("Transporte"))
                .findFirst().orElseGet(() -> categories.create(new CreateCategoryRequest("Transporte", "#f97316")));

        var row = preview(FILE, csv("2099-02-10,Uber Zzteste,\"20,00\"")).rows().get(0);

        assertThat(row.suggestedCategoryId()).isEqualTo(transporte.id());
        assertThat(row.suggestionSource()).isEqualTo("KEYWORD");
    }

    @Test
    void confirmarGravaComprasNaFaturaDoMesDePagamento() {
        var result = confirmNewRows(preview(FILE, CSV));

        assertThat(result.imported()).isEqualTo(2);
        assertThat(result.batchId()).isNotNull();
        assertThat(result.total()).isEqualByComparingTo("150.50");
        var invoice = invoices.get("2099-03");
        assertThat(invoice.total()).isEqualByComparingTo("150.50");
        assertThat(invoice.purchases()).allMatch(p -> p.source() == ExpenseSource.NUBANK);
        assertThat(invoice.purchases()).anyMatch(p -> "2/3".equals(p.installmentInfo())
                && p.competenceMonth().equals("2099-02"));
    }

    @Test
    void importarDeNovoNaoDuplicaENaoCriaLote() {
        confirmNewRows(preview(FILE, CSV));

        var again = preview(FILE, CSV);
        assertThat(again.summary().newCount()).isZero();
        assertThat(again.summary().duplicateCount()).isEqualTo(2);

        var rows = again.rows().stream().filter(r -> r.status() == RowStatus.DUPLICATE)
                .map(r -> new ImportRowRequest(r.date(), r.description(), r.amount(), r.installmentInfo(),
                        null, r.paymentMonth(), r.externalId())).toList();
        var result = imports.confirm(new ConfirmImportRequest(FILE, rows));

        assertThat(result.imported()).isZero();
        assertThat(result.skippedDuplicates()).isEqualTo(2);
        assertThat(result.batchId()).isNull();
        assertThat(invoices.get("2099-03").purchases()).hasSize(2);
    }

    @Test
    void duasComprasIguaisNoMesmoDiaSaoAmbasImportadas() {
        var p = preview(FILE, csv("2099-02-10,Cafe Zzteste,\"8,00\"", "2099-02-10,Cafe Zzteste,\"8,00\""));

        assertThat(p.rows().get(0).externalId()).isNotEqualTo(p.rows().get(1).externalId());
        assertThat(confirmNewRows(p).imported()).isEqualTo(2);
    }

    @Test
    void desfazerOLoteRemoveSoAsComprasDele() {
        var result = confirmNewRows(preview(FILE, CSV));

        imports.delete(result.batchId());

        assertThat(invoices.get("2099-03").purchases()).isEmpty();
        assertThat(imports.list()).noneMatch(b -> b.id().equals(result.batchId()));
        assertThatThrownBy(() -> imports.delete(result.batchId())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void confirmarRejeitaCategoriaInexistente() {
        var row = new ImportRowRequest(LocalDate.of(2099, 2, 10), "X Zzteste", new BigDecimal("1.00"), null,
                999_999_999L, "2099-03", "a".repeat(64));

        assertThatThrownBy(() -> imports.confirm(new ConfirmImportRequest(FILE, List.of(row))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
