INSERT INTO products (sku, name, cost) VALUES ('ABC123', 'Test Product', 5.00);
INSERT INTO products (sku, name, cost) VALUES ('XYZ999', 'Other Product', 3.00);

INSERT INTO stores (store_number, name) VALUES ('001', 'Test Store');
INSERT INTO stores (store_number, name) VALUES ('002', 'Other Store');

-- ABC123/001: expired (should NOT come back as "current")
INSERT INTO prices (product_id, store_id, price, cost_at_submission, effective_from, effective_to, actor)
VALUES ((SELECT id FROM products WHERE sku = 'ABC123'), (SELECT id FROM stores WHERE store_number = '001'),
        5.00, 5.00, '2025-01-01T00:00:00Z', '2025-02-01T00:00:00Z', 'MERCHANT');

-- ABC123/001: currently active (SHOULD come back)
INSERT INTO prices (product_id, store_id, price, cost_at_submission, effective_from, effective_to, actor)
VALUES ((SELECT id FROM products WHERE sku = 'ABC123'), (SELECT id FROM stores WHERE store_number = '001'),
        6.00, 5.00, '2026-11-01T00:00:00Z', '2027-01-01T00:00:00Z', 'MERCHANT');

-- ABC123/001: future-scheduled (should NOT come back yet)
INSERT INTO prices (product_id, store_id, price, cost_at_submission, effective_from, effective_to, actor)
VALUES ((SELECT id FROM products WHERE sku = 'ABC123'), (SELECT id FROM stores WHERE store_number = '001'),
        7.00, 5.00, '2027-02-01T00:00:00Z', '2027-03-01T00:00:00Z', 'MERCHANT');

-- XYZ999/002: currently active (SHOULD come back)
INSERT INTO prices (product_id, store_id, price, cost_at_submission, effective_from, effective_to, actor)
VALUES ((SELECT id FROM products WHERE sku = 'XYZ999'), (SELECT id FROM stores WHERE store_number = '002'),
        4.00, 3.00, '2026-11-15T00:00:00Z', '2026-12-15T00:00:00Z', 'MERCHANT');