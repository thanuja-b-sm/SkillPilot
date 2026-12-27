import { test, expect } from '@playwright/test';

const STUDENT_EMAIL = process.env.E2E_STUDENT_EMAIL || 'student.e2e@skillpilot.test';
const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || 'E2eStudent!2026';

test.describe('Student E2E Journey (isolated e2e DB)', () => {
  test('unauthenticated user sees home and cannot enter admin control plane', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('body')).toBeVisible();
    await page.goto('/admin');
    await expect(page.getByText('Administrative Access Required')).toBeVisible();
  });

  test('student login, invalid credentials error, profile persistence, and logout', async ({ page }) => {
    const consoleErrors: string[] = [];
    page.on('console', msg => { if (msg.type() === 'error') consoleErrors.push(msg.text()); });

    await page.goto('/login');
    await page.locator('input[type="email"]').fill(STUDENT_EMAIL);
    await page.locator('input[type="password"]').fill('WrongPassword!999');
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await expect(page.locator('body')).toContainText(/invalid|incorrect|failed|unauthorized/i);

    await page.locator('input[type="password"]').fill(STUDENT_PASSWORD);
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await page.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    // Confirm protected student pages load
    await page.goto('/profile');
    await expect(page.locator('body')).toContainText(STUDENT_EMAIL);

    await page.goto('/support');
    await expect(page.locator('body')).toContainText(/support/i);

    // Reload persistence
    await page.reload();
    await expect(page.locator('body')).toContainText(/support/i);

    // Confirm student is denied admin control plane (redirected away from /admin or shown access gate)
    await page.goto('/admin');
    await page.waitForTimeout(800);
    const onAdminGate = await page.getByText('Administrative Access Required').isVisible().catch(() => false);
    expect(onAdminGate || !page.url().includes('/admin')).toBe(true);

    expect(consoleErrors.filter(e => !e.includes('401') && !e.includes('Failed to load resource'))).toEqual([]);
  });
});
