package com.lab.orgfinanceiro.repository;

import com.lab.orgfinanceiro.domain.ImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, Long> {
    List<ImportBatch> findAllByOrderByImportedAtDesc();
}
