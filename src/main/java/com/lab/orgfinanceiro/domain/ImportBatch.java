package com.lab.orgfinanceiro.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** Uma importação de arquivo: serve para listar e desfazer o lote inteiro. */
@Entity
@Table(name = "import_batch")
public class ImportBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_name", nullable = false, length = 200)
    private String fileName;

    @Column(name = "imported_at", nullable = false)
    private Instant importedAt = Instant.now();

    @Column(name = "row_count", nullable = false)
    private int rowCount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    protected ImportBatch() {}

    public ImportBatch(String fileName, int rowCount, BigDecimal total) {
        this.fileName = fileName;
        this.rowCount = rowCount;
        this.total = total;
    }

    public Long getId() { return id; }
    public String getFileName() { return fileName; }
    public Instant getImportedAt() { return importedAt; }
    public int getRowCount() { return rowCount; }
    public BigDecimal getTotal() { return total; }
}
