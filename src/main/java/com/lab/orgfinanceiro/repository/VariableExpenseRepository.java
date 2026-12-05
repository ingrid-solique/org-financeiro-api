package com.lab.orgfinanceiro.repository;

import com.lab.orgfinanceiro.domain.VariableExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VariableExpenseRepository extends JpaRepository<VariableExpense, Long> {

    /** Filtra por mês de competência, opcionalmente por categoria. */
    @Query("""
            SELECT v FROM VariableExpense v
            LEFT JOIN FETCH v.category
            WHERE v.competenceMonth = :month
              AND (:categoryId IS NULL OR v.category.id = :categoryId)
            ORDER BY v.date DESC
            """)
    List<VariableExpense> findByCompetenceMonth(
            @Param("month") String month,
            @Param("categoryId") Long categoryId);

    /** Filtra por mês de pagamento, opcionalmente por categoria. */
    @Query("""
            SELECT v FROM VariableExpense v
            LEFT JOIN FETCH v.category
            WHERE v.paymentMonth = :month
              AND (:categoryId IS NULL OR v.category.id = :categoryId)
            ORDER BY v.date DESC
            """)
    List<VariableExpense> findByPaymentMonth(
            @Param("month") String month,
            @Param("categoryId") Long categoryId);
}
