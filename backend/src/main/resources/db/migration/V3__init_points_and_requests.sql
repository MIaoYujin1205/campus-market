-- 阶段三：模拟积分账本、模拟充值申请与模拟提现申请。
-- 所有积分均为演示数据，不接入真实支付，也不产生真实资金结算。
-- H2 (MODE=MySQL) 与 MySQL 8.x 均可执行。

CREATE TABLE points_accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_type VARCHAR(20) NOT NULL,
    owner_id BIGINT NOT NULL,
    bucket VARCHAR(20) NOT NULL,
    balance BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_points_accounts_owner_bucket UNIQUE (owner_type, owner_id, bucket),
    -- 发行账户允许为负数；用户余额、冻结与托管账户不能透支。
    CONSTRAINT ck_points_accounts_nonnegative CHECK (bucket = 'ISSUE' OR balance >= 0)
);

CREATE INDEX idx_points_accounts_owner ON points_accounts (owner_type, owner_id);

CREATE TABLE points_transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    txn_no VARCHAR(40) NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL,
    txn_type VARCHAR(40) NOT NULL,
    amount BIGINT NOT NULL,
    reference_type VARCHAR(50),
    reference_id BIGINT,
    memo VARCHAR(300) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_points_transactions_txn_no UNIQUE (txn_no),
    CONSTRAINT uk_points_transactions_idem UNIQUE (idempotency_key),
    CONSTRAINT ck_points_transactions_amount CHECK (amount > 0)
);

CREATE INDEX idx_points_transactions_ref ON points_transactions (reference_type, reference_id);
CREATE INDEX idx_points_transactions_created ON points_transactions (created_at);

CREATE TABLE points_ledger_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id BIGINT NOT NULL,
    account_id BIGINT NOT NULL,
    amount BIGINT NOT NULL,
    balance_after BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_points_ledger_txn FOREIGN KEY (transaction_id) REFERENCES points_transactions (id),
    CONSTRAINT fk_points_ledger_account FOREIGN KEY (account_id) REFERENCES points_accounts (id),
    CONSTRAINT uk_points_ledger_txn_account UNIQUE (transaction_id, account_id),
    CONSTRAINT ck_points_ledger_amount_nonzero CHECK (amount <> 0)
);

CREATE INDEX idx_points_ledger_account_txn ON points_ledger_entries (account_id, transaction_id);

CREATE TABLE recharge_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    amount BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    reject_reason VARCHAR(300),
    reviewed_by BIGINT,
    reviewed_at TIMESTAMP NULL,
    client_request_id VARCHAR(80),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_recharge_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_recharge_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id),
    CONSTRAINT uk_recharge_user_client UNIQUE (user_id, client_request_id),
    CONSTRAINT ck_recharge_amount CHECK (amount >= 1 AND amount <= 100000)
);

CREATE INDEX idx_recharge_status_created ON recharge_requests (status, created_at);
CREATE INDEX idx_recharge_user_created ON recharge_requests (user_id, created_at);

CREATE TABLE withdraw_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    amount BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    reject_reason VARCHAR(300),
    reviewed_by BIGINT,
    reviewed_at TIMESTAMP NULL,
    client_request_id VARCHAR(80),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_withdraw_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_withdraw_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id),
    CONSTRAINT uk_withdraw_user_client UNIQUE (user_id, client_request_id),
    CONSTRAINT ck_withdraw_amount CHECK (amount >= 1 AND amount <= 100000)
);

CREATE INDEX idx_withdraw_status_created ON withdraw_requests (status, created_at);
CREATE INDEX idx_withdraw_user_created ON withdraw_requests (user_id, created_at);

-- 平台发行账户与托管账户。平台账户的 owner_id 固定为 0。
INSERT INTO points_accounts (owner_type, owner_id, bucket, balance, created_at, updated_at) VALUES
    ('PLATFORM', 0, 'ISSUE', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('PLATFORM', 0, 'ESCROW', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 为已有用户补建可用与冻结账户；新注册用户由应用服务初始化。
INSERT INTO points_accounts (owner_type, owner_id, bucket, balance, created_at, updated_at)
SELECT 'USER', id, 'AVAILABLE', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM users;

INSERT INTO points_accounts (owner_type, owner_id, bucket, balance, created_at, updated_at)
SELECT 'USER', id, 'FROZEN', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM users;
