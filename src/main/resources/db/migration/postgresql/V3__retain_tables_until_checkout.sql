DO $$
BEGIN
    IF to_regclass('tables') IS NULL OR to_regclass('orders') IS NULL THEN
        RETURN;
    END IF;
    -- Repair tables released by the previous SERVED-only rule.
    UPDATE tables t
    SET status = CASE WHEN EXISTS (
        SELECT 1 FROM orders o WHERE o.table_id = t.id AND (
            o.order_status IN ('PENDING', 'PREPARING', 'READY') OR
            (o.order_status = 'SERVED' AND o.payment_status = 'UNPAID')
        )
    ) THEN 'OCCUPIED' ELSE 'AVAILABLE' END;
END;
$$;
