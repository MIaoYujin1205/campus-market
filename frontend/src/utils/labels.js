const campusStatusMeta = {
  UNVERIFIED: { label: '未认证', type: 'info' },
  PENDING: { label: '审核中', type: 'warning' },
  VERIFIED: { label: '已认证', type: 'success' },
  REJECTED: { label: '未通过', type: 'danger' },
}

const userStatusMeta = {
  ACTIVE: { label: '正常', type: 'success' },
  BANNED: { label: '已封禁', type: 'danger' },
}

const roleMeta = {
  USER: { label: '同学', type: 'success' },
  ADMIN: { label: '管理员', type: 'danger' },
}

const itemStatusMeta = {
  PENDING: { label: '待审核', type: 'warning' },
  ON_SALE: { label: '在售', type: 'success' },
  OFF_SHELF: { label: '已下架', type: 'info' },
  REJECTED: { label: '审核驳回', type: 'danger' },
  RESERVED: { label: '交易中', type: 'warning' },
  SOLD: { label: '已售出', type: 'info' },
  DELETED: { label: '已删除', type: 'info' },
}

const itemConditionMeta = {
  BRAND_NEW: { label: '全新', type: 'success' },
  LIKE_NEW: { label: '几乎全新', type: 'primary' },
  GOOD: { label: '成色良好', type: 'info' },
  FAIR: { label: '有使用痕迹', type: 'warning' },
}

const pointsRequestStatusMeta = {
  PENDING: { label: '待审核', type: 'warning' },
  APPROVED: { label: '已通过', type: 'success' },
  REJECTED: { label: '已驳回', type: 'danger' },
}

const pointsTransactionMeta = {
  DEMO_FUNDING: { label: '演示资金准备', type: 'info' },
  DEMO_SALE_SETTLE: { label: '演示销售结算', type: 'success' },
  RECHARGE: { label: '模拟充值到账', type: 'success' },
  WITHDRAW_FREEZE: { label: '模拟提现冻结', type: 'info' },
  WITHDRAW_SETTLE: { label: '模拟提现完成', type: 'success' },
  WITHDRAW_UNFREEZE: { label: '提现驳回解冻', type: 'warning' },
  ORDER_PAY: { label: '订单支付托管', type: 'warning' },
  ORDER_REFUND: { label: '订单退款', type: 'success' },
  ORDER_SETTLE: { label: '订单结算', type: 'success' },
}

const orderStatusMeta = {
  CREATED: { label: '待支付', type: 'warning' },
  PAID: { label: '已支付', type: 'primary' },
  DELIVERED: { label: '已交付', type: 'success' },
  COMPLETED: { label: '已完成', type: 'success' },
  REFUNDING: { label: '退款审核中', type: 'warning' },
  REFUNDED: { label: '已退款', type: 'info' },
  CANCELLED: { label: '已取消', type: 'info' },
}

const orderActionMeta = {
  CREATE: '创建订单',
  PAY: '支付积分',
  CANCEL: '取消订单',
  TIMEOUT_CANCEL: '超时自动取消',
  DELIVER: '卖家已交付',
  CONFIRM: '买家确认收货',
  AUTO_CONFIRM: '超时自动确认',
  REFUND_REQUEST: '申请退款',
  REFUND_APPROVE: '卖家同意退款',
  REFUND_REJECT: '卖家驳回退款',
  ADMIN_REFUND_APPROVE: '管理员同意退款',
  ADMIN_REFUND_REJECT: '管理员驳回退款',
}

const pointsBucketMeta = {
  AVAILABLE: '可用积分',
  FROZEN: '冻结积分',
  ESCROW: '托管积分',
  ISSUE: '发行账户',
}

const reportTargetTypeMeta = {
  ITEM: { label: '商品', type: 'primary' },
  USER: { label: '用户', type: 'warning' },
}

const reportReasonMeta = {
  FAKE_DESCRIPTION: { label: '描述不符或虚假信息', type: 'warning' },
  PROHIBITED_ITEM: { label: '疑似违禁物品', type: 'danger' },
  FRAUD: { label: '疑似诈骗或诱导站外交易', type: 'danger' },
  HARASSMENT: { label: '骚扰、辱骂或人身攻击', type: 'warning' },
  OTHER: { label: '其他问题', type: 'info' },
}

const reportStatusMeta = {
  PENDING: { label: '待处理', type: 'warning' },
  UPHELD: { label: '举报成立', type: 'danger' },
  DISMISSED: { label: '不予成立', type: 'info' },
}

const reportDecisionMeta = {
  UPHELD: '举报成立',
  DISMISSED: '举报不予成立',
}

const notificationTypeMeta = {
  ORDER_PAID: { label: '订单已支付', type: 'warning' },
  ORDER_DELIVERED: { label: '订单已交付', type: 'primary' },
  ORDER_COMPLETED: { label: '订单已完成', type: 'success' },
  ORDER_REFUND_REQUESTED: { label: '退款申请', type: 'warning' },
  ORDER_REFUND_APPROVED: { label: '退款申请已通过', type: 'success' },
  ORDER_REFUND_REJECTED: { label: '退款申请被驳回', type: 'danger' },
  ORDER_AUTO_CANCEL: { label: '订单超时取消', type: 'info' },
  RECHARGE_APPROVED: { label: '模拟充值已通过', type: 'success' },
  RECHARGE_REJECTED: { label: '模拟充值被驳回', type: 'danger' },
  WITHDRAW_APPROVED: { label: '模拟提现已通过', type: 'success' },
  WITHDRAW_REJECTED: { label: '模拟提现被驳回', type: 'danger' },
  REPORT_HANDLED: { label: '举报处理结果', type: 'warning' },
  REVIEW_RECEIVED: { label: '收到新评价', type: 'primary' },
}

const creditReasonMeta = {
  REVIEW_RECEIVED: { label: '收到交易评价', type: 'primary' },
  REPORT_UPHELD: { label: '举报处理成立', type: 'danger' },
}

export function campusStatusLabel(status) {
  return campusStatusMeta[status]?.label ?? status ?? '未知'
}

export function campusStatusType(status) {
  return campusStatusMeta[status]?.type ?? 'info'
}

export function userStatusLabel(status) {
  return userStatusMeta[status]?.label ?? status ?? '未知'
}

export function userStatusType(status) {
  return userStatusMeta[status]?.type ?? 'info'
}

export function roleLabel(role) {
  return roleMeta[role]?.label ?? role ?? '未知'
}

export function roleType(role) {
  return roleMeta[role]?.type ?? 'info'
}

export function itemStatusLabel(status) {
  return itemStatusMeta[status]?.label ?? status ?? '未知'
}

export function itemStatusType(status) {
  return itemStatusMeta[status]?.type ?? 'info'
}

export function itemConditionLabel(condition) {
  return itemConditionMeta[condition]?.label ?? condition ?? '未知'
}

export function itemConditionType(condition) {
  return itemConditionMeta[condition]?.type ?? 'info'
}

export function pointsRequestStatusLabel(status) {
  return pointsRequestStatusMeta[status]?.label ?? status ?? '未知'
}

export function pointsRequestStatusType(status) {
  return pointsRequestStatusMeta[status]?.type ?? 'info'
}

export function pointsTransactionLabel(type) {
  return pointsTransactionMeta[type]?.label ?? type ?? '未知'
}

export function pointsTransactionType(type) {
  return pointsTransactionMeta[type]?.type ?? 'info'
}

export function pointsBucketLabel(bucket) {
  return pointsBucketMeta[bucket] ?? bucket ?? '未知'
}

export function orderStatusLabel(status) {
  return orderStatusMeta[status]?.label ?? status ?? '未知'
}

export function orderStatusType(status) {
  return orderStatusMeta[status]?.type ?? 'info'
}

export function orderActionLabel(action) {
  return orderActionMeta[action] ?? action ?? '状态变更'
}

export function reportTargetTypeLabel(type) {
  return reportTargetTypeMeta[type]?.label ?? type ?? '未知'
}

export function reportTargetTypeType(type) {
  return reportTargetTypeMeta[type]?.type ?? 'info'
}

export function reportReasonLabel(reason) {
  return reportReasonMeta[reason]?.label ?? reason ?? '未知'
}

export function reportStatusLabel(status) {
  return reportStatusMeta[status]?.label ?? status ?? '未知'
}

export function reportStatusType(status) {
  return reportStatusMeta[status]?.type ?? 'info'
}

export function reportDecisionLabel(decision) {
  return reportDecisionMeta[decision] ?? decision ?? '未知'
}

export function notificationTypeLabel(type) {
  return notificationTypeMeta[type]?.label ?? type ?? '通知'
}

export function notificationTypeType(type) {
  return notificationTypeMeta[type]?.type ?? 'info'
}

export function creditReasonLabel(reason) {
  return creditReasonMeta[reason]?.label ?? reason ?? '信用变更'
}

export function formatDateTime(value) {
  if (!value) {
    return '—'
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  })
}
