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
