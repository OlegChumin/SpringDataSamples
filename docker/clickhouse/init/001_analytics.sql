CREATE TABLE IF NOT EXISTS payment_analytics
(
    event_id String,
    payment_id UUID,
    order_id String,
    amount Decimal(19, 2),
    status String,
    created_at DateTime64(3)
)
ENGINE = ReplacingMergeTree
ORDER BY (payment_id, event_id);
