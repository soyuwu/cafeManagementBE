-- Legacy local timestamps are interpreted as UTC when converted to instants.
DO $$
DECLARE
    timestamp_column record;
BEGIN
    FOR timestamp_column IN
        SELECT target.table_name, target.column_name
        FROM (VALUES
            ('users', 'created_at'),
            ('users', 'updated_at'),
            ('categories', 'created_at'),
            ('products', 'created_at'),
            ('products', 'updated_at'),
            ('orders', 'created_at'),
            ('orders', 'updated_at'),
            ('orders', 'paid_at'),
            ('orders', 'served_at'),
            ('payments', 'confirmed_at'),
            ('order_status_histories', 'changed_at')
        ) AS target(table_name, column_name)
        JOIN information_schema.columns column_info
          ON column_info.table_schema = current_schema()
         AND column_info.table_name = target.table_name
         AND column_info.column_name = target.column_name
         AND column_info.data_type = 'timestamp without time zone'
    LOOP
        EXECUTE format(
            'ALTER TABLE %I ALTER COLUMN %I TYPE timestamp with time zone USING %I AT TIME ZONE %L',
            timestamp_column.table_name,
            timestamp_column.column_name,
            timestamp_column.column_name,
            'UTC'
        );
    END LOOP;
END;
$$;
