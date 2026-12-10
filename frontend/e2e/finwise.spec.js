import { expect, test } from '@playwright/test'

async function loginAsDemo(page) {
  await page.goto('/login')
  await page.getByLabel('Email').fill('demo@finwise.local')
  await page.locator('input[type="password"]').fill('Demo123!')
  await page.getByRole('button', { name: /Войти в Finwise/ }).click()
  await expect(page.getByRole('heading', { name: /всё по плану/i })).toBeVisible()
}

async function loginAsAdmin(page) {
  await page.goto('/login')
  await page.getByLabel('Email').fill('admin@finwise.local')
  await page.locator('input[type="password"]').fill('Admin123!')
  await page.getByRole('button', { name: /Войти в Finwise/ }).click()
  await expect(page.getByRole('heading', { name: 'Администрирование' })).toBeVisible()
}

async function navigateTo(page, name) {
  const menu = page.getByLabel('Открыть меню')
  if (await menu.isVisible()) await menu.click()
  await page.getByRole('link', { name, exact: true }).click()
}

test('demo user sees dashboard and can build a local forecast', async ({ page }) => {
  await loginAsDemo(page)
  await navigateTo(page, 'Аналитика')
  await expect(page.getByRole('heading', { name: 'Аналитика и прогноз' })).toBeVisible()
  await page.getByRole('button', { name: '90 дней' }).click()
  const forecastResponse = page.waitForResponse((response) => response.url().includes('/forecast?horizonDays=90') && response.ok())
  await page.getByRole('button', { name: 'Построить прогноз' }).click()
  const forecastBody = await (await forecastResponse).json()
  expect(forecastBody.points).toHaveLength(91)
  await expect(page.getByText('Ожидаемый остаток', { exact: true })).toBeVisible()
  await expect(page.getByText(/риск:/i)).toBeVisible()
  await expect(page.getByText('Что означает этот прогноз')).toBeVisible()
  await expect(page.getByText(/Самая напряжённая точка/)).toBeVisible()
  await expect(page.getByText(/MAD|бэктест|средняя абсолютная ошибка/i)).toHaveCount(0)
  const axisLabels = await page.locator('.forecast-chart .recharts-cartesian-axis-tick-value').allTextContents()
  expect(axisLabels.filter((label) => /янв|фев|мар|апр|мая|июн|июл|авг|сент|окт|нояб|дек/i.test(label))).toHaveLength(7)
  const chart = page.locator('.forecast-chart')
  const chartBox = await chart.boundingBox()
  await chart.hover({ position: { x: Math.floor(chartBox.width / 2), y: 115 } })
  await expect(page.locator('.forecast-tooltip > strong')).toContainText(/\d{4}/)
  await expect(page.locator('.forecast-tooltip > div > span')).toHaveText([
    'Оптимистичная оценка', 'Ожидаемый баланс', 'Осторожная оценка',
  ])

  await expect(page.getByText(/Здесь показаны расходы, которые заметно выше/)).toBeVisible()
  await expect(page.getByText('Это не обязательно ошибка:', { exact: false })).toHaveCount(0)
  const insightActions = page.locator('.analysis-conclusions .insight-action')
  expect(await insightActions.count()).toBeGreaterThan(0)
  await page.getByRole('button', { name: 'Открыть цели' }).click()
  await expect(page).toHaveURL(/\/planning\?tab=goals$/)
  await expect(page.getByRole('button', { name: 'Цели' })).toHaveAttribute('aria-pressed', 'true')
})

test('user-facing planning and space sections contain only practical features', async ({ page }) => {
  await loginAsDemo(page)
  await navigateTo(page, 'Планирование')
  await page.getByRole('button', { name: 'Повторяющиеся платежи' }).click()
  await expect(page.getByRole('heading', { name: 'Повторяющиеся операции' })).toBeVisible()
  await expect(page.getByText('Доходы и расходы по расписанию')).toBeVisible()
  await expect(page.getByText(/Зарплата, аренда, подписки/)).toBeVisible()
  await expect(page.getByText('Активные правила')).toHaveCount(0)

  await navigateTo(page, 'Пространство')
  await expect(page.getByRole('button', { name: 'Система', exact: true })).toHaveCount(0)
  await expect(page.getByText('Документация API')).toHaveCount(0)
  await page.getByRole('button', { name: 'Категории' }).click()
  await expect(page.getByRole('heading', { name: 'Категории операций' })).toBeVisible()
  await page.getByRole('button', { name: 'Новая категория' }).click()
  const categoryDialog = page.getByRole('dialog', { name: 'Новая категория' })
  await expect(categoryDialog.getByLabel('Название категории')).toBeVisible()
  await expect(categoryDialog.getByLabel('Тип операций')).toBeVisible()
  await expect(categoryDialog.getByLabel('Цвет в аналитике')).toBeVisible()
  await categoryDialog.getByRole('button', { name: 'Закрыть' }).click()
})

test('expense flows through interface, API and storage', async ({ page }, testInfo) => {
  const description = `Проверочная поездка ${testInfo.project.name}`
  await loginAsDemo(page)
  await navigateTo(page, 'Операции')
  await expect(page.getByLabel('Период')).toHaveValue('month')
  await expect(page.getByText(/Сначала новые|Сначала старые/)).toHaveCount(0)
  const periodResponse = page.waitForResponse((response) => response.url().includes('/transactions?') && response.url().includes('from=') && response.url().includes('to=') && response.ok())
  await page.getByLabel('Период').selectOption('three-months')
  await periodResponse
  await page.getByRole('button', { name: 'Добавить' }).click()
  await page.getByLabel('Сумма').fill('12.50')
  await page.getByLabel('Категория').selectOption({ label: 'Транспорт' })
  await page.getByLabel('Описание').fill(description)
  await page.getByRole('button', { name: /Провести операцию/ }).click()
  const row = page.locator('.transaction-row').filter({ hasText: description })
  await expect(row).toBeVisible()
  await row.getByRole('button', { name: 'Подробнее' }).click()
  const details = page.getByRole('dialog', { name: 'Детали операции' })
  await expect(details).toBeVisible()
  await expect(details.getByText(description)).toBeVisible()
  await expect(details.getByText('12,50')).toBeVisible()
  await expect(details.getByText('Транспорт')).toBeVisible()
  await expect(details.getByText('Владислав')).toBeVisible()
  await expect(details.getByText('Номер операции')).toHaveCount(0)
  await details.getByRole('button', { name: 'Закрыть' }).click()

  page.once('dialog', (dialog) => dialog.accept())
  await row.getByRole('button', { name: 'Удалить' }).click()
  await expect(row).toHaveCount(0)
})

test('profile card opens the user profile instead of signing out', async ({ page }) => {
  await loginAsDemo(page)
  const menu = page.getByLabel('Открыть меню')
  if (await menu.isVisible()) await menu.click()
  await page.getByRole('button', { name: /Владислав.*demo@finwise\.local/ }).click()
  await expect(page.getByRole('heading', { name: 'Профиль' })).toBeVisible()
  await expect(page.getByText('Владелец пространства')).toBeVisible()
  await expect(page.getByLabel('Отображаемое имя')).toBeVisible()
  await expect(page.getByLabel('Текущий пароль')).toBeVisible()
  await expect(page.getByLabel('Новый пароль', { exact: true })).toBeVisible()
})

test('administrator can open every space and manage its participants', async ({ page }) => {
  await loginAsAdmin(page)
  await expect(page.getByRole('heading', { name: 'Контуры пользователей' })).toBeVisible()
  await expect(page.getByText(/Можно изменить имя, email, административную роль, пароль/)).toBeVisible()
  await page.getByTitle('Изменить пользователя').first().click()
  await expect(page.getByRole('dialog', { name: 'Изменить пользователя' })).toBeVisible()
  await expect(page.getByLabel('Системная роль')).toBeVisible()
  await expect(page.getByLabel('Новый пароль')).toBeVisible()
  await page.getByRole('button', { name: 'Закрыть' }).click()
  await page.getByRole('button', { name: 'Открыть', exact: true }).first().click()
  await expect(page.getByRole('heading', { name: /всё по плану/i })).toBeVisible()
  await navigateTo(page, 'Пространство')
  await expect(page.getByRole('heading', { name: 'Пространство' })).toBeVisible()
  await expect(page.getByText('Собираем данные')).toHaveCount(0)
  await page.getByRole('button', { name: 'Участники' }).click()
  await expect(page.getByText(/Административный доступ: можно управлять содержимым и участниками/)).toBeVisible()
})

