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
