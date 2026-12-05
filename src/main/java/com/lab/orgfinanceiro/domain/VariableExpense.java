package com.lab.orgfinanceiro.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "variable_expense")
public class VariableExpense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ExpenseSource source = ExpenseSource.MANUAL;

    @Column(name = "installment_info", length = 20)
    private String installmentInfo;

    @Column(name = "competence_month", nullable = false, length = 7)
    private String competenceMonth;

    @Column(name = "payment_month", nullable = false, length = 7)
    private String paymentMonth;

    @Column(name = "import_batch_id")
    private Long importBatchId;

    @Column(length = 300)
    private String notes;

    @Column(name = "external_id", length = 64)
    private String externalId;

    @Column(nullable = false)
    private boolean paid = false;

    @Column(name = "paid_date")
    private LocalDate paidDate;

    protected VariableExpense() {}

    public VariableExpense(LocalDate date, String description, BigDecimal amount,
                           Category category, ExpenseSource source,
                           String competenceMonth, String paymentMonth) {
        this.date = date;
        this.description = description;
        this.amount = amount;
        this.category = category;
        this.source = source;
        this.competenceMonth = competenceMonth;
        this.paymentMonth = paymentMonth;
    }

    public Long getId() { return id; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public ExpenseSource getSource() { return source; }
    public String getInstallmentInfo() { return installmentInfo; }
    public void setInstallmentInfo(String installmentInfo) { this.installmentInfo = installmentInfo; }
    public String getCompetenceMonth() { return competenceMonth; }
    public void setCompetenceMonth(String competenceMonth) { this.competenceMonth = competenceMonth; }
    public String getPaymentMonth() { return paymentMonth; }
    public void setPaymentMonth(String paymentMonth) { this.paymentMonth = paymentMonth; }
    public Long getImportBatchId() { return importBatchId; }
    public void setImportBatchId(Long importBatchId) { this.importBatchId = importBatchId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public boolean isPaid() { return paid; }
    public LocalDate getPaidDate() { return paidDate; }

    public void markPaid() {
        this.paid = true;
        this.paidDate = LocalDate.now();
    }

    public void markUnpaid() {
        this.paid = false;
        this.paidDate = null;
    }
}
