package com.campusmarket.domain;

/**
 * 积分桶。不同桶职责不同，不能相互替代：
 * AVAILABLE 可用、FROZEN 提现冻结、ESCROW 交易托管、ISSUE 平台发行。
 */
public enum PointsBucket {
    AVAILABLE,
    FROZEN,
    ESCROW,
    ISSUE
}
