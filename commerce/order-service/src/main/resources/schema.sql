-- Hibernate's schema update does not expand the existing enum check constraint.
ALTER TABLE IF EXISTS orders
    DROP CONSTRAINT IF EXISTS orders_status_check,
    ADD CONSTRAINT orders_status_check CHECK (status IN ('CREATED', 'CONFIRMED', 'PENDING_CONFIRMATION'));
