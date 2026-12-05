package com.lab.orgfinanceiro.api;

import com.lab.orgfinanceiro.api.dto.CardInvoiceDtos.CardInvoiceResponse;
import com.lab.orgfinanceiro.api.dto.CardInvoiceDtos.PayInvoiceRequest;
import com.lab.orgfinanceiro.service.CardInvoiceService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/card-invoices")
public class CardInvoiceController {

    private final CardInvoiceService service;

    public CardInvoiceController(CardInvoiceService service) {
        this.service = service;
    }

    /** Fatura do mês de pagamento (YYYY-MM): compras, total e total por categoria. */
    @GetMapping("/{month}")
    public CardInvoiceResponse get(@PathVariable String month) {
        return service.get(month);
    }

    /** Paga (ou desfaz) a fatura inteira: marca todas as compras do mês. */
    @PatchMapping("/{month}/pay")
    public CardInvoiceResponse pay(@PathVariable String month, @Valid @RequestBody PayInvoiceRequest request) {
        return service.setPaid(month, request.paid());
    }
}
