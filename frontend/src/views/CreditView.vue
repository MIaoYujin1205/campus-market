<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { creditReasonLabel, formatDateTime } from '@/utils/labels'

const auth = useAuthStore()
const router = useRouter()

const summary = ref(null)
const loading = ref(true)
const loadError = ref('')
const page = ref(1)
const size = ref(20)
const total = ref(0)

const scorePercent = computed(() => {
  const score = Number(summary.value?.creditScore ?? 0)
  return Math.min(100, Math.max(0, Math.round((score / 150) * 100)))
})

async function loadCredit() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await http.get('/users/me/credit', {
      params: { page: page.value, size: size.value },
    })
    summary.value = data
    total.value = Number(data.total ?? 0)
    page.value = Number(data.page ?? page.value)
    size.value = Number(data.size ?? size.value)
  } catch (error) {
    if (error?.status === 401) {
      auth.setUser(null)
      router.replace({ name: 'login', query: { redirect: '/credit' } })
      return
    }
    loadError.value = error?.message || '信用记录加载失败，请稍后再试'
  } finally {
    loading.value = false
  }
}

async function handlePage(nextPage) {
  page.value = nextPage
  await loadCredit()
}

async function handleSize(nextSize) {
  size.value = nextSize
  page.value = 1
  await loadCredit()
}

onMounted(loadCredit)
</script>

<template>
  <section class="credit-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>信用记录</h1>
        <p>
          信用分用于记录交易评价和举报处理带来的加分、扣分。它是本演示项目的学习性规则，
          不是真实征信、风控或金融评分，也不会影响现实中的任何信用记录。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button plain @click="router.push('/profile')">返回个人中心</el-button>
        <el-button
          v-if="auth.user"
          type="primary"
          plain
          @click="router.push(`/users/${auth.user.id}`)"
        >
          查看公开主页
        </el-button>
      </div>
    </div>

    <div class="note-box credit-demo-note">
      <strong>演示规则：</strong>
      初始 100 分，区间 0–150。交易评价 4–5 星 +1、3 星不变、1–2 星 −2；
      举报成立扣被举报用户 5 分。所有变动均写入流水，同一业务引用只记一次，不重复加扣。
    </div>

    <div v-if="loadError" class="note-box credit-error-note">
      <strong>加载失败：</strong>{{ loadError }}
      <el-button size="small" plain @click="loadCredit">重试</el-button>
    </div>

    <div v-if="loading && !summary" class="card empty-state credit-loading">
      正在加载信用记录...
    </div>

    <template v-else-if="summary">
      <div class="credit-overview">
        <section class="card credit-score-card" aria-label="当前信用分">
          <div class="credit-score-head">
            <span>当前信用分</span>
            <el-tag type="success" effect="plain">正常</el-tag>
          </div>
          <div class="credit-score-value">{{ summary.creditScore }}</div>
          <div class="credit-scale" role="img" aria-label="信用分刻度 0 到 150">
            <span class="credit-scale-fill" :style="{ width: `${scorePercent}%` }"></span>
          </div>
          <div class="credit-scale-labels">
            <span>0</span>
            <span>75</span>
            <span>150</span>
          </div>
          <p class="muted-text credit-score-hint">
            满分 150，下限 0。评分和举报处理只做演示记录，不涉及真实权益。
          </p>
        </section>

        <section class="card credit-rules-card" aria-label="信用分规则">
          <div class="card-heading">
            <div>
              <h2>分数如何变化</h2>
              <p>规则在后端统一计算，前端只展示结果与流水。</p>
            </div>
          </div>
          <ul class="credit-rule-list">
            <li>
              <span class="credit-rule-name">收到 4–5 星评价</span>
              <span class="credit-delta positive">+1</span>
              <span class="muted-text">由被评价的一方获得</span>
            </li>
            <li>
              <span class="credit-rule-name">收到 3 星评价</span>
              <span class="credit-delta neutral">0</span>
              <span class="muted-text">仍会保留一条 delta=0 的变更流水</span>
            </li>
            <li>
              <span class="credit-rule-name">收到 1–2 星评价</span>
              <span class="credit-delta negative">−2</span>
              <span class="muted-text">评价提交时计入</span>
            </li>
            <li>
              <span class="credit-rule-name">举报处理成立</span>
              <span class="credit-delta negative">−5</span>
              <span class="muted-text">仅管理员审核为成立时扣分</span>
            </li>
          </ul>
        </section>
      </div>

      <section class="card table-card credit-log-card">
        <div class="card-heading">
          <div>
            <h2>信用分流水</h2>
            <p>
              每条记录都包含变动原因、变动前后分数和业务引用；共 {{ total }} 条。
            </p>
          </div>
          <el-button size="small" :loading="loading" @click="loadCredit">刷新</el-button>
        </div>

        <div v-if="!(summary.items?.length)" class="empty-state credit-empty">
          还没有信用分变动记录。完成一笔订单并收到评价后，会在这里出现流水。
        </div>
        <el-table
          v-else
          v-loading="loading"
          :data="summary.items"
          row-key="id"
          class="admin-table credit-log-table"
        >
          <el-table-column label="时间" min-width="150">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="原因" min-width="140">
            <template #default="{ row }">
              <el-tag type="info" effect="plain">{{ creditReasonLabel(row.reason) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="变动" width="88" align="right">
            <template #default="{ row }">
              <span
                class="credit-delta"
                :class="row.delta > 0 ? 'positive' : row.delta < 0 ? 'negative' : 'neutral'"
              >
                {{ row.delta > 0 ? '+' : '' }}{{ row.delta }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="变动前 → 后" width="126" align="center">
            <template #default="{ row }">
              {{ row.scoreBefore }} → <strong>{{ row.scoreAfter }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="说明" min-width="240">
            <template #default="{ row }">{{ row.note || '—' }}</template>
          </el-table-column>
        </el-table>

        <div v-if="total > 0" class="table-pagination credit-pagination">
          <el-pagination
            v-model:current-page="page"
            v-model:page-size="size"
            :page-sizes="[10, 20, 50]"
            :total="total"
            layout="total, sizes, prev, pager, next"
            background
            @current-change="handlePage"
            @size-change="handleSize"
          />
        </div>
      </section>
    </template>
  </section>
</template>
