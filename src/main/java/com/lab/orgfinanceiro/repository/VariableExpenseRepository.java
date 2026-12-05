package com.lab.orgfinanceiro.repository;

import com.lab.orgfinanceiro.domain.VariableExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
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

    /** Dos identificadores informados, devolve os que já foram importados. */
    @Query("SELECT v.externalId FROM VariableExpense v WHERE v.externalId IN :ids")
    List<String> findExistingExternalIds(@Param("ids") Collection<String> ids);

    /** Compras já categorizadas, da mais recente para a mais antiga (base das sugestões). */
    @Query("""
            SELECT v FROM VariableExpense v
            JOIN FETCH v.category
            ORDER BY v.date DESC, v.id DESC
            """)
    List<VariableExpense> findCategorizedNewestFirst();

    long deleteByImportBatchId(Long importBatchId);
}
