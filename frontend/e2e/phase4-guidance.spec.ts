import { test, expect } from '@playwright/test';

const STUDENT_EMAIL = process.env.E2E_STUDENT_EMAIL || 'student.e2e@skillpilot.test';
const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || 'E2eStudent!2026';
const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL || 'admin.e2e@skillpilot.test';
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || 'E2eAdmin!2026';

test.describe('Phase 4: Independent Career Suitability & Readiness (/guidance) E2E', () => {
  test('student evaluates careers, sees separate Suitability & Readiness, sorts independently, opens detail & history, responsive check', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto('/login');
    await page.locator('input[type="email"]').fill(STUDENT_EMAIL);
    await page.locator('input[type="password"]').fill(STUDENT_PASSWORD);
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await page.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    await page.goto('/guidance');
    await expect(page.getByTestId('guidance-v2-page')).toBeVisible();

    const [evalResp] = await Promise.all([
      page.waitForResponse(
        res => res.url().includes('/api/v2/guidance/evaluate') && res.request().method() === 'POST',
        { timeout: 20_000 }
      ),
      page.getByTestId('evaluate-guidance-btn').click(),
    ]);
    expect(evalResp.ok()).toBeTruthy();

    // Assert NO blended score field exists in API payload
    const payload = await evalResp.json();
    expect(Array.isArray(payload)).toBeTruthy();
    expect(payload.length).toBeGreaterThanOrEqual(10);
    expect(payload[0]).not.toHaveProperty('combinedScore');
    expect(payload[0]).not.toHaveProperty('overallScore');
    expect(payload[0]).not.toHaveProperty('fitScore');

    // Scatter plot & comparison table visible
    await expect(page.getByTestId('guidance-scatter-plot')).toBeVisible();
    await expect(page.getByTestId('guidance-comparison-table')).toBeVisible();
    await expect(page.getByTestId('guidance-comparison-table')).toContainText('Readiness on Assessed Skills');
    await expect(page.getByTestId('guidance-comparison-table')).toContainText('Overall Requirement Fulfillment');

    // Change sort selector independently
    await page.getByTestId('guidance-sort-select').selectOption('title');
    await page.getByTestId('guidance-sort-select').selectOption('readiness');
    await page.getByTestId('guidance-sort-select').selectOption('suitability');

    // Open career detail modal & confirm history section
    await page.getByTestId('guidance-comparison-table').getByRole('button', { name: /Inspect/i }).first().click();
    await expect(page.getByTestId('guidance-detail-modal')).toBeVisible();
    await expect(page.getByTestId('guidance-detail-modal')).toContainText('Exploratory Suitability');
    await expect(page.getByTestId('guidance-detail-modal')).toContainText('Career Readiness');
    await expect(page.getByTestId('guidance-detail-modal')).toContainText('Evaluation History');
    await page.getByTestId('guidance-detail-modal').getByRole('button', { name: /Close/i }).click();

    // Responsive overflow check: tablet & mobile
    for (const vp of [
      { width: 768, height: 1024 },
      { width: 390, height: 844 },
    ]) {
      await page.setViewportSize(vp);
      const hasOverflow = await page.evaluate(
        () => document.documentElement.scrollWidth > window.innerWidth + 2
      );
      expect(hasOverflow).toBeFalsy();
    }
  });

  test('admin inspects Phase 4 Guidance Config (V2) workspace and sees active phase4-v1.0', async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto('/login');
    await page.locator('input[type="email"]').fill(ADMIN_EMAIL);
    await page.locator('input[type="password"]').fill(ADMIN_PASSWORD);
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await page.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    await page.goto('/admin?workspace=guidance-config');
    await expect(page.getByTestId('admin-guidance-config-workspace')).toBeVisible();
    await expect(page.getByTestId('admin-guidance-config-workspace')).toContainText('phase4-v1.0');
    await expect(page.getByTestId('admin-guidance-config-workspace')).toContainText('academic-aliases-v1.0');
  });
});
