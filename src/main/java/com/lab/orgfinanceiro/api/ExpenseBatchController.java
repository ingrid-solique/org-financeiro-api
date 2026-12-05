package com.lab.orgfinanceiro.api;

import com.lab.orgfinanceiro.api.dto.ExpenseBatchDtos.CreateExpenseRequest;
import com.lab.orgfinanceiro.service.ExpenseBatchService;
import com.lab.orgfinanceiro.service.ExpenseBatchService.BatchResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseBatchController {

    private final ExpenseBatchService batchService;

    public ExpenseBatchController(ExpenseBatchService batchService) {
        this.batchService = batchService;
    }

    /**
     * Lançamento unificado de despesa.
     * type=UNIQUE      → cria 1 despesa variável
     * type=FIXED       → cria 1 definição de despesa fixa recorrente
     * type=INSTALLMENT → cria N despesas variáveis (uma por parcela)
     */
    @PostMapping
    public ResponseEntity<BatchResult> create(@Valid @RequestBody CreateExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(batchService.create(request));
    }
}
