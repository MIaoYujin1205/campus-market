<script setup>
import { computed } from 'vue'

import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const primaryTarget = computed(() => (auth.isLoggedIn ? '/profile' : '/login'))
const primaryLabel = computed(() => (auth.isLoggedIn ? '进入个人中心' : '使用演示账号登录'))

const features = [
  {
    glyph: '权',
    title: '账户与权限',
    text: 'Session 登录态、HttpOnly Cookie、CSRF 双提交、BCrypt 密码哈希，以及普通用户与管理员的权限边界。',
  },
  {
    glyph: '认',
    title: '模拟校园认证',
    text: '学号 + 邮箱验证码流程。学号只保存 HMAC 哈希与掩码；验证码有有效期、尝试次数与重发限制。',
  },
  {
    glyph: '私',
    title: '隐私与联系方式',
    text: '公开主页不返回邮箱、学号和联系方式；联系方式仅本人可见，后续订单场景才会向交易对方开放。',
  },
  {
    glyph: '管',
    title: '管理后台起点',
    text: '管理员可搜索用户、封禁 / 解封普通用户，并写入审计日志；被封禁用户的旧 Session 会立即失效。',
  },
]

const demoAccounts = [
  {
    label: '管理员',
    email: 'admin@demo.edu.cn',
    password: 'Admin@123456',
    hint: '进入用户管理，搜索、封禁 / 解封并检查审计日志。',
  },
  {
    label: '已认证同学',
    email: 'alice@demo.edu.cn',
    password: 'Alice@123456',
    hint: '查看个人资料、联系方式与公开主页预览。',
  },
  {
    label: '未认证同学',
    email: 'bob@demo.edu.cn',
    password: 'Bob@123456',
    hint: '发送并验证演示验证码，完成模拟校园认证。',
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
    done: false,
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
        <span class="eyebrow">阶段一已可运行 · 模拟积分 / 不接真实支付</span>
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
        <h2>阶段一已实现</h2>
        <p>
          先完成账号、认证、权限与隐私这条主线；商品、积分与订单在后续阶段逐步加入。
        </p>
      </div>
      <div class="tag-row">
        <el-tag type="success" effect="plain">后端测试通过</el-tag>
        <el-tag type="info" effect="plain">前端阶段一页面</el-tag>
      </div>
    </div>

    <section class="feature-grid" aria-label="阶段一功能">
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
            <p>阶段一已完成，接下来按计划推进商品、积分、订单和管理后台。</p>
          </div>
          <el-tag type="success" effect="plain">1 / 5</el-tag>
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
              <p>建议按顺序走一遍，覆盖认证、隐私和管理边界。</p>
            </div>
          </div>

          <div class="verify-steps">
            <div class="verify-step">
              <span class="verify-step-number">1</span>
              <span>
                用 <strong>alice@demo.edu.cn</strong> 登录，查看个人中心与公开主页预览；
                确认公开主页不显示邮箱、学号和联系方式。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">2</span>
              <span>
                退出后用 <strong>bob@demo.edu.cn</strong> 登录，进入校园认证，
                发送并填入演示验证码，完成学号认证。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">3</span>
              <span>
                用 <strong>admin@demo.edu.cn</strong> 登录，搜索并封禁 / 解封普通用户；
                验证管理员账号与自己不能被修改。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">4</span>
              <span>
                注册一个新的同学账号并登录，确认初始信用分为 100、校园认证状态为未认证。
              </span>
            </div>
          </div>
        </div>

        <div class="note-box">
          <strong>当前阶段边界：</strong>
          商品、积分、订单、评价和举报尚未开放。阶段一重点验证：
          业务错误返回明确 HTTP 状态码、写接口需要 CSRF、越权访问被拒绝、
          学号只保留哈希、封禁用户旧会话立即失效。
        </div>
      </section>
    </div>
  </div>
</template>
