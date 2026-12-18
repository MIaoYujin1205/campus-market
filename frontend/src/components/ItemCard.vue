<script setup>
import { computed } from 'vue'

import { itemConditionLabel, itemConditionType } from '@/utils/labels'

const props = defineProps({
  item: {
    type: Object,
    required: true,
  },
})

const itemRoute = computed(() => ({
  name: 'item-detail',
  params: { id: props.item.id },
}))

const sellerInitial = computed(() => {
  const source = props.item.sellerNickname || '?'
  return Array.from(source.trim())[0]?.toUpperCase() ?? '?'
})
</script>

<template>
  <article class="item-card">
    <router-link
      class="item-card-cover-link"
      :to="itemRoute"
      :aria-label="`查看商品：${item.title}`"
    >
      <img
        v-if="item.coverUrl"
        class="item-card-cover"
        :src="item.coverUrl"
        :alt="item.title"
        loading="lazy"
      />
      <div v-else class="item-card-cover item-cover-placeholder">
        暂无图片
      </div>
    </router-link>

    <div class="item-card-body">
      <div class="item-card-top">
        <span class="item-card-category">{{ item.categoryName || '未分类' }}</span>
        <el-tag
          :type="itemConditionType(item.condition)"
          size="small"
          effect="plain"
        >
          {{ itemConditionLabel(item.condition) }}
        </el-tag>
      </div>

      <router-link class="item-card-title-link" :to="itemRoute">
        <h3 class="item-card-title">{{ item.title }}</h3>
      </router-link>

      <div class="item-card-meta">
        <div class="item-card-seller">
          <span class="item-card-seller-avatar">{{ sellerInitial }}</span>
          <span class="item-card-seller-name">{{ item.sellerNickname || '未命名同学' }}</span>
        </div>
        <span class="item-card-price">
          {{ item.pricePoints }}<small> 积分</small>
        </span>
      </div>

      <div class="item-card-trust">
        <el-tag
          v-if="item.sellerCampusStatus === 'VERIFIED'"
          type="success"
          size="small"
          effect="plain"
        >
          已认证
        </el-tag>
        <span v-else class="muted-text">未认证</span>
        <span class="muted-text">信用分 {{ item.sellerCreditScore ?? 100 }}</span>
      </div>
    </div>
  </article>
</template>
