package com.lab.orgfinanceiro.api;

import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.CreateFixedExpenseRequest;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.FixedExpenseResponse;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.InstanceResponse;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.MonthViewResponse;
import com.lab.orgfinanceiro.api.dto.FixedExpenseDtos.UpdateFixedExpenseRequest;
import com.lab.orgfinanceiro.service.FixedExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/fixed-expenses")
public class FixedExpenseController {

    private final FixedExpenseService fixedExpenseService;

    public FixedExpenseController(FixedExpenseService fixedExpenseService) {
        this.fixedExpenseService = fixedExpenseService;
    }

    @GetMapping
    public List<FixedExpenseResponse> list() {
        return fixedExpenseService.findAll();
    }

    @PostMapping
    public ResponseEntity<FixedExpenseResponse> create(@Valid @RequestBody CreateFixedExpenseRequest request) {
        var created = fixedExpenseService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public FixedExpenseResponse update(@PathVariable Long id,
                                       @Valid @RequestBody UpdateFixedExpenseRequest request) {
        return fixedExpenseService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        fixedExpenseService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Visão do mês: gera instâncias faltantes (idempotente) e retorna
     * a lista com vencimentos e status de pagamento.
     */
    @GetMapping(params = "month")
    public MonthViewResponse monthView(@RequestParam String month) {
        return fixedExpenseService.monthView(month);
    }

    /**
     * Marca/desmarca pagamento de uma instância.
     * Corpo: {"paid": true|false}
     */
    @PatchMapping("/instances/{id}/pay")
    public InstanceResponse markPaid(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        boolean paid = body.getOrDefault("paid", true);
        return fixedExpenseService.markPaid(id, paid);
    }
}
