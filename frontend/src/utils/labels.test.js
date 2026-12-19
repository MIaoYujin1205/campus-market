import { describe, expect, it } from 'vitest'

import {
  creditReasonLabel,
  formatDateTime,
  itemStatusLabel,
  itemStatusType,
  notificationTypeLabel,
  notificationTypeType,
  orderActionLabel,
  orderStatusLabel,
  orderStatusType,
  pointsTransactionLabel,
  reportDecisionLabel,
  reportReasonLabel,
  reportStatusLabel,
  reportStatusType,
  reportTargetTypeLabel,
  reportTargetTypeType,
} from './labels'

describe('业务标签字典', () => {
  it('覆盖订单与商品的全部阶段四状态', () => {
    expect(orderStatusLabel('CREATED')).toBe('待支付')
    expect(orderStatusLabel('DELIVERED')).toBe('已交付')
    expect(orderStatusLabel('REFUNDING')).toBe('退款审核中')
    expect(orderStatusLabel('CANCELLED')).toBe('已取消')
    expect(orderStatusType('REFUNDING')).toBe('warning')
    expect(itemStatusLabel('RESERVED')).toBe('交易中')
    expect(itemStatusLabel('SOLD')).toBe('已售出')
    expect(itemStatusType('SOLD')).toBe('info')
    expect(pointsTransactionLabel('ORDER_PAY')).toBe('订单支付托管')
    expect(pointsTransactionLabel('ORDER_SETTLE')).toBe('订单结算')
  })

  it('覆盖举报、通知、评价信用等阶段五标签', () => {
    expect(reportTargetTypeLabel('ITEM')).toBe('商品')
    expect(reportTargetTypeType('USER')).toBe('warning')
    expect(reportReasonLabel('FRAUD')).toBe('疑似诈骗或诱导站外交易')
    expect(reportStatusLabel('UPHELD')).toBe('举报成立')
    expect(reportStatusType('DISMISSED')).toBe('info')
    expect(reportDecisionLabel('DISMISSED')).toBe('举报不予成立')
    expect(notificationTypeLabel('REPORT_HANDLED')).toBe('举报处理结果')
    expect(notificationTypeType('REVIEW_RECEIVED')).toBe('primary')
    expect(creditReasonLabel('REPORT_UPHELD')).toBe('举报处理成立')
    expect(orderActionLabel('ADMIN_REFUND_APPROVE')).toBe('管理员同意退款')
  })

  it('未知值回退为原值或可读占位，不抛出异常', () => {
    expect(itemStatusLabel('FUTURE_STATUS')).toBe('FUTURE_STATUS')
    expect(itemStatusType('FUTURE_STATUS')).toBe('info')
    expect(itemStatusLabel()).toBe('未知')
    expect(orderActionLabel('FUTURE_ACTION')).toBe('FUTURE_ACTION')
    expect(orderActionLabel()).toBe('状态变更')
    expect(notificationTypeLabel()).toBe('通知')
    expect(creditReasonLabel()).toBe('信用变更')
  })

  it('时间格式化处理空值与非法输入', () => {
    expect(formatDateTime()).toBe('—')
    expect(formatDateTime('')).toBe('—')
    expect(formatDateTime('not-a-date')).toBe('not-a-date')

    const formatted = formatDateTime('2026-12-19T12:00:00Z')
    expect(formatted).toMatch(/\d{4}.*\d{2}:\d{2}/)
    expect(formatted).not.toBe('Invalid Date')
  })
})
