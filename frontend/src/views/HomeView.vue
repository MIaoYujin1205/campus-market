<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import http from '@/api/http'
import ItemCard from '@/components/ItemCard.vue'
import CategoryIcon from '@/components/CategoryIcon.vue'

const router = useRouter()
const keyword = ref('')
const categories = ref([])
const items = ref([])
const loading = ref(true)
const itemError = ref(false)
const guide = ref(null)
const dialog = ref(null)

const topics = [
  { image: 'headphones', title: '耳机与音响', tip: '拍清耳罩和接口，写明续航、连接方式，以及左右声道是否正常。' },
  { image: 'books', title: '书籍与教材', tip: '拍下封面和版权页，标明版次、适用课程和笔记多少。请遮住姓名与学号。' },
  { image: 'camera', title: '相机与镜头', tip: '说明镜头、快门和电池的使用情况。附上机身细节照，注明是否包含充电器和存储卡。' },
  { image: 'lamp', title: '宿舍小物', tip: '量好尺寸，说明使用时长和收纳方式。电器记得注明功率与插头类型。' },
]

function search() {
  const value = keyword.value.trim()
  router.push({ path: '/items', query: value ? { keyword: value } : {} })
}

async function loadItems() {
  loading.value = true
  itemError.value = false
  try {
    const data = await http.get('/items', { params: { page: 1, size: 8, sort: 'latest' } })
    items.value = data.items
  } catch {
    itemError.value = true
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  http.get('/categories').then(data => { categories.value = data }).catch(() => {
    // 分类暂时不可用时，仍然可以通过搜索或全部商品进入广场。
    categories.value = []
  })
  loadItems()
})

function showGuide(topic) {
  guide.value = topic
  dialog.value.showModal()
}
</script>

<template>
  <div class="market-home">
    <section class="campus-hero">
      <img class="campus-art" src="/campus.svg" alt="" fetchpriority="high" />
      <div class="campus-copy">
        <h1>校园闲置，<span>好物新生</span></h1>
        <p>淘一件心仪好物，给闲置找个新主人。</p>
        <form role="search" class="market-search" @submit.prevent="search">
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <circle cx="10" cy="10" r="7"/><path stroke-linecap="round" d="M15 15l6 6"/>
          </svg>
          <input v-model="keyword" type="search" aria-label="搜索闲置商品" placeholder="搜索教材、耳机、自行车…" maxlength="80" />
          <button>搜索</button>
        </form>
        <div class="search-ideas">
          <span>试试搜</span>
          <router-link v-for="word in ['耳机', '台灯', '高等数学', '自行车']" :key="word"
            :to="{ path: '/items', query: { keyword: word } }">{{ word }}</router-link>
        </div>
      </div>
    </section>

    <nav v-if="categories.length" class="category-strip" aria-label="商品分类">
      <router-link v-for="category in categories" :key="category.id"
        :to="{ path: '/items', query: { categoryId: category.id } }">
        <CategoryIcon :name="category.name" />
        {{ category.name }}
      </router-link>
      <router-link to="/items"><CategoryIcon name="全部分类" />全部分类</router-link>
    </nav>

    <section class="market-feed">
      <div class="feed-heading">
        <h2>{{ !loading && !itemError && !items.length ? '发布灵感' : '新鲜上架' }}</h2>
        <router-link to="/items">逛商品广场 <span aria-hidden="true">→</span></router-link>
      </div>
      <p v-if="loading" role="status" class="market-state">正在加载好物…</p>
      <p v-else-if="itemError" role="alert" class="market-state">
        商品暂时加载失败，<button @click="loadItems">重新加载</button>
      </p>
      <div v-else-if="items.length" class="item-grid">
        <ItemCard v-for="item in items" :key="item.id" :item="item" />
      </div>
      <template v-else>
        <div class="guide-grid">
          <button v-for="topic in topics" :key="topic.image" class="guide-tile" @click="showGuide(topic)">
            <img :src="'/guides/' + topic.image + '.webp'" alt="" width="760" height="570" loading="lazy" />
            <span>{{ topic.title }}<small>发布技巧 ↗</small></span>
          </button>
        </div>
        <p class="market-state">
          还没有在售商品，<router-link to="/items/new">来发布第一件闲置吧 →</router-link>
        </p>
      </template>
    </section>

    <section class="market-info" aria-label="交易说明">
      <div><b>01</b><div><strong>发布闲置</strong><p>上传物品照片，写明成色和瑕疵，审核后上架。</p></div></div>
      <div><b>02</b><div><strong>积分托管</strong><p>仅使用模拟积分。买家确认收货后，积分结算给卖家。</p></div></div>
      <div><b>03</b><div><strong>保护隐私</strong><p>公开体验环境，请使用虚构资料，不要上传个人证件。</p></div></div>
    </section>
    <dialog ref="dialog" aria-labelledby="guide-title" class="guide-dialog" @click.self="dialog.close()">
      <div v-if="guide">
        <button class="guide-dismiss" aria-label="关闭" @click="dialog.close()">×</button>
        <h2 id="guide-title">{{ guide.title }}怎么发布？</h2>
        <p>{{ guide.tip }}</p>
        <p>只上传有权使用的图片，避免出现个人信息。商品使用模拟积分标价。</p>
        <router-link class="publish-link" to="/items/new">去发布</router-link>
      </div>
    </dialog>
  </div>
</template>
<style scoped src="../styles/home.css"></style>
