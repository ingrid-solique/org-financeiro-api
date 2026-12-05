CREATE TABLE settings (
    id          BIGINT PRIMARY KEY,
    invoice_closing_day INT NOT NULL DEFAULT 25
        CHECK (invoice_closing_day BETWEEN 1 AND 28),
    CONSTRAINT settings_singleton CHECK (id = 1)
);

INSERT INTO settings (id, invoice_closing_day) VALUES (1, 25);
