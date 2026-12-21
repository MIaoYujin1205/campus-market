import { expect, test } from '@playwright/test'

test('首页按需加载组件并控制脚本与样式总量', async ({ page }) => {
  const errors = []
  page.on('pageerror', error => errors.push(error.message))
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1 })).toContainText('校园二手交易')
  await expect(page.locator('.site-header .el-button').first()).toBeVisible()
  await expect(page.locator('.home-page .el-tag').first()).toBeVisible()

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
  expect(errors).toEqual([])
})
