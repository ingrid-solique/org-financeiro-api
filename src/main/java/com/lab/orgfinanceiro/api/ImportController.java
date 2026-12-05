package com.lab.orgfinanceiro.api;

import com.lab.orgfinanceiro.api.dto.ImportDtos.ConfirmImportRequest;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportBatchResponse;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportPreviewResponse;
import com.lab.orgfinanceiro.api.dto.ImportDtos.ImportResultResponse;
import com.lab.orgfinanceiro.service.ImportPreviewService;
import com.lab.orgfinanceiro.service.ImportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/imports")
public class ImportController {

    private final ImportPreviewService previewService;
    private final ImportService importService;

    public ImportController(ImportPreviewService previewService, ImportService importService) {
        this.previewService = previewService;
        this.importService = importService;
    }

    /** Lê o CSV e devolve a pré-visualização. Não grava nada. */
    @PostMapping(value = "/nubank/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportPreviewResponse preview(@RequestParam("file") MultipartFile file) throws IOException {
        String name = file.getOriginalFilename();
        if (file.isEmpty() || name == null || !name.toLowerCase().endsWith(".csv")) {
            throw new IllegalArgumentException("Envie o arquivo CSV da fatura do Nubank (.csv).");
        }
        return previewService.preview(name, file.getBytes());
    }

    /** Grava as linhas escolhidas na pré-visualização. Linhas já importadas são puladas. */
    @PostMapping("/nubank/confirm")
    public ResponseEntity<ImportResultResponse> confirm(@Valid @RequestBody ConfirmImportRequest request) {
        var result = importService.confirm(request);
        return ResponseEntity.status(result.imported() > 0 ? HttpStatus.CREATED : HttpStatus.OK).body(result);
    }

    @GetMapping
    public List<ImportBatchResponse> list() {
        return importService.list();
    }

    /** Desfaz uma importação inteira. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        importService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
