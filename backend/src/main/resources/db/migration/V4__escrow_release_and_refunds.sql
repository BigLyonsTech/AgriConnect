-- Automatic escrow release, "Report a problem" and refunds.

ALTER TABLE orders ADD COLUMN fulfilled_at TIMESTAMP(6) WITH TIME ZONE;
ALTER TABLE orders ADD COLUMN problem_reported_at TIMESTAMP(6) WITH TIME ZONE;
ALTER TABLE orders ADD COLUMN problem_description VARCHAR(1000);
ALTER TABLE orders ADD COLUMN refund_approved_at TIMESTAMP(6) WITH TIME ZONE;
ALTER TABLE orders ADD COLUMN refund_approved_by BIGINT;

-- The real fulfilment date of older orders is unknown. Their waiting period
-- starts now, so no buyer loses the chance to report a problem.
UPDATE orders SET fulfilled_at = CURRENT_TIMESTAMP WHERE status = 'FULFILLED';

ALTER TABLE escrow_transactions ADD COLUMN refund_id BIGINT;
ALTER TABLE escrow_transactions ADD COLUMN refund_sent_at TIMESTAMP(6) WITH TIME ZONE;
ALTER TABLE escrow_transactions ADD COLUMN refund_note VARCHAR(500);

ALTER TABLE escrow_transactions DROP CONSTRAINT IF EXISTS escrow_transactions_status_check;
ALTER TABLE escrow_transactions ADD CONSTRAINT escrow_transactions_status_check
    CHECK (status IN ('PENDING', 'HELD', 'RELEASED', 'REFUND_PENDING', 'REFUNDED', 'REFUND_FAILED', 'FAILED'));

CREATE INDEX idx_escrow_status ON escrow_transactions (status);
