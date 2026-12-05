-- A fatura do cartão é paga de uma vez; o status fica em cada compra.
ALTER TABLE variable_expense
    ADD COLUMN paid      BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN paid_date DATE;

-- Dia do mês em que a fatura vence (mês de pagamento da compra).
ALTER TABLE settings
    ADD COLUMN invoice_due_day INT NOT NULL DEFAULT 10
        CHECK (invoice_due_day BETWEEN 1 AND 28);
