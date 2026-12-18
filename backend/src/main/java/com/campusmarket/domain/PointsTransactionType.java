package com.campusmarket.domain;

/**
 * 积分交易类型。所有类型都必须通过复式记账服务入账，禁止直接改余额。
 */
public enum PointsTransactionType {
    DEMO_FUNDING,
    DEMO_SALE_SETTLE,
    RECHARGE,
    WITHDRAW_FREEZE,
    WITHDRAW_SETTLE,
    WITHDRAW_UNFREEZE,
    ORDER_SETTLE,
    ORDER_PAY,
    ORDER_REFUND
}
