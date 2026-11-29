DO $$
BEGIN
    -- On an empty database Hibernate creates tables after Flyway finishes.
    IF to_regclass('tables') IS NULL THEN
        RETURN;
    END IF;

    ALTER TABLE tables ADD COLUMN IF NOT EXISTS status varchar(255);

    IF to_regclass('orders') IS NOT NULL THEN
        UPDATE tables t
        SET status = 'OCCUPIED'
        WHERE t.status IS NULL AND EXISTS (
            SELECT 1 FROM orders o
            WHERE o.table_id = t.id AND o.order_status IN ('PENDING', 'PREPARING', 'READY')
        );
    END IF;
    UPDATE tables SET status = 'AVAILABLE' WHERE status IS NULL;

    ALTER TABLE tables
        ALTER COLUMN status SET DEFAULT 'AVAILABLE',
        ALTER COLUMN status SET NOT NULL;
    ALTER TABLE tables DROP CONSTRAINT IF EXISTS tables_status_check;
    ALTER TABLE tables ADD CONSTRAINT tables_status_check CHECK (status IN ('AVAILABLE', 'OCCUPIED'));
END;
$$;
