<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { campusStatusLabel, campusStatusType, formatDateTime } from '@/utils/labels'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const userId = computed(() => Number(route.params.id))
const validUserId = computed(() => Number.isInteger(userId.value) && userId.value > 0)

const user = ref(null)
const reviews = ref(null)
const loading = ref(true)
const reviewLoading = ref(false)
const loadError = ref('')
const reviewError = ref('')
const page = ref(1)
const size = ref(5)

const isSelf = computed(() => Boolean(auth.user && Number(auth.user.id) === userId.value))
const initial = computed(() => (user.value?.nickname || '?').slice(0, 1).toUpperCase())
const reviewCount = computed(() => Number(reviews.value?.reviewCount ?? 0))
const averageNumber = computed(() => Number(reviews.value?.averageRating ?? 0))
const averageText = computed(() =>
  reviewCount.value > 0 ? averageNumber.value.toFixed(1) : '—',
)

function goReport() {
  router.push({
    path: '/reports/new',
    query: { targetType: 'USER', targetId: userId.value },
  })
}

async function loadProfile() {
  loading.value = true
  loadError.value = ''
  user.value = null
  try {
    user.value = await http.get(`/users/${userId.value}`)
  } catch (error) {
    loadError.value = error?.message || '用户不存在或暂不可查看'
  } finally {
    loading.value = false
  }
}

async function loadReviews() {
  reviewLoading.value = true
  reviewError.value = ''
  try {
    const data = await http.get(`/users/${userId.value}/reviews`, {
      params: { page: page.value, size: size.value },
    })
    reviews.value = data
    page.value = Number(data.page ?? page.value)
    size.value = Number(data.size ?? size.value)
  } catch (error) {
    reviewError.value = error?.message || '评价加载失败，请稍后再试'
  } finally {
    reviewLoading.value = false
  }
}

async function loadAll() {
  if (!validUserId.value) {
    loading.value = false
    loadError.value = '用户不存在或链接无效'
    return
  }
  page.value = 1
  reviews.value = null
  await loadProfile()
  if (user.value) {
    await loadReviews()
  }
}

async function handlePage(nextPage) {
  page.value = nextPage
  await loadReviews()
}

async function handleSize(nextSize) {
  size.value = nextSize
  page.value = 1
  await loadReviews()
}

watch(userId, loadAll, { immediate: true })
</script>

<template>
  <section class="public-user-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>用户公开主页</h1>
        <p>
          这里只展示对方主动填写的公开资料和收到的交易评价。邮箱、学号、联系方式与账号状态
          不会出现在公开主页，联系方式只在已支付的订单中向交易对方展示。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button plain @click="router.push('/items')">去商品广场</el-button>
        <el-button v-if="isSelf" type="primary" plain @click="router.push('/profile')">
          我的个人中心
        </el-button>
        <el-button
          v-else-if="auth.isLoggedIn && user"
          type="warning"
          plain
          @click="goReport"
        >
          举报该用户
        </el-button>
      </div>
    </div>

    <div v-if="loading" class="card empty-state public-user-loading">正在加载公开资料...</div>

    <div v-else-if="loadError" class="card empty-state public-user-error">
      <p>{{ loadError }}</p>
      <el-button type="primary" plain @click="router.push('/items')">返回商品广场</el-button>
    </div>

    <template v-else-if="user">
      <div class="public-profile-layout">
        <section class="card public-profile-card">
          <div class="public-profile-main">
            <div class="public-profile-avatar">{{ initial }}</div>
            <div class="public-profile-identity">
              <div class="public-profile-name-row">
                <h2>{{ user.nickname }}</h2>
                <el-tag :type="campusStatusType(user.campusStatus)" effect="plain">
                  {{ campusStatusLabel(user.campusStatus) }}
                </el-tag>
              </div>
              <p class="muted-text">
                校园集市公开资料 · 注册于 {{ formatDateTime(user.createdAt) }}
              </p>
            </div>
          </div>

          <p class="public-profile-bio">{{ user.bio || '这位同学还没有填写个人简介。' }}</p>

          <dl class="public-profile-facts">
            <div>
              <dt>学校</dt>
              <dd>{{ user.school || '未填写' }}</dd>
            </div>
            <div>
              <dt>专业</dt>
              <dd>{{ user.major || '未填写' }}</dd>
            </div>
            <div>
              <dt>年级</dt>
              <dd>{{ user.grade || '未填写' }}</dd>
            </div>
            <div>
              <dt>信用分</dt>
              <dd>
                <strong class="public-credit-score">{{ user.creditScore ?? 100 }}</strong>
                <span class="muted-text"> / 150（演示规则）</span>
              </dd>
            </div>
          </dl>

          <p class="note-box public-profile-privacy-note">
            公开接口只返回昵称、校园展示状态、学校、专业、年级、简介、信用分和注册时间；
            学校与专业为演示环境中的可选展示资料，不代表已经核验真实身份。
          </p>
        </section>

        <section class="card public-review-summary-card" aria-label="收到的评价概览">
          <div class="public-review-summary-label">收到的交易评价</div>
          <div class="public-review-average">{{ averageText }}</div>
          <div class="public-review-stars">
            <el-rate
              :model-value="averageNumber"
              disabled
              allow-half
              :aria-label="`平均评分 ${averageText}`"
            />
          </div>
          <p class="muted-text">
            平均分 · 共 {{ reviewCount }} 条评价
          </p>
          <p class="public-review-summary-hint">
            只有已完成的订单才能评价；每笔订单的买卖双方各可评价对方一次。
            评分只影响演示信用分，不代表真实信誉。
          </p>
        </section>
      </div>

      <section class="card table-card public-reviews-card">
        <div class="card-heading">
          <div>
            <h2>交易评价</h2>
            <p>这里展示其他同学在已完成订单中给该用户留下的评价。</p>
          </div>
          <el-button size="small" :loading="reviewLoading" @click="loadReviews">刷新</el-button>
        </div>

        <div v-if="reviewError" class="note-box review-error-note">
          <strong>评价加载失败：</strong>{{ reviewError }}
          <el-button size="small" plain @click="loadReviews">重试</el-button>
        </div>

        <div v-else-if="reviewLoading && !reviews" class="empty-state review-loading">
          正在加载评价...
        </div>

        <div
          v-else-if="!(reviews?.items?.length)"
          class="empty-state review-empty"
        >
          该用户还没有收到交易评价。
        </div>

        <div v-else class="review-list">
          <article
            v-for="review in reviews.items"
            :key="review.id"
            class="review-item"
            :data-review-id="review.id"
          >
            <div class="review-item-head">
              <div class="review-item-reviewer">
                <strong>{{ review.reviewerNickname }}</strong>
                <span class="muted-text"> · 订单 #{{ review.orderId }}</span>
              </div>
              <span class="muted-text">{{ formatDateTime(review.createdAt) }}</span>
            </div>
            <div class="review-item-rating">
              <el-rate :model-value="review.rating" disabled />
              <span class="review-rating-text">{{ review.rating }} / 5 星</span>
            </div>
            <p class="review-content">
              {{ review.content || '该同学没有填写文字评价。' }}
            </p>
          </article>
        </div>

        <div v-if="reviewCount > 0" class="table-pagination review-pagination">
          <el-pagination
            v-model:current-page="page"
            v-model:page-size="size"
            :page-sizes="[5, 10, 20]"
            :total="reviewCount"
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
