package com.lab.orgfinanceiro.api;

import com.lab.orgfinanceiro.api.dto.ExpenseListDtos.ExpenseListResponse;
import com.lab.orgfinanceiro.service.ExpenseListService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseListController {

    private final ExpenseListService service;

    public ExpenseListController(ExpenseListService service) {
        this.service = service;
    }

    /** Lista única do mês (YYYY-MM): vencidas, a vencer e pagas, nessa ordem. */
    @GetMapping
    public ExpenseListResponse list(@RequestParam String month) {
        return service.list(month);
    }
}
