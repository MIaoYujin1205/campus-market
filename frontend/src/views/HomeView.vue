<script setup>
import { computed } from 'vue'

import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const primaryTarget = computed(() => {
  if (!auth.isLoggedIn) return '/login'
  return auth.isAdmin ? '/admin' : '/orders'
})
const primaryLabel = computed(() => {
  if (!auth.isLoggedIn) return '使用演示账号登录'
  return auth.isAdmin ? '进入管理后台' : '进入我的订单'
})

const features = [
  {
    glyph: '评',
    title: '双向交易评价',
    text: '只有已完成订单的买卖双方可以评价对方，每笔订单每人一次。4–5 星 +1、3 星不变、1–2 星 −2，信用分随评价流水同步变化。',
  },
  {
    glyph: '报',
    title: '举报与人工审核',
    text: '已登录用户可举报商品或用户，附原因与 5–500 字说明。管理员审核成立后扣被举报用户 5 信用分、写审计日志并通知举报人，不自动下架或封禁。',
  },
  {
    glyph: '讯',
    title: '站内通知与未读提醒',
    text: '支付、交付、退款、充提审核、评价和举报处理会产生对应账号的站内通知；支持未读数、标为已读与全部已读，不发送短信或邮件。',
  },
  {
    glyph: '览',
    title: '管理后台数据总览',
    text: '管理员可实时查看用户、商品、订单、积分、评价和举报统计，以及商品、充值、提现、举报、退款五类待办和近 7 天新增趋势。',
  },
]

const demoAccounts = [
  {
    label: '管理员',
    email: 'admin@demo.edu.cn',
    password: 'Admin@123456',
    hint: '从“管理后台”查看统计总览与待办，审核商品和模拟充提，处理订单退款与举报；可管理用户并查看审计记录。',
  },
  {
    label: '已认证同学',
    email: 'alice@demo.edu.cn',
    password: 'Alice@123456',
    hint: '发布并卖出商品，体验订单托管、评价、信用分与站内通知；也可举报违规商品或交易对方。演示预置 200 模拟销售所得。',
  },
  {
    label: '未认证同学',
    email: 'bob@demo.edu.cn',
    password: 'Bob@123456',
    hint: '可先完成模拟校园认证，模拟充值并由管理员审核后作为买家下单；订单完成后可评价卖家并查看通知。',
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
    title: '评价、举报、通知与信用分',
    detail: '双向评价、举报人工审核、站内通知、信用分流水、管理后台总览与动态统计。',
    done: true,
  },
  {
    index: '06',
    title: '部署与求职交付',
    detail: '免费部署、CI、部署说明、README 复核、演示脚本、简历项目描述与面试讲解。',
    done: false,
  },
]
</script>

<template>
  <div class="home-page">
    <section class="hero">
      <div class="hero-content">
        <span class="eyebrow">阶段五已可运行 · 评价 / 举报 / 通知 / 信用分 / 管理统计 / 不接真实支付</span>
        <h1>
          把校园二手交易，<br />
          <span>做成一份讲得清楚的求职作品。</span>
        </h1>
        <p class="hero-description">
          面向高校学生的二手交易平台：积分作为模拟交易媒介，当前已打通账户、商品与审核、
          积分账本、订单托管退款，以及评价、举报、通知、信用分和管理后台统计；
          部署与求职材料仍在后续迭代。这是个人求职作品集项目，优先展示后端设计、
          权限安全与可验证的工程流程。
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
        <h2>阶段五已实现</h2>
        <p>
          信任与运营闭环已打通：双向评价、信用分流水、举报处理和站内通知，
          加上带待办与趋势的管理后台总览；前四阶段的订单、积分账本、商品与账户权限继续有效。
        </p>
      </div>
      <div class="tag-row">
        <el-tag type="success" effect="plain">后端测试 27 项通过</el-tag>
        <el-tag type="info" effect="plain">前端阶段五页面</el-tag>
      </div>
    </div>

    <section class="feature-grid" aria-label="阶段五功能">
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
            <p>阶段一至阶段五已完成，接下来按计划推进部署与求职交付。</p>
          </div>
          <el-tag type="success" effect="plain">5 / 6</el-tag>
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
              <p>建议按顺序走一遍，覆盖举报审核、交易评价、信用分与站内通知。</p>
            </div>
          </div>

          <div class="verify-steps">
            <div class="verify-step">
              <span class="verify-step-number">1</span>
              <span>
                用 <strong>admin@demo.edu.cn</strong> 登录后进入“管理后台”，在总览中查看
                用户、商品、订单、积分与审核待办；再进入“举报处理”查看举报列表和筛选。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">2</span>
              <span>
                用另一个普通账号打开商品详情，点击“举报商品”或到用户公开主页点击“举报该用户”，
                填写原因与 5–500 字说明并提交；管理员审核为“举报成立”或“驳回”，
                举报人会在通知中心收到处理结果，被举报成立的用户会看到扣 5 信用分的流水。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">3</span>
              <span>
                完成一笔订单后，买卖双方可在“我的订单”的已完成订单中评价对方。
                收到 4–5 星评价的账号信用分 +1、1–2 星扣 2；在“信用记录”查看分数与流水，
                在“消息通知”查看未读提醒并标为已读。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">4</span>
              <span>
                用管理员通过或驳回一笔模拟充值/提现或退款申请，申请人会在站内通知中收到结果；
                通知页只展示当前账号的通知，未读角标随已读操作更新。
              </span>
            </div>
          </div>
        </div>

        <div class="note-box">
          <strong>当前阶段边界：</strong>
          阶段五重点验证：双向评价与信用分、举报人工审核与管理员回避、站内通知隔离与已读、
          管理后台统计和管理员权限。举报不会自动下架或封禁，信用分仅是演示规则；
          站内通知不发送短信、邮件或微信。阶段一至四的安全、商品审核、积分与订单边界继续有效。
        </div>
      </section>
    </div>
  </div>
</template>
