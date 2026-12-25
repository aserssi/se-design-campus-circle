import { expect, test } from '@playwright/test'

test('甲发布，乙筛选并申请，甲批准后双方刷新看到同一结果', async ({ page: owner, browser }) => {
  const applicant = await browser.newPage({ baseURL: process.env.BASE_URL || 'http://127.0.0.1:8080',
    viewport: { width: 390, height: 844 } })
  const title = '高数期末复习 · 图书馆自习'
  const post = page => page.getByRole('article').filter({ hasText: title }).first()
  await owner.goto('/')
  await owner.getByLabel('主题').fill(title)
  await owner.getByLabel('活动描述').fill('周三下午在图书馆见，一起梳理积分与级数。')
  await owner.getByRole('button', {name:'发布招募'}).click()
  await expect(post(owner)).toContainText('1/3')
  await expect(owner.getByRole('status')).toContainText('招募已发布')
  await applicant.goto('/')
  await applicant.getByLabel('演示身份').selectOption('2')
  await applicant.getByLabel('筛选校区').selectOption('嘉定校区')
  await expect(post(applicant)).toHaveCount(0)
  await applicant.getByLabel('筛选校区').selectOption('四平路校区')
  await applicant.getByLabel('筛选分类').selectOption('自习/备考')
  await post(applicant).getByRole('button', {name:'查看招募'}).click()
  await applicant.getByLabel('申请附言').fill('周三有空')
  await applicant.getByRole('button', {name:'提交申请'}).click()
  await expect(post(applicant)).toContainText('待审批')
  await owner.getByRole('button', {name:'刷新结果'}).click()
  await expect(post(owner)).toContainText('学生乙')
  await post(owner).getByRole('button', {name:'同意入队'}).click()
  await expect(post(owner)).toContainText('2/3')
  await owner.reload()
  await applicant.reload()
  for (const page of [owner, applicant]) {
    await expect(post(page)).toContainText('2/3')
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
  }
  await expect(applicant.getByText('已入队', {exact:true}).first()).toBeVisible()
  await post(owner).getByRole('button', {name:'管理申请'}).click()
  await expect(post(owner)).toContainText('已入队')
  await post(applicant).getByRole('button', {name:'查看招募'}).click()
  await expect(post(applicant)).toContainText('我的申请 · 已入队')
  if (process.env.PREVIEW_DIR) {
    await owner.screenshot({ path: process.env.PREVIEW_DIR + '/desktop.png' })
    await applicant.screenshot({ path: process.env.PREVIEW_DIR + '/mobile.png' })
  }
  await applicant.close()
})
