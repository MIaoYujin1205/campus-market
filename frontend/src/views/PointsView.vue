<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  formatDateTime,
  pointsBucketLabel,
  pointsRequestStatusLabel,
  pointsRequestStatusType,
  pointsTransactionLabel,
  pointsTransactionType,
} from '@/utils/labels'

const router = useRouter()
const auth = useAuthStore()

const loading = ref(true)
const submitting = ref('')
const loadError = ref('')
const summary = reactive({
  available: 0,
  frozen: 0,
  total: 0,
  withdrawable: 0,
  settledIncome: 0,
  pendingRecharge: 0,
  pendingWithdraw: 0,
  demoMode: true,
})
const rechargeForm = reactive({ amount: 100 })
const withdrawForm = reactive({ amount: 20 })
const recharges = ref([])
const withdrawals = ref([])
const transactions = ref([])
const rechargePage = reactive({ page: 1, size: 5, total: 0 })
const withdrawPage = reactive({ page: 1, size: 5, total: 0 })
const txPage = reactive({ page: 1, size: 10, total: 0 })

const demoEnabled = computed(() => summary.demoMode !== false)
const canWithdraw = computed(() => demoEnabled.value && Number(summary.withdrawable) > 0)

function formatPoints(value) {
  return Number(value ?? 0).toLocaleString('zh-CN')
}

function signedPoints(value) {
  const number = Number(value ?? 0)
  return `${number > 0 ? '+' : ''}${formatPoints(number)}`
}

function applyPage(target, page, data) {
  target.value = data.items ?? []
  page.page = data.page ?? page.page
  page.size = data.size ?? page.size
  page.total = data.total ?? 0
}

async function redirectToLogin() {
  auth.setUser(null)
  await router.replace({ name: 'login', query: { redirect: '/points' } })
}

async function loadAll() {
  loading.value = true
  loadError.value = ''
  try {
    const [me, rechargeData, withdrawalData, transactionData] = await Promise.all([
      http.get('/points/me'),
      http.get('/points/recharges', { params: { page: rechargePage.page, size: rechargePage.size } }),
      http.get('/points/withdrawals', { params: { page: withdrawPage.page, size: withdrawPage.size } }),
      http.get('/points/transactions', { params: { page: txPage.page, size: txPage.size } }),
    ])
    Object.assign(summary, me)
    applyPage(recharges, rechargePage, rechargeData)
    applyPage(withdrawals, withdrawPage, withdrawalData)
    applyPage(transactions, txPage, transactionData)
  } catch (error) {
    if (error?.status === 401) {
      await redirectToLogin()
      return
    }
    loadError.value = error?.message || '积分数据加载失败，请稍后重试'
    ElMessage.error(loadError.value)
  } finally {
    loading.value = false
  }
}

async function changeRechargePage(page) {
  rechargePage.page = page
  await loadAll()
}

async function changeWithdrawPage(page) {
  withdrawPage.page = page
  await loadAll()
}

async function changeTransactionPage(page) {
  txPage.page = page
  await loadAll()
}

function validateAmount(amount) {
  if (!Number.isInteger(amount)) {
    return '请输入整数积分'
  }
  if (amount < 1 || amount > 100000) {
    return '单次申请积分需为 1–100000 的整数'
  }
  return ''
}

function newClientRequestId(prefix) {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `${prefix}-${crypto.randomUUID()}`
  }
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function handleActionError(error) {
  if (error?.status === 401) {
    redirectToLogin()
    return
  }
  ElMessage.error(error?.message || '操作失败，请稍后重试')
}

async function submitRecharge() {
  if (submitting.value) {
    return
  }
  const amount = rechargeForm.amount
  const invalid = validateAmount(amount)
  if (invalid) {
    ElMessage.warning(invalid)
    return
  }
  submitting.value = 'recharge'
  try {
    await fetchCsrf()
    await http.post('/points/recharges', {
      amount,
      clientRequestId: newClientRequestId('recharge'),
    })
    ElMessage.success('模拟充值申请已提交，等待管理员审核')
    rechargeForm.amount = 100
    rechargePage.page = 1
    await loadAll()
  } catch (error) {
    handleActionError(error)
  } finally {
    submitting.value = ''
  }
}

async function submitWithdrawal() {
  if (submitting.value) {
    return
  }
  const amount = withdrawForm.amount
  const invalid = validateAmount(amount)
  if (invalid) {
    ElMessage.warning(invalid)
    return
  }
  if (Number(amount) > Number(summary.withdrawable)) {
    ElMessage.warning(`当前可提现额度为 ${formatPoints(summary.withdrawable)} 积分；充值积分不计入可提现额度`)
    return
  }
  try {
    await ElMessageBox.confirm(
      `申请模拟提现 ${formatPoints(amount)} 积分后，该金额会先从可用积分冻结。管理员通过后记为模拟提现完成，驳回则解冻回可用余额；全程不产生真实打款。`,
      '提交模拟提现申请',
      { confirmButtonText: '确认申请', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }
  submitting.value = 'withdraw'
  try {
    await fetchCsrf()
    await http.post('/points/withdrawals', {
      amount,
      clientRequestId: newClientRequestId('withdraw'),
    })
    ElMessage.success('模拟提现申请已提交，对应积分已冻结')
    withdrawForm.amount = 20
    withdrawPage.page = 1
    await loadAll()
  } catch (error) {
    handleActionError(error)
  } finally {
    submitting.value = ''
  }
}

onMounted(loadAll)
</script>

<template>
  <section class="points-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>积分账户</h1>
        <p>
          查看可用、冻结与可提现额度；提交模拟充值和模拟提现申请，并追踪每一笔积分流水。
          积分只用于演示，不接入真实支付通道。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button plain :loading="loading" @click="loadAll">刷新余额</el-button>
        <el-button plain @click="router.push('/items')">去商品广场</el-button>
      </div>
    </div>

    <div class="note-box points-demo-note">
      <strong>演示用途：</strong>
      所有充值、提现和审核都是模拟流程，不产生真实扣款或打款。充值积分不可提现；
      只有演示预置或已完成订单的模拟销售所得可申请提现；用户之间不能直接转账。
      阶段三暂未接入订单支付，当前“可提现额度”来自明确标注的演示销售所得。
    </div>

    <div v-if="loadError" class="note-box points-error-note" role="alert">
      <strong>加载失败：</strong>{{ loadError }}
    </div>
    <div v-if="!demoEnabled" class="note-box points-error-note" role="alert">
      <strong>演示模式未开启：</strong>当前后端关闭了模拟充提功能，提交申请会被拒绝。
    </div>

    <div class="points-summary-grid" v-loading="loading">
      <article class="card points-summary-card points-summary-available">
        <span class="points-summary-label">可用积分</span>
        <strong>{{ formatPoints(summary.available) }}</strong>
        <small>后续阶段可用于模拟购买；当前阶段暂不接入订单支付。</small>
      </article>
      <article class="card points-summary-card points-summary-frozen">
        <span class="points-summary-label">冻结积分</span>
        <strong>{{ formatPoints(summary.frozen) }}</strong>
        <small>模拟提现审核期间冻结的积分；驳回后会解冻回可用余额。</small>
      </article>
      <article class="card points-summary-card points-summary-withdrawable">
        <span class="points-summary-label">可提现额度</span>
        <strong>{{ formatPoints(summary.withdrawable) }}</strong>
        <small>仅来自演示预置或已完成订单的模拟销售所得；充值积分不计入。</small>
      </article>
      <article class="card points-summary-card points-summary-settled">
        <span class="points-summary-label">累计模拟销售所得</span>
        <strong>{{ formatPoints(summary.settledIncome) }}</strong>
        <small>演示结算与后续订单结算的正向入账总额，是提现额度的来源上限。</small>
      </article>
    </div>

    <div class="points-mini-stats" aria-label="待审核申请摘要">
      <span>账户合计 <strong>{{ formatPoints(summary.total) }}</strong> 积分</span>
      <span>待审核充值 <strong>{{ formatPoints(summary.pendingRecharge) }}</strong> 积分</span>
      <span>待审核提现 <strong>{{ formatPoints(summary.pendingWithdraw) }}</strong> 积分</span>
    </div>

    <div class="points-action-grid">
      <article class="card points-action-card">
        <div class="points-action-head">
          <div>
            <h2>模拟充值</h2>
            <p>提交申请不会立即到账；管理员在“积分审核”通过后，才发放模拟积分。</p>
          </div>
          <el-tag effect="plain" type="warning">演示用途</el-tag>
        </div>
        <div class="points-form-field">
          <span class="points-field-label">模拟充值金额</span>
          <el-input-number
            v-model="rechargeForm.amount"
            :min="1"
            :max="100000"
            :step="10"
            :precision="0"
            controls-position="right"
            class="points-amount-input"
            aria-label="模拟充值金额"
          />
          <p class="points-field-hint">1–100,000 积分。不会产生真实扣款，充值积分不可提现。</p>
        </div>
        <div class="points-quick-amounts" aria-label="快速选择充值金额">
          <span>快捷金额</span>
          <el-button
            v-for="amount in [100, 300, 500]"
            :key="amount"
            size="small"
            plain
            @click="rechargeForm.amount = amount"
          >
            {{ amount }}
          </el-button>
        </div>
        <div class="points-form-actions">
          <el-button
            type="primary"
            :loading="submitting === 'recharge'"
            :disabled="!demoEnabled || submitting === 'withdraw'"
            @click="submitRecharge"
          >
            提交模拟充值申请
          </el-button>
        </div>
      </article>

      <article class="card points-action-card">
        <div class="points-action-head">
          <div>
            <h2>模拟提现</h2>
            <p>只有模拟销售所得可申请；申请时先冻结，管理员审核通过后记为演示完成。</p>
          </div>
          <el-tag effect="plain" type="warning">演示用途</el-tag>
        </div>
        <div class="points-form-field">
          <span class="points-field-label">模拟提现金额</span>
          <el-input-number
            v-model="withdrawForm.amount"
            :min="1"
            :max="100000"
            :step="10"
            :precision="0"
            controls-position="right"
            class="points-amount-input"
            aria-label="模拟提现金额"
          />
          <p class="points-field-hint">
            当前可提现额度 {{ formatPoints(summary.withdrawable) }} 积分；申请后先从可用积分冻结。
            充值积分不可提现，全程不产生真实打款。
          </p>
        </div>
        <div class="points-quick-amounts points-withdraw-quick" aria-label="快速选择提现金额">
          <span>当前额度</span>
          <el-button
            v-if="summary.withdrawable > 0"
            size="small"
            plain
            @click="withdrawForm.amount = Number(summary.withdrawable)"
          >
            全额 {{ formatPoints(summary.withdrawable) }}
          </el-button>
          <el-button
            v-if="summary.withdrawable > 50"
            size="small"
            plain
            @click="withdrawForm.amount = 50"
          >
            50
          </el-button>
          <span v-if="!canWithdraw" class="points-no-quota">当前没有可提现额度，只能先体验模拟充值。</span>
        </div>
        <div class="points-form-actions">
          <el-button
            type="primary"
            :loading="submitting === 'withdraw'"
            :disabled="!canWithdraw || submitting === 'recharge'"
            @click="submitWithdrawal"
          >
            提交模拟提现申请
          </el-button>
        </div>
      </article>
    </div>

    <article class="card points-section-card">
      <div class="points-section-head">
        <div>
          <h2>我的模拟充值申请</h2>
          <p>申请先进入待审核；管理员通过后产生“模拟充值到账”流水，驳回不产生入账。</p>
        </div>
        <el-tag effect="plain" type="info">共 {{ rechargePage.total }} 条</el-tag>
      </div>
      <div class="points-table-wrap">
        <el-table v-if="recharges.length" :data="recharges" stripe class="points-table points-request-table">
          <el-table-column label="申请积分" width="110">
            <template #default="{ row }">{{ formatPoints(row.amount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="pointsRequestStatusType(row.status)" effect="plain">
                {{ pointsRequestStatusLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="提交时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="审核时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.reviewedAt) }}</template>
          </el-table-column>
          <el-table-column label="审核说明" min-width="200">
            <template #default="{ row }">
              <span v-if="row.status === 'REJECTED' && row.rejectReason" class="points-reject-text">
                {{ row.rejectReason }}
              </span>
              <span v-else class="muted-text">—</span>
            </template>
          </el-table-column>
        </el-table>
        <div v-else class="empty-state points-empty">还没有模拟充值申请。提交后可以在这里查看审核进度。</div>
      </div>
      <el-pagination
        v-if="rechargePage.total > rechargePage.size"
        :current-page="rechargePage.page"
        :page-size="rechargePage.size"
        :total="rechargePage.total"
        layout="prev, pager, next"
        background
        class="points-pagination"
        @current-change="changeRechargePage"
      />
    </article>

    <article class="card points-section-card">
      <div class="points-section-head">
        <div>
          <h2>我的模拟提现申请</h2>
          <p>申请时冻结积分；管理员驳回会解冻回可用余额，通过后记为模拟提现完成。</p>
        </div>
        <el-tag effect="plain" type="info">共 {{ withdrawPage.total }} 条</el-tag>
      </div>
      <div class="points-table-wrap">
        <el-table v-if="withdrawals.length" :data="withdrawals" stripe class="points-table points-request-table">
          <el-table-column label="申请积分" width="110">
            <template #default="{ row }">{{ formatPoints(row.amount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="pointsRequestStatusType(row.status)" effect="plain">
                {{ pointsRequestStatusLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="提交时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="审核时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.reviewedAt) }}</template>
          </el-table-column>
          <el-table-column label="审核说明" min-width="200">
            <template #default="{ row }">
              <span v-if="row.status === 'REJECTED' && row.rejectReason" class="points-reject-text">
                {{ row.rejectReason }}
              </span>
              <span v-else class="muted-text">—</span>
            </template>
          </el-table-column>
        </el-table>
        <div v-else class="empty-state points-empty">还没有模拟提现申请。只有可提现的模拟销售所得可以申请提现。</div>
      </div>
      <el-pagination
        v-if="withdrawPage.total > withdrawPage.size"
        :current-page="withdrawPage.page"
        :page-size="withdrawPage.size"
        :total="withdrawPage.total"
        layout="prev, pager, next"
        background
        class="points-pagination"
        @current-change="changeWithdrawPage"
      />
    </article>

    <article class="card points-section-card">
      <div class="points-section-head">
        <div>
          <h2>积分流水</h2>
          <p>按交易分页；只展示与你账户有关的分录。每笔交易至少包含两条分录，金额之和为 0。</p>
        </div>
        <el-tag effect="plain" type="info">共 {{ txPage.total }} 笔</el-tag>
      </div>
      <div class="points-table-wrap">
        <el-table v-if="transactions.length" :data="transactions" stripe class="points-table points-ledger-table">
          <el-table-column label="时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="类型" width="165">
            <template #default="{ row }">
              <el-tag :type="pointsTransactionType(row.type)" effect="plain">
                {{ pointsTransactionLabel(row.type) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="你的分录" min-width="270">
            <template #default="{ row }">
              <div v-if="row.entries.length" class="points-entry-list">
                <span
                  v-for="(entry, index) in row.entries"
                  :key="`${row.id}-${index}`"
                  class="points-entry"
                  :class="entry.amount >= 0 ? 'points-entry-positive' : 'points-entry-negative'"
                >
                  <span>{{ pointsBucketLabel(entry.bucket) }} {{ signedPoints(entry.amount) }}</span>
                  <small>余额 {{ formatPoints(entry.balanceAfter) }}</small>
                </span>
              </div>
              <span v-else class="muted-text">—</span>
            </template>
          </el-table-column>
          <el-table-column label="交易说明" min-width="250">
            <template #default="{ row }">
              <div class="points-txn-memo">{{ row.memo }}</div>
              <div class="points-txn-no">交易号 {{ row.txnNo }}</div>
            </template>
          </el-table-column>
        </el-table>
        <div v-else class="empty-state points-empty">还没有积分流水。提交充值申请并经管理员通过后，会在这里出现“模拟充值到账”。</div>
      </div>
      <el-pagination
        v-if="txPage.total > txPage.size"
        :current-page="txPage.page"
        :page-size="txPage.size"
        :total="txPage.total"
        layout="prev, pager, next"
        background
        class="points-pagination"
        @current-change="changeTransactionPage"
      />
    </article>
  </section>
</template>
