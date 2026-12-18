<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { itemConditionLabel } from '@/utils/labels'

const MAX_IMAGES = 5
const MAX_FILE_SIZE = 5 * 1024 * 1024

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const fileInputRef = ref()

const loading = ref(true)
const loadError = ref('')
const submitting = ref(false)
const uploading = ref(false)
const categories = ref([])
const images = ref([])
const rejectReason = ref('')

const isEdit = computed(() => route.name === 'item-edit')
const pageTitle = computed(() => (isEdit.value ? '编辑商品' : '发布商品'))
const pageDescription = computed(() =>
  isEdit.value
    ? '修改商品信息并重新提交审核。保存后商品会回到“待审核”，管理员通过后才会重新上架。'
    : '填写商品信息并上传图片。提交后进入“待审核”，管理员审核通过后才会出现在商品广场。',
)
const submitLabel = computed(() =>
  isEdit.value ? '保存并重新提交审核' : '提交审核',
)

const conditionOptions = ['BRAND_NEW', 'LIKE_NEW', 'GOOD', 'FAIR'].map(
  (value) => ({ value, label: itemConditionLabel(value) }),
)

const form = reactive({
  title: '',
  description: '',
  categoryId: null,
  pricePoints: null,
  condition: '',
  campusLocation: '',
})

const formRules = {
  title: [
    { required: true, message: '请输入商品标题', trigger: 'blur' },
    { max: 80, message: '商品标题不能超过 80 个字符', trigger: 'blur' },
  ],
  description: [
    { required: true, message: '请输入商品描述', trigger: 'blur' },
    { max: 2000, message: '商品描述不能超过 2000 个字符', trigger: 'blur' },
  ],
  categoryId: [
    { required: true, message: '请选择商品分类', trigger: 'change' },
  ],
  pricePoints: [
    { required: true, message: '请输入积分价格', trigger: 'change' },
    {
      type: 'number',
      min: 1,
      max: 1000000,
      message: '积分价格需在 1–1000000 之间',
      trigger: 'change',
    },
  ],
  condition: [
    { required: true, message: '请选择商品成色', trigger: 'change' },
  ],
  campusLocation: [
    { max: 80, message: '交易地点不能超过 80 个字符', trigger: 'blur' },
  ],
}

function clean(value) {
  return (value ?? '').trim()
}

function resetForm() {
  form.title = ''
  form.description = ''
  form.categoryId = null
  form.pricePoints = null
  form.condition = ''
  form.campusLocation = ''
  images.value = []
  rejectReason.value = ''
}

function isAllowedImage(file) {
  if (file.type) {
    return ['image/jpeg', 'image/png'].includes(file.type)
  }
  return /\.(jpe?g|png)$/i.test(file.name || '')
}

function handleUnauthorized(error) {
  if (error.status !== 401) {
    return false
  }
  auth.setUser(null)
  ElMessage.warning('登录状态已失效，请重新登录')
  router.replace({ name: 'login', query: { redirect: route.fullPath } })
  return true
}

async function loadData() {
  loading.value = true
  loadError.value = ''
  resetForm()

  try {
    const [categoryData, detail] = await Promise.all([
      http.get('/categories'),
      isEdit.value ? http.get(`/items/${route.params.id}`) : Promise.resolve(null),
    ])
    categories.value = Array.isArray(categoryData) ? categoryData : []

    if (detail) {
      // 编辑页只允许卖家本人打开；管理员也不能替卖家修改商品。
      if (!auth.user || detail.seller?.id !== auth.user.id) {
        loadError.value = '无权编辑该商品，只能编辑自己发布的商品。'
        return
      }
      if (detail.status === 'DELETED') {
        loadError.value = '该商品已删除，无法编辑。'
        return
      }

      form.title = detail.title ?? ''
      form.description = detail.description ?? ''
      form.categoryId = detail.categoryId ?? null
      form.pricePoints = detail.pricePoints ?? null
      form.condition = detail.condition ?? ''
      form.campusLocation = detail.campusLocation ?? ''
      images.value = (detail.images ?? []).map((image) => ({
        fileId: image.fileId,
        url: image.url,
      }))
      rejectReason.value = detail.rejectReason || ''
    }

    await nextTick()
    formRef.value?.clearValidate()
  } catch (error) {
    loadError.value =
      error.status === 404
        ? '商品不存在或尚未公开，无法编辑。'
        : error.message || '商品信息加载失败，请稍后再试'
  } finally {
    loading.value = false
  }
}

function chooseFiles() {
  if (uploading.value || images.value.length >= MAX_IMAGES) {
    return
  }
  fileInputRef.value?.click()
}

async function handleFileChange(event) {
  const selected = Array.from(event.target.files ?? [])
  // 允许第二次选择同一个文件。
  event.target.value = ''
  if (!selected.length || uploading.value) {
    return
  }

  const remaining = MAX_IMAGES - images.value.length
  if (remaining <= 0) {
    ElMessage.warning(`最多上传 ${MAX_IMAGES} 张图片`)
    return
  }

  if (selected.length > remaining) {
    ElMessage.warning(`最多上传 ${MAX_IMAGES} 张图片，已忽略多余文件`)
  }

  const accepted = []
  for (const file of selected.slice(0, remaining)) {
    if (!isAllowedImage(file)) {
      ElMessage.warning(`只能上传 JPG 或 PNG 图片：${file.name}`)
      continue
    }
    if (file.size > MAX_FILE_SIZE) {
      ElMessage.warning(`单张图片不能超过 5MB：${file.name}`)
      continue
    }
    accepted.push(file)
  }

  if (!accepted.length) {
    return
  }

  uploading.value = true
  try {
    await fetchCsrf()
    for (const file of accepted) {
      if (images.value.length >= MAX_IMAGES) {
        break
      }
      const formData = new FormData()
      formData.append('file', file)
      try {
        // 不手动设置 Content-Type，交给浏览器生成 multipart boundary。
        const uploaded = await http.post('/files/images', formData, {
          timeout: 60_000,
        })
        images.value.push({
          fileId: uploaded.id,
          url: uploaded.url,
          originalName: uploaded.originalName,
        })
      } catch (error) {
        if (handleUnauthorized(error)) {
          return
        }
        ElMessage.error(`${file.name} 上传失败：${error.message || '请稍后再试'}`)
      }
    }
  } catch (error) {
    if (!handleUnauthorized(error)) {
      ElMessage.error(error.message || '图片上传失败，请稍后再试')
    }
  } finally {
    uploading.value = false
  }
}

function removeImage(index) {
  images.value.splice(index, 1)
}

function setCover(index) {
  if (index <= 0 || index >= images.value.length) {
    return
  }
  const [picked] = images.value.splice(index, 1)
  images.value.unshift(picked)
}

function goBack() {
  if (isEdit.value && route.params.id) {
    router.push({ name: 'item-detail', params: { id: route.params.id } })
  } else {
    router.push('/items')
  }
}

async function submitForm() {
  if (!formRef.value || submitting.value || uploading.value) {
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  if (!images.value.length) {
    ElMessage.warning('请至少上传 1 张商品图片')
    return
  }
  if (images.value.length > MAX_IMAGES) {
    ElMessage.warning(`最多上传 ${MAX_IMAGES} 张图片`)
    return
  }

  const payload = {
    title: clean(form.title),
    description: clean(form.description),
    categoryId: form.categoryId,
    pricePoints: form.pricePoints,
    condition: form.condition,
    campusLocation: clean(form.campusLocation),
    imageIds: images.value.map((image) => image.fileId),
  }

  submitting.value = true
  try {
    await fetchCsrf()
    const saved = isEdit.value
      ? await http.put(`/items/${route.params.id}`, payload)
      : await http.post('/items', payload)
    ElMessage.success(
      isEdit.value ? '商品已保存并重新提交审核' : '商品已提交审核',
    )
    await router.push({ name: 'item-detail', params: { id: saved.id } })
  } catch (error) {
    if (!handleUnauthorized(error)) {
      ElMessage.error(error.message || '保存失败，请稍后再试')
    }
  } finally {
    submitting.value = false
  }
}

watch(
  () => route.fullPath,
  () => {
    if (route.name === 'item-new' || route.name === 'item-edit') {
      loadData()
    }
  },
  { immediate: true },
)
</script>

<template>
  <div class="item-edit-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>{{ pageTitle }}</h1>
        <p>{{ pageDescription }}</p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button @click="goBack">返回</el-button>
      </div>
    </div>

    <div v-if="loading" class="card item-empty-card">
      <div class="empty-state">正在加载商品信息...</div>
    </div>

    <div v-else-if="loadError" class="card item-empty-card">
      <div class="empty-state">{{ loadError }}</div>
      <div class="inline-actions item-empty-actions">
        <el-button type="primary" @click="loadData">重试</el-button>
        <el-button @click="router.push('/items')">返回商品广场</el-button>
      </div>
    </div>

    <div v-else class="item-edit-grid">
      <section class="card item-form-card">
        <div class="card-heading">
          <div>
            <h2>{{ isEdit ? '修改商品信息' : '填写商品信息' }}</h2>
            <p>带 * 的字段为必填项；第一张图片会作为商品封面。</p>
          </div>
        </div>

        <div v-if="isEdit && rejectReason" class="item-reject-note">
          <strong>上次审核被驳回：</strong>{{ rejectReason }}
        </div>

        <el-form
          ref="formRef"
          :model="form"
          :rules="formRules"
          label-position="top"
          class="auth-form item-form"
        >
          <div class="form-grid">
            <el-form-item label="商品标题" prop="title" class="form-grid-full">
              <el-input
                v-model="form.title"
                maxlength="80"
                show-word-limit
                placeholder="例如：九成新机械键盘"
              />
            </el-form-item>

            <el-form-item label="商品分类" prop="categoryId">
              <el-select
                v-model="form.categoryId"
                placeholder="请选择分类"
                style="width: 100%"
              >
                <el-option
                  v-for="category in categories"
                  :key="category.id"
                  :label="category.name"
                  :value="category.id"
                />
              </el-select>
            </el-form-item>

            <el-form-item label="积分价格" prop="pricePoints">
              <el-input-number
                v-model="form.pricePoints"
                :min="1"
                :max="1000000"
                :step="1"
                :precision="0"
                :controls="false"
                placeholder="1–1000000 的整数"
                style="width: 100%"
              />
            </el-form-item>

            <el-form-item label="商品成色" prop="condition">
              <el-select
                v-model="form.condition"
                placeholder="请选择成色"
                style="width: 100%"
              >
                <el-option
                  v-for="option in conditionOptions"
                  :key="option.value"
                  :label="option.label"
                  :value="option.value"
                />
              </el-select>
            </el-form-item>

            <el-form-item label="交易地点（选填）" prop="campusLocation">
              <el-input
                v-model="form.campusLocation"
                maxlength="80"
                placeholder="例如：东区宿舍门口"
              />
            </el-form-item>

            <el-form-item label="商品描述" prop="description" class="form-grid-full">
              <el-input
                v-model="form.description"
                type="textarea"
                :rows="7"
                maxlength="2000"
                show-word-limit
                placeholder="介绍商品的使用情况、配件、瑕疵和交易方式等"
              />
            </el-form-item>

            <div class="item-image-field">
              <div class="item-image-label">
                商品图片
                <span>1–5 张，JPG / PNG，单张不超过 5MB</span>
              </div>

              <div class="image-uploader">
                <div class="image-upload-controls">
                  <el-button
                    type="primary"
                    plain
                    :loading="uploading"
                    :disabled="uploading || images.length >= MAX_IMAGES"
                    @click="chooseFiles"
                  >
                    {{ uploading ? '正在上传...' : '上传图片' }}
                  </el-button>
                  <p class="image-upload-hint">
                    第一张图片作为封面，可用“设为封面”调整顺序。
                  </p>
                </div>

                <input
                  ref="fileInputRef"
                  class="image-file-input"
                  type="file"
                  accept="image/jpeg,image/png"
                  multiple
                  aria-label="选择商品图片"
                  @change="handleFileChange"
                />

                <div v-if="images.length" class="image-thumb-grid">
                  <div
                    v-for="(image, index) in images"
                    :key="image.fileId"
                    class="image-thumb-card"
                  >
                    <img
                      class="image-thumb-img"
                      :src="image.url"
                      :alt="`${form.title || '商品'} 图片 ${index + 1}`"
                    />
                    <span v-if="index === 0" class="image-thumb-cover">封面</span>
                    <div class="image-thumb-actions">
                      <el-button
                        v-if="index > 0"
                        text
                        size="small"
                        :disabled="uploading || submitting"
                        @click="setCover(index)"
                      >
                        设为封面
                      </el-button>
                      <el-button
                        text
                        size="small"
                        type="danger"
                        :disabled="uploading || submitting"
                        @click="removeImage(index)"
                      >
                        移除
                      </el-button>
                    </div>
                  </div>
                </div>
                <p v-else class="image-upload-empty">
                  还没有商品图片，点击上方按钮上传。
                </p>
              </div>
            </div>
          </div>

          <div class="form-actions">
            <el-button :disabled="submitting || uploading" @click="goBack">
              取消
            </el-button>
            <el-button
              type="primary"
              :loading="submitting"
              :disabled="uploading"
              @click="submitForm"
            >
              {{ submitLabel }}
            </el-button>
          </div>
        </el-form>
      </section>

      <aside class="stack item-edit-aside">
        <div class="card">
          <div class="card-heading">
            <div>
              <h2>发布流程</h2>
              <p>商品需要管理员审核后才会出现在商品广场。</p>
            </div>
          </div>
          <ol class="item-edit-steps">
            <li>提交后商品进入“待审核”，公开页面暂不展示。</li>
            <li>管理员审核通过后上架；驳回时会给出原因。</li>
            <li>编辑已上架或已下架的商品，保存后也会重新进入“待审核”。</li>
            <li>只能使用自己上传的图片；第一张图片作为封面。</li>
          </ol>
        </div>

        <div class="note-box">
          <strong>演示声明：</strong>
          商品价格单位为模拟积分，不涉及真实资金；积分与订单将在后续阶段接入。
        </div>
      </aside>
    </div>
  </div>
</template>
