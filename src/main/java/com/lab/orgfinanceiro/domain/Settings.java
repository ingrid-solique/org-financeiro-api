package com.lab.orgfinanceiro.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Configurações globais do sistema — singleton (id sempre = 1).
 * Criada via Flyway V1; nunca recriada pelo JPA.
 */
@Entity
@Table(name = "settings")
public class Settings {

    @Id
    private Long id = 1L;

    @Column(name = "invoice_closing_day", nullable = false)
    private int invoiceClosingDay = 25;

    @Column(name = "invoice_due_day", nullable = false)
    private int invoiceDueDay = 10;

    protected Settings() {}

    public Long getId() { return id; }

    public int getInvoiceDueDay() { return invoiceDueDay; }
    public void setInvoiceDueDay(int invoiceDueDay) { this.invoiceDueDay = invoiceDueDay; }

    public int getInvoiceClosingDay() { return invoiceClosingDay; }
    public void setInvoiceClosingDay(int invoiceClosingDay) {
        this.invoiceClosingDay = invoiceClosingDay;
    }
}
