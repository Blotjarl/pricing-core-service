INSERT INTO products (sku, name, cost) VALUES ('ABC123', 'Test Product', 5.00);
INSERT INTO products (sku, name, cost) VALUES ('XYZ999', 'Other Product', 3.00);

INSERT INTO stores (store_number, name) VALUES ('001', 'Test Store');
INSERT INTO stores (store_number, name) VALUES ('002', 'Other Store');

-- Dates are relative to now() rather than hardcoded, so "expired" / "active" /
-- "future" stay true no matter when this script is actually run.

-- ABC123/001: expired (should NOT come back as "current")
INSERT INTO prices (product_id, store_id, price, cost_at_submission, effective_from, effective_to, actor)
VALUES ((SELECT id FROM products WHERE sku = 'ABC123'), (SELECT id FROM stores WHERE store_number = '001'),
        5.00, 5.00, now() - interval '60 days', now() - interval '30 days', 'MERCHANT');

-- ABC123/001: currently active (SHOULD come back) -- submitted by the
-- markdown job actor, not the merchant, so the demo shows both actors (D4,
-- requirement 11) rather than just MERCHANT everywhere.
INSERT INTO prices (product_id, store_id, price, cost_at_submission, effective_from, effective_to, actor)
VALUES ((SELECT id FROM products WHERE sku = 'ABC123'), (SELECT id FROM stores WHERE store_number = '001'),
        6.00, 5.00, now() - interval '1 day', now() + interval '60 days', 'MARKDOWN_JOB');

-- ABC123/001: future-scheduled (should NOT come back yet)
INSERT INTO prices (product_id, store_id, price, cost_at_submission, effective_from, effective_to, actor)
VALUES ((SELECT id FROM products WHERE sku = 'ABC123'), (SELECT id FROM stores WHERE store_number = '001'),
        7.00, 5.00, now() + interval '90 days', now() + interval '120 days', 'MERCHANT');

-- XYZ999/002: currently active (SHOULD come back)
INSERT INTO prices (product_id, store_id, price, cost_at_submission, effective_from, effective_to, actor)
VALUES ((SELECT id FROM products WHERE sku = 'XYZ999'), (SELECT id FROM stores WHERE store_number = '002'),
        4.00, 3.00, now() - interval '5 days', now() + interval '30 days', 'MERCHANT');