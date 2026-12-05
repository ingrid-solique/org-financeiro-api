package com.lab.orgfinanceiro.api;

import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.CreateVariableExpenseRequest;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.UpdateVariableExpenseRequest;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.VariableExpenseResponse;
import com.lab.orgfinanceiro.api.dto.VariableExpenseDtos.VariableMonthViewResponse;
import com.lab.orgfinanceiro.service.VariableExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/variable-expenses")
public class VariableExpenseController {

    private final VariableExpenseService service;

    public VariableExpenseController(VariableExpenseService service) {
        this.service = service;
    }

    /**
     * Visão mensal — parâmetros:
     *   month      YYYY-MM (obrigatório)
     *   view       COMPETENCE (default) | PAYMENT
     *   categoryId filtro opcional
     */
    @GetMapping
    public VariableMonthViewResponse monthView(
            @RequestParam String month,
            @RequestParam(defaultValue = "COMPETENCE") String view,
            @RequestParam(required = false) Long categoryId) {
        return service.monthView(month, view, categoryId);
    }

    @PostMapping
    public ResponseEntity<VariableExpenseResponse> create(
            @Valid @RequestBody CreateVariableExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public VariableExpenseResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateVariableExpenseRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
