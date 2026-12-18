<script setup>
import { computed } from 'vue'

import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const primaryTarget = computed(() => (auth.isLoggedIn ? '/orders' : '/login'))
const primaryLabel = computed(() => (auth.isLoggedIn ? '进入我的订单' : '使用演示账号登录'))

const features = [
  {
    glyph: '锁',
    title: '下单锁定',
    text: '买家使用模拟积分下单后，商品进入交易中并锁定 15 分钟；不能重复下单，也不能被编辑或删除，超时未支付自动释放。',
  },
  {
    glyph: '托',
    title: '支付与平台托管',
    text: '支付时扣减买家可用积分并记入平台 ESCROW；订单取消、超时或全额退款时原路退回，不发生真实扣款。',
  },
  {
    glyph: '确',
    title: '交付与确认结算',
    text: '卖家标记交付，买家确认收货后，托管模拟积分结算为卖家的可提现销售所得；交付满 7 天自动确认。',
  },
  {
    glyph: '退',
    title: '退款审核与状态日志',
    text: '买家在支付后或交付后申请退款，卖家或管理员审核；驳回必须填写原因。管理员不能审核自己参与的交易，全程写入日志与审计。',
  },
]

const demoAccounts = [
  {
    label: '管理员',
    email: 'admin@demo.edu.cn',
    password: 'Admin@123456',
    hint: '审核商品、模拟充值与提现，处理订单退款申请，管理用户；可查看审核、封禁与退款审计日志。',
  },
  {
    label: '已认证同学',
    email: 'alice@demo.edu.cn',
    password: 'Alice@123456',
    hint: '发布并卖出商品，体验模拟积分托管、交付、确认收货、退款审核与提现额度；演示预置 200 模拟销售所得。',
  },
  {
    label: '未认证同学',
    email: 'bob@demo.edu.cn',
    password: 'Bob@123456',
    hint: '可先体验模拟校园认证，再通过模拟充值并等待管理员审核，之后作为买家下单、支付和确认收货。',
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
    detail: '下单锁定商品、托管支付、卖家交付、买家确认、取消与退款审核、自动确认。',
    done: true,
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
        <span class="eyebrow">阶段四已可运行 · 订单托管 / 积分支付 / 退款审核 / 不接真实支付</span>
        <h1>
          把校园二手交易，<br />
          <span>做成一份讲得清楚的求职作品。</span>
        </h1>
        <p class="hero-description">
          面向高校学生的二手交易平台：积分作为模拟交易媒介，当前已打通账户、商品与审核、
          积分账本、订单托管和退款；评价举报与部署仍在后续迭代。这是个人求职作品集项目，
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
      页面和文档中的“积分”均为模拟积分；当前的充值、提现、订单支付与退款也只做模拟流程，
      不产生真实扣款或打款，界面会明确标注“演示用途”。
    </div>

    <div class="section-heading">
      <div>
        <h2>阶段四已实现</h2>
        <p>
          商品、积分与订单主线已打通：发布审核、搜索详情、复式积分账本、模拟充提、
          下单锁定、托管支付、交付确认、取消与退款审核；评价举报与通知在后续阶段加入。
        </p>
      </div>
      <div class="tag-row">
        <el-tag type="success" effect="plain">后端测试 21 项通过</el-tag>
        <el-tag type="info" effect="plain">前端阶段四页面</el-tag>
      </div>
    </div>

    <section class="feature-grid" aria-label="阶段四功能">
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
            <p>阶段一至阶段四已完成，接下来按计划推进评价举报、通知、文档与部署。</p>
          </div>
          <el-tag type="success" effect="plain">4 / 5</el-tag>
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
              <p>建议按顺序走一遍，覆盖下单锁定、托管支付、交付确认与退款审核。</p>
            </div>
          </div>

          <div class="verify-steps">
            <div class="verify-step">
              <span class="verify-step-number">1</span>
              <span>
                用 <strong>alice@demo.edu.cn</strong> 发布一件商品并等待管理员通过。
                用新注册买家账号（或 bob）先提交模拟充值，由 admin 通过后，
                在商品广场用模拟积分下单；商品会显示“交易中”，15 分钟内未支付自动取消。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">2</span>
              <span>
                用 <strong>admin@demo.edu.cn</strong> 登录，进入“积分审核”通过买家充值，
                再在“商品审核”中通过 alice 的商品；进入“订单管理”可以查看订单状态日志和退款申请。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">3</span>
              <span>
                买家在“我的订单”支付，确认模拟积分从可用余额转入平台托管；支付后订单页
                显示交易双方联系方式。卖家在“我卖出的”标记已交付，买家确认收货后托管积分结算给卖家。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">4</span>
              <span>
                再走一遍退款流程：买家申请退款、填写原因；卖家或管理员同意后退款退回买家，
                驳回必须填写原因。也可在积分账户查看模拟提现的冻结与解冻，确认流水可追溯。
              </span>
            </div>
          </div>
        </div>

        <div class="note-box">
          <strong>当前阶段边界：</strong>
          订单已用模拟积分与平台托管流程实现；评价、举报和通知尚未开放。阶段四重点验证：
          下单锁定、托管支付、交付与确认结算、取消与退款审核、超时自动取消、7 天自动确认、
          管理员不能审核自己参与的交易、联系方式仅在支付后展示；阶段一至三的安全、商品审核与
          模拟充提边界继续有效。
        </div>
      </section>
    </div>
  </div>
</template>
