-- Hibernate creates absent tables after Flyway on a fresh database.
ALTER TABLE IF EXISTS orders DROP CONSTRAINT IF EXISTS orders_order_status_check;
ALTER TABLE IF EXISTS orders ADD CONSTRAINT orders_order_status_check
    CHECK (order_status IN ('PENDING', 'PREPARING', 'READY', 'SERVED', 'CANCELLED'));

ALTER TABLE IF EXISTS products ADD COLUMN sort_order integer NOT NULL DEFAULT 0;
