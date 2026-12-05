-- Fonte da despesa: MANUAL ou NUBANK (armazenado como VARCHAR para compatibilidade com JPA)

CREATE TABLE variable_expense (
    id               BIGSERIAL PRIMARY KEY,
    date             DATE          NOT NULL,
    description      VARCHAR(200)  NOT NULL,
    amount           NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    category_id      BIGINT        REFERENCES category(id),
    source           VARCHAR(10)   NOT NULL DEFAULT 'MANUAL'
                         CHECK (source IN ('MANUAL', 'NUBANK')),
    installment_info VARCHAR(20),
    competence_month VARCHAR(7)    NOT NULL,
    payment_month    VARCHAR(7)    NOT NULL,
    import_batch_id  BIGINT,
    notes            VARCHAR(300)
);

CREATE INDEX idx_ve_competence ON variable_expense (competence_month);
CREATE INDEX idx_ve_payment    ON variable_expense (payment_month);
CREATE INDEX idx_ve_category   ON variable_expense (category_id);
