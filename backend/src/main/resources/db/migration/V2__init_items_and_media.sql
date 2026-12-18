-- 阶段二：商品、分类、图片资源与商品图片关联。
-- H2 (MODE=MySQL) 与 MySQL 8.x 均可执行。
-- 商品状态：PENDING / ON_SALE / OFF_SHELF / REJECTED / DELETED。
-- 商品成色：BRAND_NEW / LIKE_NEW / GOOD / FAIR。

CREATE TABLE categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(40) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_categories_name UNIQUE (name)
);

INSERT INTO categories (name, sort_order, enabled) VALUES
    ('数码电子', 10, TRUE),
    ('图书教材', 20, TRUE),
    ('生活用品', 30, TRUE),
    ('服饰鞋包', 40, TRUE),
    ('运动户外', 50, TRUE),
    ('学习文具', 60, TRUE),
    ('其他', 70, TRUE);

CREATE TABLE file_assets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uploader_id BIGINT NOT NULL,
    storage_key VARCHAR(255) NOT NULL,
    original_name VARCHAR(160) NOT NULL,
    content_type VARCHAR(80) NOT NULL,
    size_bytes BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_file_assets_storage_key UNIQUE (storage_key),
    CONSTRAINT fk_file_assets_uploader FOREIGN KEY (uploader_id) REFERENCES users (id)
);

CREATE INDEX idx_file_assets_uploader_created ON file_assets (uploader_id, created_at);

CREATE TABLE items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    seller_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    title VARCHAR(80) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    price_points INT NOT NULL,
    condition_level VARCHAR(20) NOT NULL,
    campus_location VARCHAR(80),
    status VARCHAR(20) NOT NULL,
    reject_reason VARCHAR(300),
    review_admin_id BIGINT,
    reviewed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_items_seller FOREIGN KEY (seller_id) REFERENCES users (id),
    CONSTRAINT fk_items_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT fk_items_review_admin FOREIGN KEY (review_admin_id) REFERENCES users (id),
    CONSTRAINT ck_items_price_points CHECK (price_points > 0)
);

CREATE INDEX idx_items_status_category_created ON items (status, category_id, created_at);
CREATE INDEX idx_items_seller_updated ON items (seller_id, updated_at);

CREATE TABLE item_images (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    item_id BIGINT NOT NULL,
    file_asset_id BIGINT NOT NULL,
    sort_order INT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_item_images_item FOREIGN KEY (item_id) REFERENCES items (id),
    CONSTRAINT fk_item_images_file FOREIGN KEY (file_asset_id) REFERENCES file_assets (id),
    CONSTRAINT uk_item_images_item_file UNIQUE (item_id, file_asset_id)
);

CREATE INDEX idx_item_images_item_sort ON item_images (item_id, sort_order);
