-- Lote de importação: permite listar e desfazer uma importação inteira.
CREATE TABLE import_batch (
    id          BIGSERIAL PRIMARY KEY,
    file_name   VARCHAR(200)  NOT NULL,
    imported_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    row_count   INT           NOT NULL CHECK (row_count > 0),
    total       NUMERIC(12,2) NOT NULL
);

-- Identificador estável da linha do arquivo (hash). A constraint UNIQUE garante
-- que reimportar o mesmo arquivo, ou um que se sobreponha, não duplica compras.
ALTER TABLE variable_expense ADD COLUMN external_id VARCHAR(64);
ALTER TABLE variable_expense ADD CONSTRAINT uq_ve_external_id UNIQUE (external_id);

-- import_batch_id já existia (V3), mas sem a tabela de destino.
ALTER TABLE variable_expense
    ADD CONSTRAINT fk_ve_import_batch FOREIGN KEY (import_batch_id) REFERENCES import_batch(id);
CREATE INDEX idx_ve_import_batch ON variable_expense (import_batch_id);
