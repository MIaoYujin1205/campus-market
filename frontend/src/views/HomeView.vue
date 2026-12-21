<script setup>
import { computed } from 'vue'

import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const repoUrl = 'https://github.com/MIaoYujin1205/campus-market'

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
    glyph: '账',
    title: '复式积分账本与模拟充提',
    text: '可用、冻结、托管与发行账户分桶；每笔业务至少两条分录且合计为零。充值先审核，提现先冻结，审核通过后结算或驳回解冻。',
  },
  {
    glyph: '托',
    title: '托管交易与退款状态机',
    text: '下单锁定商品，支付转入平台托管；买家确认收货或交付满 7 天后结算卖家。退款原路退回，15 分钟未支付自动取消并释放商品。',
  },
  {
    glyph: '信',
    title: '评价、信用与举报治理',
    text: '已完成订单的买卖双方可互评，评分驱动演示信用分；举报由管理员人工审核并回避自己相关的举报，操作写审计日志，状态变化有站内通知。',
  },
  {
    glyph: '验',
    title: '可验证的工程交付',
    text: 'Session + CSRF、角色与管理边界、CSP 与来源保护。GitHub Actions 覆盖 H2、MySQL 8.4、前端单测和浏览器交易流程。',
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
    title: '前端工程化与持续集成',
    detail: 'Vitest 单测、路由懒加载、GitHub Actions 持续集成，Playwright 验证结算与退款。',
    done: true,
  },
  {
    index: '07',
    title: '免费部署与线上验证',
    detail: 'Dockerfile、单卷持久化、Railway 默认域名；健康检查、HTTPS 与登录链路通过 19 项线上验证。',
    done: true,
  },
  {
    index: '08',
    title: '求职材料与演示交付',
    detail: '简历项目描述、面试讲解提纲、5 分钟演示脚本与投递前检查清单。',
    done: true,
  },
]
</script>

<template>
  <div class="home-page">
    <section class="hero">
      <div class="hero-content">
        <span class="eyebrow">阶段八已完成 · 已上线演示 / 模拟积分 / 不接真实支付</span>
        <h1>
          把校园二手交易，<br />
          <span>做成一份讲得清楚的求职作品。</span>
        </h1>
        <p class="hero-description">
          面向高校学生的校园二手交易平台：从发布审核、积分账本、下单托管到确认收货、退款、
          评价举报和后台统计，全流程已可演示。已在 Railway 部署免费演示环境，并用后端集成测试、
          前端单测和线上检查验证关键路径。这是个人求职作品集项目，所有积分与充提均为模拟，
          不接入真实支付。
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
          <a
            class="hero-cta"
            :href="repoUrl"
            target="_blank"
            rel="noopener noreferrer"
          >
            GitHub 源码
          </a>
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
        <h2>全流程已上线，代码与边界都可核验</h2>
        <p>
          八个阶段已经收口：账户与权限、商品与审核、复式积分账本、订单托管退款、
          评价举报与通知都已打通，并补上了测试、CI、部署和求职材料。
        </p>
      </div>
      <div class="tag-row">
        <el-tag type="success" effect="plain">线上验收 19 / 19</el-tag>
        <el-tag type="info" effect="plain">后端 43 + 前端单测 14 + 浏览器 2</el-tag>
      </div>
    </div>

    <section class="feature-grid" aria-label="核心功能">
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
          启用演示种子（<code>APP_SEED_DEMO_DATA=true</code>）时自动创建，登录页支持一键填入。
          线上是公开、只含合成数据的演示库；以下口令完全公开，
          <strong>切勿</strong>复用为真实密码，也不要填写真实个人信息。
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
            <p>八个阶段已全部交付；当前版本已上线，测试、CI 与线上验证结果可复现。</p>
          </div>
          <el-tag type="success" effect="plain">8 / 8</el-tag>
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
              <p>从后台总览到一笔完整托管交易，按顺序验证核心能力。</p>
            </div>
          </div>

          <div class="verify-steps">
            <div class="verify-step">
              <span class="verify-step-number">1</span>
              <span>
                用 <strong>admin@demo.edu.cn</strong> 登录并进入“管理后台”，查看用户、商品、
                订单、积分、评价与举报的实时统计，以及待审核商品、模拟充提、退款和举报的待办入口。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">2</span>
              <span>
                用 <strong>alice@demo.edu.cn</strong> 发布一件商品，由管理员审核上架；再用新账号
                或 <strong>bob@demo.edu.cn</strong> 提交模拟充值，管理员通过后，在商品详情使用模拟积分购买。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">3</span>
              <span>
                alice 在“我的订单”的“我卖出的”中标记已交付；买家确认收货后，托管积分结算给卖家。
                买方在积分账户可看到余额变化，双方可在已完成订单中互评，并在信用记录查看流水。
              </span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">4</span>
              <span>
                买家对已支付或已交付订单申请退款；卖家或管理员同意后，积分从托管原路退回。
                管理员审核会写审计日志，相关用户会在“消息通知”收到站内提醒。
              </span>
            </div>
          </div>
        </div>

        <div class="note-box">
          <strong>当前边界：</strong>
          Railway Free 空闲时会休眠，首次访问可能需要等待唤醒。所有积分、充提、托管与退款都是模拟，
          线上演示库只使用合成数据，请勿填写真实个人信息或上传真实资料。本项目没有真实支付、
          提现或资金牌照。线上使用 H2，本地 Docker 构建与线上重启后的卷持久化尚未验证，
          详见 README 与部署文档。
        </div>
      </section>
    </div>
  </div>
</template>
