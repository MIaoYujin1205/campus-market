package com.campusmarket.domain;

/**
 * 校园认证状态。学号归属只做演示校验，不连接真实学校系统。
 */
public enum CampusStatus {
    UNVERIFIED,
    PENDING,
    VERIFIED,
    REJECTED
}
