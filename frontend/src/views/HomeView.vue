<script setup>
import { computed } from 'vue'

import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const primaryTarget = computed(() => (auth.isLoggedIn ? '/items' : '/login'))
const primaryLabel = computed(() => (auth.isLoggedIn ? '进入商品广场' : '使用演示账号登录'))

const features = [
  {
    glyph: '商',
    title: '发布与图片上传',
    text: '分类、1–5 张 JPG / PNG 图片（单张 ≤ 5MB）、积分定价与地点；发布后进入待审核，编辑后重新进入审核。',
  },
  {
    glyph: '审',
    title: '审核与状态流转',
    text: '待审核 → 在售 / 驳回；在售可下架，驳回或下架后可重新提交；管理员不能审核自己发布的商品，审核写入审计日志。',
  },
  {
    glyph: '搜',
    title: '搜索与详情',
    text: '关键词、分类、积分区间与排序分页；公开详情只展示在售商品和卖家公开资料，不露出邮箱、学号与联系方式。',
  },
  {
    glyph: '权',
    title: '权限与图片边界',
    text: '上传按文件头识别类型并限制频率；只有卖家本人能编辑、下架、重新提交和软删除，被封禁卖家的商品自动隐藏。',
  },
]

const demoAccounts = [
  {
    label: '管理员',
    email: 'admin@demo.edu.cn',
    password: 'Admin@123456',
    hint: '审核 / 驳回商品，管理用户，查看审核与封禁审计日志。',
  },
  {
    label: '已认证同学',
    email: 'alice@demo.edu.cn',
    password: 'Alice@123456',
    hint: '发布商品、上传图片、管理“我的商品”，并查看个人中心。',
  },
  {
    label: '未认证同学',
    email: 'bob@demo.edu.cn',
    password: 'Bob@123456',
    hint: '体验模拟校园认证，再尝试发布自己的第一件商品。',
  },
]

const stages = [
  {
    index: '01',
    title: '账户、登录与模拟校园认证',
    detail: 'Session + CSRF、个人资料、联系方式、学号 + 邮箱验证码、管理员用户管理。',
    done: true,
  },
  {
    index: '02',
    title: '商品发布与审核',
    detail: '图片上传、分类、搜索、详情、上下架、编辑删除与审核。',
    done: true,
  },
  {
    index: '03',
    title: '积分账本与模拟充提',
    detail: '可用 / 冻结 / 托管账户、双分录流水、模拟充值提现与后台审核。',
    done: false,
  },
  {
    index: '04',
    title: '订单、托管与退款',
    detail: '下单冻结积分、支付、交付、确认收货、取消、退款与评价举报。',
    done: false,
  },
  {
    index: '05',
    title: '后台、文档与部署',
    detail: '举报处理、通知、CI、README、部署说明与演示脚本。',
    done: false,
  },
]
</script>

<template>
  <div class="home-page">
    <section class="hero">
      <div class="hero-content">
        <span class="eyebrow">阶段二已可运行 · 商品发布 / 模拟积分 / 不接真实支付</span>
        <h1>
          把校园二手交易，<br />
          <span>做成一份讲得清楚的求职作品。</span>
        </h1>
        <p class="hero-description">
          面向高校学生的二手交易平台：积分作为模拟交易媒介，规划包含商品、订单、
          托管结算、评价举报和管理后台。这是个人求职作品集项目，
          优先展示后端设计、权限安全与可验证的工程流程。
        </p>
        <div class="hero-actions">
          <router-link class="hero-cta hero-cta-primary" :to="primaryTarget">
            {{ primaryLabel }}
          </router-link>
          <router-link
            v-if="!auth.isLoggedIn"
            class="hero-cta"
            to="/register"
          >
            注册新账号
          </router-link>
          <a v-else class="hero-cta" href="#demo-accounts">查看演示账号</a>
        </div>
        <div class="hero-meta">
          <span>Java 21 · Spring Boot 4.2</span>
          <span>Vue 3 · Element Plus</span>
          <span>0 元演示预算</span>
        </div>
      </div>
    </section>

    <div class="note-box home-disclaimer">
      <strong>重要声明：</strong>
      本项目仅用于学习和求职展示，不接入真实支付通道，不处理真实资金。
      页面和文档中的“积分”均为模拟积分；后续的充值、提现也只做沙箱流程，
      不产生真实扣款或打款，界面会明确标注“演示用途”。
    </div>

    <div class="section-heading">
      <div>
        <h2>阶段二已实现</h2>
        <p>
          账号与商品主线已打通：发布、图片上传、审核、搜索、详情、上下架与软删除；
          积分、订单与评价举报在后续阶段逐步加入。
        </p>
      </div>
      <div class="tag-row">
        <el-tag type="success" effect="plain">后端测试 11 项通过</el-tag>
        <el-tag type="info" effect="plain">前端阶段二页面</el-tag>
      </div>
    </div>

    <section class="feature-grid" aria-label="阶段二功能">
      <article
        v-for="feature in features"
        :key="feature.title"
        class="feature-card"
      >
        <div class="feature-icon">{{ feature.glyph }}</div>
        <h3>{{ feature.title }}</h3>
        <p>{{ feature.text }}</p>
      </article>
    </section>

    <div class="section-heading" id="demo-accounts">
      <div>
        <h2>演示账号</h2>
        <p>
          local profile 启动时自动创建。登录页支持一键填入；账号仅用于本地演示，
          <strong>不要</strong>在生产环境复用这些密码。
        </p>
      </div>
    </div>

    <section class="demo-grid" aria-label="演示账号">
      <article
        v-for="account in demoAccounts"
        :key="account.email"
        class="demo-card"
      >
        <h3>
          <span>{{ account.label }}</span>
          <el-tag size="small" effect="plain">演示</el-tag>
        </h3>
        <p>{{ account.hint }}</p>
        <code class="demo-credential">{{ account.email }}</code>
        <code class="demo-credential">{{ account.password }}</code>
      </article>
    </section>

    <div class="section-heading">
      <div>
        <h2>开发进度与验证路径</h2>
        <p>
          求职作品集不只展示页面，也要能讲清楚边界：哪些做了、哪些还没做、怎么验证。
        </p>
      </div>
    </div>

    <div class="home-grid">
      <section class="card">
        <div class="card-heading">
          <div>
            <h2>开发进度</h2>
            <p>阶段一与阶段二已完成，接下来按计划推进积分、订单、评价举报和部署。</p>
          </div>
          <el-tag type="success" effect="plain">2 / 5</el-tag>
        </div>

        <div class="timeline">
          <div
            v-for="stage in stages"
            :key="stage.index"
            class="timeline-item"
            :class="{ done: stage.done }"
          >
            <div class="timeline-index">{{ stage.index }}</div>
            <div>
              <h3>{{ stage.title }}</h3>
              <p>{{ stage.detail }}</p>
            </div>
          </div>
        </div>
      </section>

      <section class="stack">
        <div class="card">
          <div class="card-heading">
            <div>
              <h2>3 分钟验证路径</h2>
              <p>建议按顺序走一遍，覆盖商品发布、审核、搜索和权限边界。</p>
            </div>
          </div>

          <div class="verify-steps">
            <div class="verify-step">
              <span class="verify-step-number">1</span>
              <span>
                用 <strong>alice@demo.edu.cn</strong> 登录，进入“发布商品”，
                上传 1–5 张图片并提交，商品进入“待审核”。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">2</span>
              <span>
                用 <strong>admin@demo.edu.cn</strong> 登录，进入“管理后台 → 商品审核”：
                通过一件商品，再驳回一件并填写原因。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">3</span>
              <span>
                打开“商品广场”，用关键词、分类和积分区间筛选；
                确认公开详情只展示在售商品和卖家公开资料。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">4</span>
              <span>
                回到 alice 的“我的商品”，查看已下架 / 驳回商品并重新提交；
                同时确认管理员不能审核自己发布的商品。
              </span>
            </div>
          </div>
        </div>

        <div class="note-box">
          <strong>当前阶段边界：</strong>
          积分、订单、评价和举报尚未开放。阶段二重点验证：
          商品状态流转、上传校验与频率限制、卖家权限、审核审计、
          以及公开接口不泄露联系方式；阶段一的 Session / CSRF / 学号哈希保护继续有效。
        </div>
      </section>
    </div>
  </div>
</template>
