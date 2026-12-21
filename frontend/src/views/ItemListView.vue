<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import ItemCard from '@/components/ItemCard.vue'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const sortOptions = [
  { value: 'latest', label: '最新发布' },
  { value: 'price_asc', label: '积分从低到高' },
  { value: 'price_desc', label: '积分从高到低' },
]
const pageSizes = [12, 24, 48]

const categories = ref([])
const items = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(12)
const loading = ref(false)
const listError = ref('')
let requestId = 0

const filters = reactive({
  keyword: '',
  categoryId: null,
  minPoints: null,
  maxPoints: null,
  sort: 'latest',
})

const applied = reactive({
  keyword: '',
  categoryId: null,
  minPoints: null,
  maxPoints: null,
  sort: 'latest',
})

const hasFilters = computed(
  () =>
    Boolean(applied.keyword) ||
    applied.categoryId !== null ||
    applied.minPoints !== null ||
    applied.maxPoints !== null,
)

function normalizePoints(value) {
  if (value === null || value === undefined || value === '') {
    return null
  }
  const number = Number(value)
  if (!Number.isFinite(number) || number <= 0) {
    return null
  }
  return Math.trunc(number)
}

async function loadCategories() {
  try {
    const data = await http.get('/categories')
    categories.value = Array.isArray(data) ? data : []
  } catch (error) {
    categories.value = []
    ElMessage.warning(error.message || '分类加载失败，稍后请刷新重试')
  }
}

async function loadItems() {
  const current = ++requestId
  loading.value = true
  listError.value = ''
  try {
    const data = await http.get('/items', {
      params: {
        keyword: applied.keyword || undefined,
        categoryId: applied.categoryId ?? undefined,
        minPoints: applied.minPoints ?? undefined,
        maxPoints: applied.maxPoints ?? undefined,
        sort: applied.sort,
        page: page.value,
        size: pageSize.value,
      },
    })
    if (current !== requestId) return
    items.value = data?.items ?? []
    total.value = Number(data?.total ?? 0)

    // 若当前页因删除/下架而变空，自动回到最后一个有效页。
    if (!items.value.length && total.value > 0 && page.value > 1) {
      page.value = Math.max(1, Math.ceil(total.value / pageSize.value))
      await loadItems()
    }
  } catch (error) {
    if (current !== requestId) return
    items.value = []
    total.value = 0
    listError.value = error.message || '商品加载失败，请稍后再试'
  } finally {
    if (current === requestId) loading.value = false
  }
}

function handleSearch() {
  const minPoints = normalizePoints(filters.minPoints)
  const maxPoints = normalizePoints(filters.maxPoints)
  if (minPoints !== null && maxPoints !== null && minPoints > maxPoints) {
    ElMessage.warning('最低积分不能高于最高积分')
    return
  }

  const query = {
    keyword: filters.keyword.trim() || undefined,
    categoryId: filters.categoryId || undefined,
    minPoints: minPoints || undefined,
    maxPoints: maxPoints || undefined,
    sort: filters.sort === 'latest' ? undefined : filters.sort,
  }
  if (router.resolve({ query }).fullPath === route.fullPath) {
    page.value = 1
    loadItems()
  } else {
    router.push({ query })
  }
}

function resetFilters() {
  Object.assign(filters, { keyword: '', categoryId: null, minPoints: null, maxPoints: null, sort: 'latest' })
  handleSearch()
}

function handlePageChange(newPage) {
  page.value = newPage
  loadItems()
}

function handleSizeChange(newSize) {
  pageSize.value = newSize
  page.value = 1
  loadItems()
}

onMounted(loadCategories)

// 首页分类与搜索使用可分享的地址，前进、后退时同步筛选条件。
watch(() => route.query, query => {
  const id = Number(query.categoryId)
  const value = {
    keyword: typeof query.keyword === 'string' ? query.keyword.trim().slice(0, 80) : '',
    categoryId: Number.isSafeInteger(id) && id > 0 ? id : null,
    minPoints: normalizePoints(query.minPoints),
    maxPoints: normalizePoints(query.maxPoints),
    sort: sortOptions.some(option => option.value === query.sort) ? query.sort : 'latest',
  }
  Object.assign(filters, value)
  Object.assign(applied, value)
  page.value = 1
  loadItems()
}, { immediate: true })
</script>

<template>
  <div class="item-list-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>商品广场</h1>
        <p>
          按分类、关键词和积分范围寻找好物。商品均以模拟积分标价。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button
          v-if="auth.isLoggedIn"
          plain
          @click="router.push('/my-items')"
        >
          我的商品
        </el-button>
      </div>
    </div>

    <section class="card item-filter-card" aria-label="商品筛选">
      <div class="item-filter-grid">
        <div class="filter-field filter-field-wide">
          <span>关键词</span>
          <el-input
            v-model="filters.keyword"
            clearable
            maxlength="80"
            placeholder="搜索标题或描述"
            aria-label="搜索商品标题或描述"
            @keyup.enter="handleSearch"
          />
        </div>

        <div class="filter-field">
          <span>分类</span>
          <el-select
            v-model="filters.categoryId"
            clearable
            placeholder="全部分类"
            aria-label="按分类筛选"
          >
            <el-option
              v-for="category in categories"
              :key="category.id"
              :label="category.name"
              :value="category.id"
            />
          </el-select>
        </div>

        <div class="filter-field">
          <span>最低积分</span>
          <el-input-number
            v-model="filters.minPoints"
            :min="0"
            :max="1000000"
            :controls="false"
            :precision="0"
            placeholder="不限"
            aria-label="最低积分"
            @keyup.enter="handleSearch"
          />
        </div>

        <div class="filter-field">
          <span>最高积分</span>
          <el-input-number
            v-model="filters.maxPoints"
            :min="0"
            :max="1000000"
            :controls="false"
            :precision="0"
            placeholder="不限"
            aria-label="最高积分"
            @keyup.enter="handleSearch"
          />
        </div>

        <div class="filter-field">
          <span>排序</span>
          <el-select
            v-model="filters.sort"
            aria-label="商品排序"
          >
            <el-option
              v-for="option in sortOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
        </div>

        <div class="item-filter-actions">
          <el-button type="primary" :loading="loading" @click="handleSearch">
            搜索
          </el-button>
          <el-button :disabled="loading" @click="resetFilters">
            重置
          </el-button>
        </div>
      </div>
    </section>

    <div class="item-result-bar">
      <span class="muted-text">
        共 {{ total }} 件在售商品
        <template v-if="applied.keyword"> · 搜索“{{ applied.keyword }}”</template>
      </span>
      <span class="muted-text">所有商品均经过管理员审核后上架</span>
    </div>

    <div v-if="listError" class="card item-empty-card">
      <div class="empty-state">{{ listError }}</div>
      <div class="inline-actions item-empty-actions">
        <el-button type="primary" @click="loadItems">重试</el-button>
      </div>
    </div>

    <div v-else-if="loading && !items.length" class="card item-empty-card">
      <div class="empty-state">正在加载商品...</div>
    </div>

    <div v-else-if="!items.length" class="card item-empty-card">
      <div class="empty-state">
        <template v-if="hasFilters">
          没有找到符合条件的商品，试试换一个关键词或积分区间。
        </template>
        <template v-else>
          暂时还没有上架的商品。
        </template>
      </div>
      <div class="inline-actions item-empty-actions">
        <el-button
          v-if="auth.isLoggedIn"
          type="primary"
          @click="router.push('/items/new')"
        >
          发布闲置
        </el-button>
        <el-button v-else @click="router.push('/items/new')">
          登录后发布商品
        </el-button>
        <el-button v-if="hasFilters" @click="resetFilters">清空筛选</el-button>
      </div>
    </div>

    <section v-else v-loading="loading" class="item-grid" aria-label="商品列表">
      <ItemCard
        v-for="item in items"
        :key="item.id"
        :item="item"
      />
    </section>

    <div v-if="total > 0" class="table-pagination item-pagination">
      <el-pagination
        background
        layout="total, sizes, prev, pager, next"
        :current-page="page"
        :page-size="pageSize"
        :page-sizes="pageSizes"
        :total="total"
        @current-change="handlePageChange"
        @size-change="handleSizeChange"
      />
    </div>
  </div>
</template>
