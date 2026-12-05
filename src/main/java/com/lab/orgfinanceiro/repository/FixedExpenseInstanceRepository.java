package com.lab.orgfinanceiro.repository;

import com.lab.orgfinanceiro.domain.FixedExpenseInstance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FixedExpenseInstanceRepository extends JpaRepository<FixedExpenseInstance, Long> {
    List<FixedExpenseInstance> findByMonthOrderByDueDate(String month);
    Optional<FixedExpenseInstance> findByFixedExpenseIdAndMonth(Long fixedExpenseId, String month);
}
