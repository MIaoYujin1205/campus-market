<script setup>
import { computed } from 'vue'

import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const primaryTarget = computed(() => (auth.isLoggedIn ? '/points' : '/login'))
const primaryLabel = computed(() => (auth.isLoggedIn ? '进入积分账户' : '使用演示账号登录'))

const features = [
  {
    glyph: '账',
    title: '复式积分账本',
    text: '可用、冻结、托管与发行账户分开记账；每笔交易至少两条分录，金额之和为 0，账户余额与流水可相互验证。',
  },
  {
    glyph: '充',
    title: '模拟充值 + 审核',
    text: '提交模拟充值申请不会立即到账；管理员通过后才发放模拟积分，驳回会保留原因，全程不产生真实扣款。',
  },
  {
    glyph: '提',
    title: '模拟提现：冻结与解冻',
    text: '只有演示销售所得可申请提现；申请时先冻结积分，管理员通过记为模拟提现完成，驳回则解冻回可用余额。',
  },
  {
    glyph: '防',
    title: '防套现与可追溯',
    text: '充值积分不可提现、禁止用户间直接转账；申请编号可幂等重放，管理员不能审核自己的申请，审核动作写入审计日志。',
  },
]

const demoAccounts = [
  {
    label: '管理员',
    email: 'admin@demo.edu.cn',
    password: 'Admin@123456',
    hint: '审核模拟充值与提现申请，管理用户与商品，查看审核与封禁审计日志。',
  },
  {
    label: '已认证同学',
    email: 'alice@demo.edu.cn',
    password: 'Alice@123456',
    hint: '查看演示预置的 200 模拟销售所得，提交充值 / 提现申请，观察冻结、解冻与流水。',
  },
  {
    label: '未认证同学',
    email: 'bob@demo.edu.cn',
    password: 'Bob@123456',
    hint: '体验模拟校园认证，了解充值积分不可提现、用户间不能转账等规则。',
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
    done: true,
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
        <span class="eyebrow">阶段三已可运行 · 积分账本 / 模拟充值提现 / 不接真实支付</span>
        <h1>
          把校园二手交易，<br />
          <span>做成一份讲得清楚的求职作品。</span>
        </h1>
        <p class="hero-description">
          面向高校学生的二手交易平台：积分作为模拟交易媒介，规划包含商品、积分账本、
          订单、托管结算、评价举报和管理后台。这是个人求职作品集项目，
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
      页面和文档中的“积分”均为模拟积分；当前的充值、提现也只做模拟流程，
      不产生真实扣款或打款，界面会明确标注“演示用途”。
    </div>

    <div class="section-heading">
      <div>
        <h2>阶段三已实现</h2>
        <p>
          账户、商品与积分主线已打通：发布审核、搜索详情、复式积分账本、模拟充值与提现审核；
          订单、评价举报在后续阶段逐步加入。
        </p>
      </div>
      <div class="tag-row">
        <el-tag type="success" effect="plain">后端测试 16 项通过</el-tag>
        <el-tag type="info" effect="plain">前端阶段三页面</el-tag>
      </div>
    </div>

    <section class="feature-grid" aria-label="阶段三功能">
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
            <p>阶段一至阶段三已完成，接下来按计划推进订单、评价举报和部署。</p>
          </div>
          <el-tag type="success" effect="plain">3 / 5</el-tag>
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
              <p>建议按顺序走一遍，覆盖模拟充值审核、提现冻结 / 驳回解冻与积分边界。</p>
            </div>
          </div>

          <div class="verify-steps">
            <div class="verify-step">
              <span class="verify-step-number">1</span>
              <span>
                用 <strong>alice@demo.edu.cn</strong> 登录，进入“积分账户”：演示预置了
                200 模拟销售所得与 200 可提现额度；提交一笔 100 积分的模拟充值申请，
                此时不会立即到账。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">2</span>
              <span>
                用 <strong>admin@demo.edu.cn</strong> 登录，进入“管理后台 → 积分审核”：
                通过该笔充值，再驳回另一笔并填写原因；管理员不能审核自己的申请。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">3</span>
              <span>
                回到 alice 的积分账户，确认充值到账后可提现额度仍然是 200
                （充值积分不可提现）；提交 50 积分模拟提现申请，观察可用积分减少、冻结积分增加。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">4</span>
              <span>
                在 admin 的积分审核中先驳回该提现申请，确认冻结积分退回可用余额；
                再重新申请并通过，确认记为模拟提现完成，并检查积分流水与每笔分录。
              </span>
            </div>
          </div>
        </div>

        <div class="note-box">
          <strong>当前阶段边界：</strong>
          订单、评价和举报尚未开放，阶段四才接订单支付与托管结算。阶段三重点验证：
          模拟充值审核、提现冻结 / 驳回解冻 / 通过、充值积分不可提现、
          申请幂等与审核审计；阶段一 Session / CSRF / 学号哈希与阶段二商品审核边界继续有效。
        </div>
      </section>
    </div>
  </div>
</template>
