import { expect, test } from '@playwright/test'

test('首页按需加载组件并控制脚本与样式总量', async ({ page }) => {
  const errors = []
  page.on('pageerror', error => errors.push(error.message))
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1 })).toContainText('校园闲置')
  await expect(page.getByRole('searchbox')).toBeVisible()
  await expect(page.getByRole('navigation', { name: '商品分类' }).getByRole('link')).toHaveCount(8)

  // 统计整个首页的解压后体积，包含异步路由和共享依赖，避免只把入口拆小。
  const bytes = await page.evaluate(() => {
    const totals = { js: 0, css: 0 }
    for (const resource of performance.getEntriesByType('resource')) {
      const url = new URL(resource.name)
      if (url.origin !== location.origin) continue
      if (url.pathname.endsWith('.js')) totals.js += resource.decodedBodySize
      if (url.pathname.endsWith('.css')) totals.css += resource.decodedBodySize
    }
    return totals
  })
  console.log('Homepage decoded bytes', bytes)
  expect(bytes.js).toBeGreaterThan(0)
  expect(bytes.css).toBeGreaterThan(0)
  expect(bytes.js).toBeLessThanOrEqual(350_000)
  expect(bytes.css).toBeLessThanOrEqual(160_000)
  await page.getByRole('searchbox').fill('高等数学')
  await page.getByRole('button', { name: '搜索', exact: true }).click()
  await expect(page.getByRole('textbox', { name: '搜索商品标题或描述' })).toHaveValue('高等数学')
  await page.goBack()
  await page.getByRole('link', { name: '图书教材', exact: true }).click()
  await expect(page.locator('.item-filter-card .el-select').first()).toContainText('图书教材')
  await page.getByRole('button', { name: '重置' }).click()
  await expect(page).toHaveURL(/\/items$/)
  await page.goBack()
  await expect(page.locator('.item-filter-card .el-select').first()).toContainText('图书教材')
  await page.setViewportSize({ width: 375, height: 812 })
  await page.goto('/')
  await expect(page.getByRole('searchbox')).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
  await page.getByRole('link', { name: '发布闲置', exact: true }).click()
  await expect(page).toHaveURL(/\/login\?redirect=.*items.*new/)
  await page.locator('.demo-account-row').filter({ hasText: '已认证同学' }).getByRole('button').click()
  await page.locator('.auth-submit').click()
  await expect(page).toHaveURL(/\/items\/new$/)
  await page.getByLabel('账户菜单').click()
  await page.getByRole('link', { name: '我的商品', exact: true }).first().click()
  await expect(page).toHaveURL(/\/my-items$/)
  expect(errors).toEqual([])
})
