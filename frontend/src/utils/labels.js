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
  ORDER_SETTLE: { label: '订单结算', type: 'success' },
}

const pointsBucketMeta = {
  AVAILABLE: '可用积分',
  FROZEN: '冻结积分',
  ESCROW: '托管积分',
  ISSUE: '发行账户',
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
