<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

const stats = ref(null)
const loading = ref(true)
const loadError = ref('')

const trend = computed(() => stats.value?.trend ?? [])
const trendMax = computed(() => {
  const values = trend.value.flatMap((day) =>
    [day.newUsers, day.newItems, day.newOrders, day.completedOrders].map((value) =>
      Number(value) || 0,
    ),
  )
  return Math.max(1, ...values)
})
const averageRatingText = computed(() => {
  if (!stats.value || Number(stats.value.reviewCount) === 0) {
    return '—'
  }
  return Number(stats.value.averageRating).toFixed(2)
})

const todoItems = computed(() => {
  if (!stats.value) return []
  return [
    {
      key: 'items',
      label: '商品待审核',
      value: stats.value.pendingItems,
      hint: '审核通过后才公开展示',
      to: '/admin/items',
    },
    {
      key: 'recharges',
      label: '模拟充值待审',
      value: stats.value.pendingRecharges,
      hint: '通过后才发放模拟积分',
      to: '/admin/points',
    },
    {
      key: 'withdrawals',
      label: '模拟提现待审',
      value: stats.value.pendingWithdrawals,
      hint: '申请中已冻结相应积分',
      to: '/admin/points',
    },
    {
      key: 'reports',
      label: '举报待处理',
      value: stats.value.pendingReports,
      hint: '成立将扣除被举报人信用分',
      to: '/admin/reports',
    },
    {
      key: 'refunds',
      label: '订单退款待审',
      value: stats.value.pendingRefunds,
      hint: '退款申请等待管理员处理',
      to: '/admin/orders',
    },
  ]
})

function formatNumber(value) {
  return Number(value ?? 0).toLocaleString('zh-CN')
}

function trendTotal(key) {
  return trend.value.reduce((sum, day) => sum + (Number(day[key]) || 0), 0)
}

function barStyle(value) {
  const count = Number(value) || 0
  return { height: `${Math.max(4, Math.round((count / trendMax.value) * 100))}%` }
}

function trendLabel(day, key, suffix) {
  const labels = {
    newUsers: '新增用户',
    newItems: '新增商品',
    newOrders: '新增订单',
    completedOrders: '完成订单',
  }
  return `${day.date} ${labels[key]} ${day[key]} ${suffix}`
}

async function loadStats() {
  loading.value = true
  loadError.value = ''
  try {
    stats.value = await http.get('/admin/stats')
  } catch (error) {
    if (error?.status === 401) {
      auth.setUser(null)
      router.replace({ name: 'login', query: { redirect: '/admin' } })
      return
    }
    loadError.value =
      error?.status === 403 ? '当前账号没有管理员权限。' : error?.message || '统计数据加载失败，请稍后再试'
  } finally {
    loading.value = false
  }
}

onMounted(loadStats)
</script>

<template>
  <section class="admin-dashboard-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>管理后台总览</h1>
        <p>
          实时统计本地演示库中的账户、商品、订单、积分与审核待办。
          所有数值来自模拟业务，不代表真实业务规模。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button plain @click="router.push('/admin/users')">用户管理</el-button>
        <el-button plain @click="router.push('/admin/items')">商品审核</el-button>
        <el-button plain @click="router.push('/admin/points')">积分审核</el-button>
        <el-button plain @click="router.push('/admin/orders')">订单管理</el-button>
        <el-button plain @click="router.push('/admin/reports')">举报处理</el-button>
        <el-button type="primary" :loading="loading" @click="loadStats">刷新</el-button>
      </div>
    </div>

    <div class="note-box dashboard-demo-note">
      <strong>演示用途：</strong>
      统计由数据库实时聚合，没有接入埋点、真实支付或真实用户数据。
      如需重置演示数据，请停止服务后删除本地 H2 数据目录，再以 local profile 重新启动。
    </div>

    <div v-if="loadError" class="note-box dashboard-error-note">
      <strong>加载失败：</strong>{{ loadError }}
      <el-button size="small" plain @click="loadStats">重试</el-button>
    </div>

    <div v-if="loading && !stats" class="card empty-state dashboard-loading">
      正在汇总演示数据...
    </div>

    <template v-else-if="stats">
      <div class="dashboard-section-head">
        <h2>待办处理</h2>
        <span class="muted-text">点击卡片进入对应审核页面</span>
      </div>
      <div class="admin-todo-grid">
        <router-link
          v-for="item in todoItems"
          :key="item.key"
          :to="item.to"
          class="card admin-todo-card"
          :class="{ 'admin-todo-zero': Number(item.value) === 0 }"
        >
          <span class="admin-todo-label">{{ item.label }}</span>
          <strong class="admin-todo-value">{{ formatNumber(item.value) }}</strong>
          <span class="admin-todo-hint">{{ item.hint }}</span>
        </router-link>
      </div>

      <div class="dashboard-section-head">
        <h2>核心数据</h2>
        <span class="muted-text">截至本次刷新</span>
      </div>
      <div class="admin-metrics-grid">
        <section class="card admin-metric-card">
          <span class="admin-metric-label">注册用户</span>
          <strong class="admin-metric-value">{{ formatNumber(stats.userTotal) }}</strong>
          <p class="admin-metric-hint">
            正常 {{ formatNumber(stats.activeUsers) }} · 已认证 {{ formatNumber(stats.verifiedUsers) }} ·
            封禁 {{ formatNumber(stats.bannedUsers) }}
          </p>
          <p class="admin-metric-sub">近 7 天新增 {{ formatNumber(stats.newUsers7d) }} 人</p>
        </section>

        <section class="card admin-metric-card">
          <span class="admin-metric-label">商品</span>
          <strong class="admin-metric-value">{{ formatNumber(stats.itemTotal) }}</strong>
          <p class="admin-metric-hint">
            在售 {{ formatNumber(stats.onSaleItems) }} · 待审核 {{ formatNumber(stats.pendingItems) }} ·
            已售出 {{ formatNumber(stats.soldItems) }}
          </p>
          <p class="admin-metric-sub">近 7 天新增 {{ formatNumber(stats.newItems7d) }} 件</p>
        </section>

        <section class="card admin-metric-card">
          <span class="admin-metric-label">订单</span>
          <strong class="admin-metric-value">{{ formatNumber(stats.orderTotal) }}</strong>
          <p class="admin-metric-hint">
            已完成 {{ formatNumber(stats.completedOrders) }} · 退款审核中
            {{ formatNumber(stats.refundingOrders) }} · 已退款 {{ formatNumber(stats.refundedOrders) }} ·
            已取消 {{ formatNumber(stats.cancelledOrders) }}
          </p>
          <p class="admin-metric-sub">
            累计完成订单积分 {{ formatNumber(stats.completedOrderPoints) }}
          </p>
        </section>

        <section class="card admin-metric-card">
          <span class="admin-metric-label">用户可用积分</span>
          <strong class="admin-metric-value">{{ formatNumber(stats.availablePoints) }}</strong>
          <p class="admin-metric-hint">
            用户冻结 {{ formatNumber(stats.frozenPoints) }} · 平台托管
            {{ formatNumber(stats.escrowPoints) }}
          </p>
          <p class="admin-metric-sub">全部为模拟积分，不可兑换真实货币</p>
        </section>
      </div>

      <div class="admin-dashboard-secondary">
        <section class="card admin-trust-card">
          <div class="card-heading">
            <div>
              <h2>评价与举报</h2>
              <p>用于观察演示环境中的信任互动。</p>
            </div>
          </div>
          <div class="admin-trust-grid">
            <div>
              <span class="admin-trust-label">交易评价</span>
              <strong>{{ formatNumber(stats.reviewCount) }}</strong>
              <span class="muted-text">条</span>
            </div>
            <div>
              <span class="admin-trust-label">平均评分</span>
              <strong>{{ averageRatingText }}</strong>
              <span class="muted-text">/ 5</span>
            </div>
            <div>
              <span class="admin-trust-label">举报总数</span>
              <strong>{{ formatNumber(stats.reportTotal) }}</strong>
              <span class="muted-text">条</span>
            </div>
            <div>
              <span class="admin-trust-label">举报成立</span>
              <strong>{{ formatNumber(stats.reportUpheld) }}</strong>
              <span class="muted-text">条</span>
            </div>
          </div>
        </section>

        <section class="card admin-trend-card">
          <div class="card-heading">
            <div>
              <h2>近 7 天新增趋势</h2>
              <p>
                新增用户 {{ trendTotal('newUsers') }} · 新商品 {{ trendTotal('newItems') }} ·
                新订单 {{ trendTotal('newOrders') }} · 完成订单 {{ trendTotal('completedOrders') }}
              </p>
            </div>
          </div>

          <div v-if="trend.length === 0" class="empty-state admin-trend-empty">暂无趋势数据</div>
          <template v-else>
            <div class="trend-legend" aria-hidden="true">
              <span><i class="trend-dot trend-dot-users"></i>新增用户</span>
              <span><i class="trend-dot trend-dot-items"></i>新增商品</span>
              <span><i class="trend-dot trend-dot-orders"></i>新增订单</span>
              <span><i class="trend-dot trend-dot-completed"></i>完成订单</span>
            </div>
            <div class="trend-chart" role="img" aria-label="近 7 天新增用户、商品、订单与完成订单趋势柱状图">
              <div v-for="day in trend" :key="day.date" class="trend-column">
                <div class="trend-bars">
                  <span
                    class="trend-bar trend-bar-users"
                    :style="barStyle(day.newUsers)"
                    :title="trendLabel(day, 'newUsers', '人')"
                  ></span>
                  <span
                    class="trend-bar trend-bar-items"
                    :style="barStyle(day.newItems)"
                    :title="trendLabel(day, 'newItems', '件')"
                  ></span>
                  <span
                    class="trend-bar trend-bar-orders"
                    :style="barStyle(day.newOrders)"
                    :title="trendLabel(day, 'newOrders', '笔')"
                  ></span>
                  <span
                    class="trend-bar trend-bar-completed"
                    :style="barStyle(day.completedOrders)"
                    :title="trendLabel(day, 'completedOrders', '笔')"
                  ></span>
                </div>
                <span class="trend-date">{{ String(day.date).slice(5) }}</span>
              </div>
            </div>
          </template>
        </section>
      </div>
    </template>
  </section>
</template>
