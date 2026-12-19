-- 阶段五：交易评价、信用分流水、举报与站内通知。
-- 信用分只做演示性激励/约束，不代表外部征信；所有数据仍属于本演示系统。

CREATE TABLE reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    reviewer_id BIGINT NOT NULL,
    reviewee_id BIGINT NOT NULL,
    rating INT NOT NULL,
    content VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_reviews_order_reviewer UNIQUE (order_id, reviewer_id),
    CONSTRAINT fk_reviews_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_reviews_reviewer FOREIGN KEY (reviewer_id) REFERENCES users (id),
    CONSTRAINT fk_reviews_reviewee FOREIGN KEY (reviewee_id) REFERENCES users (id),
    CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5)
);

CREATE INDEX idx_reviews_reviewee_created ON reviews (reviewee_id, created_at);
CREATE INDEX idx_reviews_order ON reviews (order_id);

CREATE TABLE credit_score_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    delta INT NOT NULL,
    score_before INT NOT NULL,
    score_after INT NOT NULL,
    reason VARCHAR(40) NOT NULL,
    reference_type VARCHAR(40),
    reference_id BIGINT,
    idempotency_key VARCHAR(120) NOT NULL,
    note VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_credit_logs_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_credit_logs_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_credit_logs_user_created ON credit_score_logs (user_id, created_at);

CREATE TABLE reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reporter_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT NOT NULL,
    target_owner_id BIGINT NOT NULL,
    reason VARCHAR(40) NOT NULL,
    description VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    handler_note VARCHAR(300),
    handled_by BIGINT,
    handled_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id) REFERENCES users (id),
    CONSTRAINT fk_reports_target_owner FOREIGN KEY (target_owner_id) REFERENCES users (id),
    CONSTRAINT fk_reports_handler FOREIGN KEY (handled_by) REFERENCES users (id)
);

CREATE INDEX idx_reports_status_created ON reports (status, created_at);
CREATE INDEX idx_reports_reporter_created ON reports (reporter_id, created_at);
CREATE INDEX idx_reports_target ON reports (target_type, target_id);

CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(40) NOT NULL,
    title VARCHAR(120) NOT NULL,
    content VARCHAR(500) NOT NULL,
    link VARCHAR(200),
    read_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at);
CREATE INDEX idx_notifications_user_read ON notifications (user_id, read_at);
