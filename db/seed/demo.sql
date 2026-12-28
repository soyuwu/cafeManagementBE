-- Manual demo seed for PostgreSQL, after the backend has initialized the schema.
-- Required psql variables: admin_password_hash, staff_password_hash.
-- Credentials and exact commands are in the git-ignored SEED.local.md.
\set ON_ERROR_STOP on
\encoding UTF8

BEGIN;

DO $$
BEGIN
    IF to_regclass('public.users') IS NULL OR to_regclass('public.categories') IS NULL
        OR to_regclass('public.products') IS NULL OR to_regclass('public.product_variants') IS NULL
        OR to_regclass('public.tables') IS NULL OR to_regclass('public.payment_methods') IS NULL THEN
        RAISE EXCEPTION 'Schema missing: start the backend and wait for Flyway + Hibernate before seeding.';
    END IF;
END;
$$;

CREATE TEMP TABLE seed_categories (name text PRIMARY KEY, sort_order integer) ON COMMIT DROP;
INSERT INTO seed_categories VALUES
    ('Cà phê Việt Nam', 1),
    ('Cà phê Espresso', 2),
    ('Trà trái cây', 3),
    ('Trà sữa', 4),
    ('Đá xay và Chocolate', 5);

CREATE TEMP TABLE seed_products (
    category_name text REFERENCES seed_categories(name),
    name text PRIMARY KEY,
    description text NOT NULL,
    sort_order integer NOT NULL,
    base_price numeric(19,2) NOT NULL CHECK (base_price > 0)
) ON COMMIT DROP;
INSERT INTO seed_products VALUES
    ('Cà phê Việt Nam', 'Cà phê đen đá', 'Cà phê phin đậm vị dùng cùng đá.', 1, 25000),
    ('Cà phê Việt Nam', 'Cà phê sữa đá', 'Cà phê phin và sữa đặc.', 2, 29000),
    ('Cà phê Việt Nam', 'Bạc xỉu', 'Sữa thơm béo với một lớp cà phê.', 3, 32000),
    ('Cà phê Việt Nam', 'Cà phê muối', 'Cà phê sữa phủ kem muối.', 4, 35000),
    ('Cà phê Việt Nam', 'Cà phê cốt dừa', 'Cà phê kết hợp cốt dừa béo thơm.', 5, 39000),
    ('Cà phê Việt Nam', 'Cà phê kem trứng', 'Cà phê phủ lớp kem trứng mịn.', 6, 42000),
    ('Cà phê Espresso', 'Espresso', 'Cà phê chiết xuất máy đậm vị.', 7, 30000),
    ('Cà phê Espresso', 'Americano', 'Espresso pha cùng nước lọc.', 8, 32000),
    ('Cà phê Espresso', 'Cappuccino', 'Espresso, sữa nóng và bọt sữa.', 9, 40000),
    ('Cà phê Espresso', 'Latte', 'Espresso dịu vị cùng sữa tươi.', 10, 42000),
    ('Cà phê Espresso', 'Caramel Macchiato', 'Cà phê sữa với caramel.', 11, 45000),
    ('Cà phê Espresso', 'Mocha', 'Espresso kết hợp chocolate và sữa.', 12, 45000),
    ('Trà trái cây', 'Trà đào cam sả', 'Trà đào thơm cam và sả.', 13, 35000),
    ('Trà trái cây', 'Trà vải', 'Trà thanh nhẹ với hương vải.', 14, 35000),
    ('Trà trái cây', 'Trà sen vàng', 'Trà sen dịu thơm cùng hạt sen.', 15, 39000),
    ('Trà trái cây', 'Trà chanh dây', 'Trà trái cây vị chanh dây chua ngọt.', 16, 35000),
    ('Trà trái cây', 'Trà dâu', 'Trà kết hợp dâu ngọt dịu.', 17, 39000),
    ('Trà trái cây', 'Trà xoài', 'Trà trái cây với hương xoài.', 18, 39000),
    ('Trà sữa', 'Trà sữa truyền thống', 'Hồng trà và sữa thơm béo.', 19, 32000),
    ('Trà sữa', 'Trà sữa ô long', 'Ô long rang thơm kết hợp sữa.', 20, 35000),
    ('Trà sữa', 'Trà sữa lài', 'Trà lài thanh nhẹ cùng sữa.', 21, 35000),
    ('Trà sữa', 'Trà sữa matcha', 'Matcha kết hợp sữa tươi.', 22, 39000),
    ('Trà sữa', 'Trà sữa khoai môn', 'Trà sữa hương khoai môn.', 23, 39000),
    ('Trà sữa', 'Sữa tươi trân châu đường đen', 'Sữa tươi, trân châu và đường đen.', 24, 42000),
    ('Đá xay và Chocolate', 'Chocolate đá xay', 'Chocolate xay cùng sữa và đá.', 25, 45000),
    ('Đá xay và Chocolate', 'Matcha đá xay', 'Matcha xay cùng sữa và đá.', 26, 45000),
    ('Đá xay và Chocolate', 'Cookies đá xay', 'Bánh cookies xay cùng sữa.', 27, 49000),
    ('Đá xay và Chocolate', 'Caramel đá xay', 'Sữa đá xay vị caramel.', 28, 45000),
    ('Đá xay và Chocolate', 'Chocolate sữa', 'Chocolate hòa cùng sữa tươi.', 29, 39000),
    ('Đá xay và Chocolate', 'Cacao sữa', 'Cacao đậm vị kết hợp sữa.', 30, 35000);

CREATE TEMP TABLE seed_users (
    full_name text, phone text UNIQUE, email text PRIMARY KEY,
    role text, password_hash text CHECK (length(password_hash) = 60 AND password_hash LIKE '$2%')
) ON COMMIT DROP;
INSERT INTO seed_users VALUES
    ('Quản lý Demo', '0900000001', 'admin@cafe.demo.test', 'ADMIN', :'admin_password_hash'),
    ('Nhân viên Demo', '0900000002', 'staff@cafe.demo.test', 'STAFF', :'staff_password_hash');

-- Reject ambiguous matches instead of changing an existing account or its role.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM seed_users s JOIN users u ON u.email = s.email OR u.phone = s.phone
        WHERE u.email <> s.email OR u.phone <> s.phone OR u.role <> s.role
    ) THEN
        RAISE EXCEPTION 'Demo email/phone is already used by another account or role. No seed changes were committed.';
    END IF;
END;
$$;

INSERT INTO categories (name, sort_order, is_active, created_at)
SELECT name, sort_order, true, CURRENT_TIMESTAMP FROM seed_categories ORDER BY sort_order
ON CONFLICT (name) DO NOTHING;

INSERT INTO products (category_id, name, description, image_url, is_available, is_active, sort_order, created_at, updated_at)
SELECT c.id, s.name, s.description, NULL, true, true, s.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM seed_products s JOIN categories c ON c.name = s.category_name
WHERE NOT EXISTS (SELECT 1 FROM products p WHERE p.category_id = c.id AND p.name = s.name)
ORDER BY s.sort_order;

DO $$
BEGIN
    IF EXISTS (
        SELECT s.name FROM seed_products s
        JOIN categories c ON c.name = s.category_name
        JOIN products p ON p.category_id = c.id AND p.name = s.name
        GROUP BY s.name HAVING count(*) <> 1
    ) THEN
        RAISE EXCEPTION 'Duplicate matching demo products found. No seed changes were committed.';
    END IF;
END;
$$;

INSERT INTO product_variants (product_id, size, price, is_active)
SELECT p.id, v.size, s.base_price + v.extra, true
FROM seed_products s
JOIN categories c ON c.name = s.category_name
JOIN products p ON p.category_id = c.id AND p.name = s.name
CROSS JOIN (VALUES ('S', 0), ('M', 5000), ('L', 10000)) AS v(size, extra)
WHERE NOT EXISTS (SELECT 1 FROM product_variants pv WHERE pv.product_id = p.id AND upper(trim(pv.size)) = v.size)
ORDER BY s.sort_order, v.extra;

INSERT INTO tables (table_code, name, status)
SELECT 'T' || lpad(n::text, 2, '0'), 'Bàn ' || lpad(n::text, 2, '0'), 'AVAILABLE'
FROM generate_series(1, 20) AS n
ON CONFLICT (table_code) DO NOTHING;

INSERT INTO users (full_name, phone, email, password_hash, role, is_active, created_at, updated_at)
SELECT full_name, phone, email, password_hash, role, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM seed_users
ON CONFLICT (email) DO NOTHING;

INSERT INTO payment_methods (code, name, is_active, sort_order) VALUES
    ('CASH', 'Tiền mặt', true, 1),
    ('BANK_TRANSFER', 'Chuyển khoản', true, 2)
ON CONFLICT (code) DO NOTHING;

-- Report only seeded records; totals on a fresh database are 5/30/90/20/2/2.
SELECT 'categories' AS entity, count(*) AS count FROM categories c JOIN seed_categories s ON s.name = c.name
UNION ALL
SELECT 'products', count(*) FROM products p JOIN categories c ON c.id = p.category_id
    JOIN seed_products s ON s.name = p.name AND s.category_name = c.name
UNION ALL
SELECT 'variants', count(*) FROM product_variants v JOIN products p ON p.id = v.product_id
    JOIN categories c ON c.id = p.category_id JOIN seed_products s ON s.name = p.name AND s.category_name = c.name
UNION ALL
SELECT 'tables', count(*) FROM tables WHERE table_code IN (SELECT 'T' || lpad(n::text, 2, '0') FROM generate_series(1, 20) n)
UNION ALL
SELECT 'users', count(*) FROM users u JOIN seed_users s ON s.email = u.email
UNION ALL
SELECT 'payment_methods', count(*) FROM payment_methods WHERE code IN ('CASH', 'BANK_TRANSFER');

COMMIT;
