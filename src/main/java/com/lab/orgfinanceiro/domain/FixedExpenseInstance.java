package com.lab.orgfinanceiro.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "fixed_expense_instance", uniqueConstraints = {
        @UniqueConstraint(name = "uq_fixed_expense_instance",
                columnNames = {"fixed_expense_id", "month"})
})
public class FixedExpenseInstance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fixed_expense_id")
    private FixedExpense fixedExpense;

    @Column(nullable = false, length = 7)
    private String month;              // '2026-12'

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private boolean paid = false;

    @Column(name = "paid_date")
    private LocalDate paidDate;

    protected FixedExpenseInstance() {
    }

    public FixedExpenseInstance(FixedExpense fixedExpense, String month,
                                LocalDate dueDate, BigDecimal amount) {
        this.fixedExpense = fixedExpense;
        this.month = month;
        this.dueDate = dueDate;
        this.amount = amount;
    }

    public Long getId() { return id; }
    public FixedExpense getFixedExpense() { return fixedExpense; }
    public String getMonth() { return month; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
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
