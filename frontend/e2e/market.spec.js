import { expect, test } from '@playwright/test'

const price = 25
const pixel = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=',
  'base64',
)

async function login(page, name, errors) {
  page.on('pageerror', error => errors.push(error.message))
  page.on('console', message => {
    if (message.text().startsWith('CSP violation:')) errors.push(message.text())
  })
  await page.addInitScript(() => {
    document.addEventListener('securitypolicyviolation', event => {
      console.error('CSP violation:', event.effectiveDirective, event.blockedURI)
    })
  })
  const response = await page.goto('/login')
  expect(response.headers()['content-security-policy']).toContain("script-src 'self';")
  expect(response.headers()['referrer-policy']).toBe('no-referrer')
  await page.getByPlaceholder('name@demo.edu.cn').fill(name.toLowerCase() + '@demo.edu.cn')
  await page.getByPlaceholder('请输入密码').fill(name + '@123456')
  await page.locator('.auth-submit').click()
  await page.waitForURL(url => url.pathname !== '/login')
}

async function points(page) {
  const response = await page.request.get('/api/v1/points/me')
  expect(response.ok()).toBeTruthy()
  return (await response.json()).data
}

async function confirm(page, target, action, confirmation) {
  await target.getByRole('button', { name: action, exact: true }).click()
  await page.locator('.el-message-box').getByRole('button', { name: confirmation, exact: true }).click()
}

async function publish(seller, admin, title) {
  await seller.goto('/items/new')
  await seller.getByPlaceholder('例如：九成新机械键盘').fill(title)
  await seller.locator('.el-select').first().click()
  await seller.getByRole('option', { name: '图书教材' }).click()
  await seller.getByRole('spinbutton').fill(String(price))
  await seller.locator('.el-select').last().click()
  await seller.getByRole('option', { name: '全新', exact: true }).click()
  await seller.getByPlaceholder('例如：东区宿舍门口').fill('演示图书馆')
  await seller.getByPlaceholder(/介绍商品的使用情况/).fill('浏览器测试专用教材，封面完整，仅供演示。')
  await seller.locator('input[type=file]').setInputFiles({ name: 'book.png', mimeType: 'image/png', buffer: pixel })
  await expect(seller.locator('.image-thumb-img')).toBeVisible()
  await seller.getByRole('button', { name: '提交审核', exact: true }).click()
  await seller.waitForURL(/\/items\/\d+$/)
  await admin.goto('/admin/items')
  const row = admin.getByRole('row').filter({ hasText: title })
  await expect(admin.locator('.el-pagination__total')).toHaveText(/共\s*\d+\s*条/)
  await confirm(admin, row, '通过', '确认通过')
  await expect(admin.getByText('商品已通过审核并上架')).toBeVisible()
  return seller.url()
}

for (const refund of [false, true]) {
  test(refund ? '全额退款归还买家积分并恢复在售' : '交付并确认收货后结算卖家积分', async ({ browser }) => {
    const errors = []
    const [buyer, seller, admin] = await Promise.all(['Alice', 'Bob', 'Admin'].map(async name => {
      const page = await browser.newPage()
      await login(page, name, errors)
      return page
    }))
    const before = await points(buyer)
    const income = await points(seller)
    const title = '交易测试教材' + Date.now()
    const item = await publish(seller, admin, title)
    await buyer.goto('/')
    await buyer.getByRole('link', { name: title, exact: true }).click()
    await expect(buyer).toHaveURL(item)
    await expect(buyer.locator('.item-main-image')).toHaveJSProperty('naturalWidth', 1)
    await confirm(buyer, buyer, '用 ' + price + ' 积分购买', '确认下单')
    const purchase = buyer.locator('.order-card').filter({ hasText: title })
    const sale = seller.locator('.order-card').filter({ hasText: title })
    await confirm(buyer, purchase, '支付积分', '确认支付')
    await expect(purchase.locator('.order-card-head')).toContainText('已支付')
    expect((await points(buyer)).available).toBe(before.available - price)
    expect((await points(seller)).available).toBe(income.available)

    if (refund) {
      await purchase.getByRole('button', { name: '申请退款' }).click()
      await buyer.locator('.el-dialog textarea').fill('演示全额退款流程')
      await buyer.getByRole('button', { name: '提交退款申请' }).click()
      await expect(purchase.locator('.order-card-head')).toContainText('退款审核中')
      await seller.goto('/orders?role=seller')
      await confirm(seller, sale, '同意退款', '同意退款')
      await expect(sale.locator('.order-card-head')).toContainText('已退款')
      await buyer.goto(item)
      await expect(buyer.getByRole('button', { name: /积分购买/ })).toBeVisible()
      expect(await points(buyer)).toMatchObject({ available: before.available, withdrawable: before.withdrawable })
      expect(await points(seller)).toMatchObject({ available: income.available, withdrawable: income.withdrawable })
    } else {
      await seller.goto('/orders?role=seller')
      await confirm(seller, sale, '标记已交付', '确认已交付')
      await expect(sale.locator('.order-card-head')).toContainText('已交付')
      await buyer.reload()
      await confirm(buyer, purchase, '确认收货', '确认收货')
      await expect(purchase.locator('.order-card-head')).toContainText('已完成')
      expect((await points(buyer)).available).toBe(before.available - price)
      expect(await points(seller)).toMatchObject({
        available: income.available + price,
        withdrawable: income.withdrawable + price,
      })
    }
    expect(errors).toEqual([])
  })
}
