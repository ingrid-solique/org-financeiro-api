CREATE TABLE category (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(80) NOT NULL UNIQUE,
    color       VARCHAR(9)  NOT NULL DEFAULT '#64748B'
);

CREATE TABLE fixed_expense (
    id          BIGSERIAL PRIMARY KEY,
    description VARCHAR(120) NOT NULL,
    amount      NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    due_day     INT NOT NULL CHECK (due_day BETWEEN 1 AND 28),
    category_id BIGINT REFERENCES category(id),
    active      BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE fixed_expense_instance (
    id              BIGSERIAL PRIMARY KEY,
    fixed_expense_id BIGINT NOT NULL REFERENCES fixed_expense(id) ON DELETE CASCADE,
    month           VARCHAR(7) NOT NULL,              -- formato '2026-12'
    due_date        DATE NOT NULL,
    amount          NUMERIC(12,2) NOT NULL,
    paid            BOOLEAN NOT NULL DEFAULT FALSE,
    paid_date       DATE,
    CONSTRAINT uq_fixed_expense_instance UNIQUE (fixed_expense_id, month)
);

CREATE INDEX idx_fei_month ON fixed_expense_instance (month);
