-- 阶段一：用户、模拟校园认证与后台审计。
-- H2 (MODE=MySQL) 与 MySQL 8.x 均可执行。

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(120) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    nickname VARCHAR(40) NOT NULL,
    role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    campus_status VARCHAR(20) NOT NULL,
    student_id_hash VARCHAR(100),
    student_id_masked VARCHAR(50),
    school VARCHAR(80),
    major VARCHAR(80),
    grade VARCHAR(20),
    bio VARCHAR(300),
    contact_wechat VARCHAR(50),
    contact_qq VARCHAR(20),
    contact_phone VARCHAR(20),
    credit_score INT NOT NULL DEFAULT 100,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_student_id_hash UNIQUE (student_id_hash)
);

CREATE INDEX idx_users_status ON users (status);

CREATE TABLE campus_verification_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    email VARCHAR(120) NOT NULL,
    student_id_hash VARCHAR(100) NOT NULL,
    student_id_masked VARCHAR(50) NOT NULL,
    code_hash VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP NULL,
    request_ip VARCHAR(64),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_verification_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_verification_user_created
    ON campus_verification_requests (user_id, created_at);
CREATE INDEX idx_verification_ip_created
    ON campus_verification_requests (request_ip, created_at);
CREATE INDEX idx_verification_student_hash
    ON campus_verification_requests (student_id_hash);

CREATE TABLE admin_audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    admin_id BIGINT NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    target_type VARCHAR(50) NOT NULL,
    target_id BIGINT,
    detail VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_audit_admin FOREIGN KEY (admin_id) REFERENCES users (id)
);

CREATE INDEX idx_audit_admin_created ON admin_audit_logs (admin_id, created_at);
CREATE INDEX idx_audit_target ON admin_audit_logs (target_type, target_id);
