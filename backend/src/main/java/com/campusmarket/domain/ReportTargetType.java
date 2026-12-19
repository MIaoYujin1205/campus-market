package com.campusmarket.domain;

/**
 * 举报对象类型。阶段五只开放商品和用户两种，不提供无明确对象的泛化举报。
 */
public enum ReportTargetType {
    ITEM,
    USER
}
