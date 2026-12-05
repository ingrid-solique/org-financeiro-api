package com.lab.orgfinanceiro.repository;

import com.lab.orgfinanceiro.domain.FixedExpense;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FixedExpenseRepository extends JpaRepository<FixedExpense, Long> {
    List<FixedExpense> findByActiveTrue();
}
