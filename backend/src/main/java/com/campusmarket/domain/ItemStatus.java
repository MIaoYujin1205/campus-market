package com.campusmarket.domain;

/**
 * 商品生命周期。DELETED 为软删除状态，不参与任何列表与普通详情查询。
 */
public enum ItemStatus {
    PENDING,
    ON_SALE,
    OFF_SHELF,
    REJECTED,
    RESERVED,
    SOLD,
    DELETED
}
