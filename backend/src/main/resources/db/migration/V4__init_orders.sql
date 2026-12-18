-- 阶段四：订单、托管支付、退款与状态日志。所有积分变动最终都通过 points_ledger_entries 复式记账。
CREATE TABLE orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(40) NOT NULL,
    buyer_id BIGINT NOT NULL,
    seller_id BIGINT NOT NULL,
    item_id BIGINT NOT NULL,
    amount BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    cancel_reason VARCHAR(300),
    refund_reason VARCHAR(300),
    refund_review_note VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    paid_at TIMESTAMP,
    delivered_at TIMESTAMP,
    completed_at TIMESTAMP,
    cancelled_at TIMESTAMP,
    refunded_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_orders_order_no UNIQUE (order_no),
    CONSTRAINT fk_orders_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
    CONSTRAINT fk_orders_seller FOREIGN KEY (seller_id) REFERENCES users(id),
    CONSTRAINT fk_orders_item FOREIGN KEY (item_id) REFERENCES items(id),
    CONSTRAINT ck_orders_amount CHECK (amount > 0)
);

CREATE INDEX idx_orders_buyer_created ON orders (buyer_id, created_at);
CREATE INDEX idx_orders_seller_created ON orders (seller_id, created_at);
CREATE INDEX idx_orders_status_created ON orders (status, created_at);
CREATE INDEX idx_orders_item ON orders (item_id);

CREATE TABLE order_status_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(20),
    to_status VARCHAR(20) NOT NULL,
    operator_id BIGINT,
    action VARCHAR(40) NOT NULL,
    note VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_order_logs_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT fk_order_logs_operator FOREIGN KEY (operator_id) REFERENCES users(id)
);

CREATE INDEX idx_order_logs_order ON order_status_logs (order_id, id);
