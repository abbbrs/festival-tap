import { test, expect, request as apiRequest } from '@playwright/test';

const BASE_URL = process.env.BASE_URL || 'http://localhost:4200';
const API_URL = 'http://localhost:8080/api/v1';
const ADMIN_AUTH = Buffer.from('admin:admax').toString('base64');

let testTapId: string;

test.beforeAll(async ({ request }) => {
  // Create a single tap for all tests
  const resp = await request.post(`${API_URL}/dispenser`, {
    headers: {
      'Authorization': `Basic ${ADMIN_AUTH}`,
      'Content-Type': 'application/json'
    },
    data: { flow_volume: 0.064 }
  });
  expect(resp.status()).toBe(201);
  testTapId = (await resp.json()).id;
});

test.describe('Bar Page (Public)', () => {
  test('US-03: Open tap → auto‑close at 0.15L → volume resets', async ({ page }) => {
    await page.goto(`${BASE_URL}/public`);
    await page.waitForSelector(`.tap-card:has-text("${testTapId.substring(0,8)}")`, { state: 'visible' });

    const tapCard = page.locator('.tap-card').first();
    await tapCard.getByRole('button', { name: 'Open' }).click();
    await expect(tapCard.locator('.status.open')).toBeVisible();
    await expect(tapCard.locator('.status.closed')).toBeVisible({ timeout: 20000 });
    await expect(tapCard.locator('.volume')).not.toBeVisible();
  });

  test('US-04: Close tap manually → spending report updates', async ({ page }) => {
    await page.goto(`${BASE_URL}/public`);
    await page.waitForSelector(`.tap-card:has-text("${testTapId.substring(0,8)}")`, { state: 'visible' });

    const tapCard = page.locator('.tap-card').first();
    await tapCard.getByRole('button', { name: 'Open' }).click();
    await expect(tapCard.locator('.status.open')).toBeVisible();
    await page.waitForTimeout(1000);
    await tapCard.getByRole('button', { name: 'Close' }).click();
    await expect(tapCard.locator('.status.closed')).toBeVisible();

    // Poll API directly to verify spending report has one usage
    await test.step('Verify spending report via API', async () => {
      const apiContext = await apiRequest.newContext();
      let usageCount = 0;
      let attempts = 0;
      while (usageCount === 0 && attempts < 10) {
        const resp = await apiContext.get(`${API_URL}/dispenser/${testTapId}/spending`, {
          headers: { 'Authorization': `Basic ${ADMIN_AUTH}` }
        });
        expect(resp.status()).toBe(200);
        const body = await resp.json();
        usageCount = body.usages?.length || 0;
        if (usageCount === 0) await page.waitForTimeout(500);
        attempts++;
      }
      expect(usageCount).toBe(1);
    });
  });

  test('Navigation away with open tap → confirm dialog appears → closes taps', async ({ page }) => {
    await page.goto(`${BASE_URL}/public`);
    await page.waitForSelector(`.tap-card:has-text("${testTapId.substring(0,8)}")`, { state: 'visible' });

    const tapCard = page.locator('.tap-card').first();
    await tapCard.getByRole('button', { name: 'Open' }).click();
    await expect(tapCard.locator('.status.open')).toBeVisible();

    const backLink = page.locator('a', { hasText: 'Back to Home' });
    await backLink.click();
    const dialog = page.locator('.modal-container');
    await expect(dialog).toBeVisible();
    await expect(dialog).toContainText('You have open taps. Close them before leaving?');
    await dialog.getByRole('button', { name: 'Close & Leave' }).click();
    await expect(page).toHaveURL(`${BASE_URL}/`);

    await page.goto(`${BASE_URL}/public`);
    const reloadedTap = page.locator('.tap-card').first();
    await expect(reloadedTap.locator('.status.closed')).toBeVisible();
  });
});
