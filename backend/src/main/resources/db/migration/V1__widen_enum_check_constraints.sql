-- MR-24: prepare existing databases for the new order status CANCELLED (MR-12/MR-14)
-- and the new notification type WAITLIST (MR-21).
--
-- Hibernate stores these enums as strings and adds a CHECK constraint, but
-- ddl-auto=update never changes an existing constraint. Flyway runs before
-- Hibernate creates the tables, so every block below first checks that its
-- table and column exist; on a fresh database the whole script is a no-op.
-- Only Hibernate's narrow enum checks are dropped: a constraint is a target
-- only if it mentions the old enum values and does not already mention the
-- new one. Any other CHECK constraint on the same column is left alone.

DO $mr24$
DECLARE
    c RECORD;
BEGIN
    -- orders.status: allow CANCELLED in addition to PENDING and COMPLETED.
    IF to_regclass('public.orders') IS NOT NULL
       AND EXISTS (
           SELECT 1 FROM information_schema.columns
           WHERE table_schema = 'public'
             AND table_name = 'orders'
             AND column_name = 'status'
       ) THEN
        -- Remove a constraint left by an earlier run of this script, if any.
        ALTER TABLE public.orders DROP CONSTRAINT IF EXISTS orders_status_check;

        FOR c IN
            SELECT conname
            FROM pg_constraint
            WHERE conrelid = 'public.orders'::regclass
              AND contype = 'c'
              AND conname <> 'orders_status_check'
              AND pg_get_constraintdef(oid) ILIKE '%status%'
              AND pg_get_constraintdef(oid) ILIKE '%''COMPLETED''%'
              AND pg_get_constraintdef(oid) NOT ILIKE '%''CANCELLED''%'
        LOOP
            EXECUTE format('ALTER TABLE public.orders DROP CONSTRAINT %I', c.conname);
        END LOOP;

        ALTER TABLE public.orders
            ADD CONSTRAINT orders_status_check
            CHECK (status IN ('PENDING', 'COMPLETED', 'CANCELLED'));
    END IF;

    IF to_regclass('public.notifications') IS NOT NULL THEN
        -- notifications.order_status: same enum as orders.status.
        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'notifications'
              AND column_name = 'order_status'
        ) THEN
            ALTER TABLE public.notifications DROP CONSTRAINT IF EXISTS notifications_order_status_check;

            FOR c IN
                SELECT conname
                FROM pg_constraint
                WHERE conrelid = 'public.notifications'::regclass
                  AND contype = 'c'
                  AND conname <> 'notifications_order_status_check'
                  AND pg_get_constraintdef(oid) ILIKE '%order_status%'
                  AND pg_get_constraintdef(oid) ILIKE '%''COMPLETED''%'
                  AND pg_get_constraintdef(oid) NOT ILIKE '%''CANCELLED''%'
            LOOP
                EXECUTE format('ALTER TABLE public.notifications DROP CONSTRAINT %I', c.conname);
            END LOOP;

            ALTER TABLE public.notifications
                ADD CONSTRAINT notifications_order_status_check
                CHECK (order_status IN ('PENDING', 'COMPLETED', 'CANCELLED'));
        END IF;

        -- notifications.type: allow WAITLIST in addition to ORDER_STATUS and PAYMENT.
        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'notifications'
              AND column_name = 'type'
        ) THEN
            ALTER TABLE public.notifications DROP CONSTRAINT IF EXISTS notifications_type_check;

            FOR c IN
                SELECT conname
                FROM pg_constraint
                WHERE conrelid = 'public.notifications'::regclass
                  AND contype = 'c'
                  AND conname <> 'notifications_type_check'
                  AND pg_get_constraintdef(oid) ILIKE '%type%'
                  AND (pg_get_constraintdef(oid) ILIKE '%''ORDER_STATUS''%'
                       OR pg_get_constraintdef(oid) ILIKE '%''PAYMENT''%')
                  AND pg_get_constraintdef(oid) NOT ILIKE '%''WAITLIST''%'
            LOOP
                EXECUTE format('ALTER TABLE public.notifications DROP CONSTRAINT %I', c.conname);
            END LOOP;

            ALTER TABLE public.notifications
                ADD CONSTRAINT notifications_type_check
                CHECK (type IN ('ORDER_STATUS', 'PAYMENT', 'WAITLIST'));
        END IF;
    END IF;
END
$mr24$;
