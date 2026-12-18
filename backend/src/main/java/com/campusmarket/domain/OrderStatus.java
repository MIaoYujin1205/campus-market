package com.campusmarket.domain;

/**
 * 订单生命周期。CREATED 为待支付；PAID 后积分在平台托管，不再属于买家可用余额。
 */
public enum OrderStatus {
    CREATED,
    PAID,
    DELIVERED,
    COMPLETED,
    REFUNDING,
    REFUNDED,
    CANCELLED
}
