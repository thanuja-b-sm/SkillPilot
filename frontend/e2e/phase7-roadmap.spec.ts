import { test, expect } from '@playwright/test';

const STUDENT_EMAIL = process.env.E2E_STUDENT_EMAIL || 'student.e2e@skillpilot.test';
const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || 'E2eStudent!2026';

const API_BASE = process.env.E2E_API_BASE_URL || 'http://127.0.0.1:8081';

test.describe('Phase 7.5: Roadmap Engine v6.0, Resource Trust & Version History E2E', () => {
  test('full student roadmap lifecycle on isolated skillpilot_e2e (V50)', async ({ page }) => {
    test.setTimeout(120_000);
    const consoleErrors: string[] = [];
    const serverErrors: string[] = [];

    page.on('console', msg => {
      if (msg.type() === 'error') consoleErrors.push(msg.text());
    });
    page.on('response', res => {
      if (res.url().includes('/api/') && res.status() >= 500) {
        serverErrors.push(`${res.status()} ${res.url()}`);
      }
    });

    await page.setViewportSize({ width: 1280, height: 800 });

    // 1. Login
    await page.goto('/login');
    await page.locator('input[type="email"]').fill(STUDENT_EMAIL);
    await page.locator('input[type="password"]').fill(STUDENT_PASSWORD);
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await page.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    // 2. Ensure fresh Phase 4 evaluation & target career
    await page.getByTestId('nav-guidance').click();
    await expect(page.getByTestId('guidance-v2-page')).toBeVisible();
    const [evalResp] = await Promise.all([
      page.waitForResponse(
        res => res.url().includes('/api/v2/guidance/evaluate') && res.request().method() === 'POST',
        { timeout: 25_000 }
      ),
      page.getByTestId('evaluate-guidance-btn').click(),
    ]);
    expect(evalResp.ok()).toBeTruthy();

    const enabledSetBtn = page.locator('[data-testid^="set-target-"]:not([disabled])').first();
    if (await enabledSetBtn.isVisible()) {
      const [targetResp] = await Promise.all([
        page.waitForResponse(
          res => res.url().includes('/api/user/target-career') && res.request().method() === 'PUT',
          { timeout: 15_000 }
        ),
        enabledSetBtn.click(),
      ]);
      expect(targetResp.ok()).toBeTruthy();
    }

    // 3. Open Learning Plan & verify config loads from backend
    const gapBeforeResp = await page.request.get(`${API_BASE}/api/v2/guidance/target/gap`, {
      headers: { Authorization: `Bearer ${await page.evaluate(() => localStorage.getItem('skillpilot_token') || localStorage.getItem('token') || '')}` },
    });
    const gapBefore = gapBeforeResp.ok() ? await gapBeforeResp.json() : null;

    await page.getByTestId('nav-roadmap').click();
    await page.waitForLoadState('networkidle');

    // Either empty config state or existing active roadmap
    const generateBtn = page.getByRole('button', { name: /Generate My Roadmap/i });
    if (await generateBtn.isVisible()) {
      await expect(page.getByText(/proposed learning plan/i)).toBeVisible();
      await expect(page.locator('#custom-weekly-hours')).toBeVisible();
      const [genResp] = await Promise.all([
        page.waitForResponse(
          res => res.url().includes('/api/user/roadmap/generate') && res.request().method() === 'POST',
          { timeout: 25_000 }
        ),
        generateBtn.click(),
      ]);
      expect(genResp.ok()).toBeTruthy();
      const generated = await genResp.json();
      expect(generated.algorithmVersion).toBe('Adaptive Roadmap v6.0');
      expect(generated.sourceEvaluationId).toBeTruthy();
      expect(generated.sourceSnapshotSha256).toBeTruthy();
      expect(generated.capacityBufferRatio).toBe(0.85);
      expect(generated.versionNumber).toBeGreaterThanOrEqual(1);
    }

    // 4. Verify Progress vs. Evidence banner & lineage bar
    await expect(page.getByText('My Career Roadmap')).toBeVisible();
    await expect(page.getByText(/Progress vs\. Evidence/i)).toBeVisible();
    await expect(page.getByText(/Version \d+/)).toBeVisible();

    // 5. Open History modal & verify Escape closes
    const [histResp] = await Promise.all([
      page.waitForResponse(
        res => res.url().includes('/api/user/roadmap/history') && res.request().method() === 'GET',
        { timeout: 15_000 }
      ),
      page.getByRole('button', { name: /^History$/i }).click(),
    ]);
    expect(histResp.ok()).toBeTruthy();
    await expect(page.getByText('Roadmap Version History')).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(page.getByText('Roadmap Version History')).toBeHidden();

    // 6. Open Learning Resources modal (if any task resource button is visible)
    const resourcesBtn = page.getByRole('button', { name: /Resources|View Resources/i }).first();
    if (await resourcesBtn.isVisible()) {
      await resourcesBtn.click();
      await expect(page.getByRole('dialog')).toBeVisible();
      await expect(page.getByText(/Evidence Integrity Boundary/i)).toBeVisible();
      // Must NOT show green "Verified link" for never-HTTP-checked resources
      await expect(page.getByText('Verified link', { exact: true })).toHaveCount(0);
      await expect(page.getByText('Unverified link', { exact: true }).first()).toBeVisible();
      await page.keyboard.press('Escape');
      await expect(page.getByRole('dialog')).toBeHidden();
    }

    // 7. Verify Phase 4 readiness unchanged after roadmap inspection
    if (gapBefore && gapBefore.readinessScore !== undefined) {
      const gapAfterResp = await page.request.get(`${API_BASE}/api/v2/guidance/target/gap`, {
        headers: { Authorization: `Bearer ${await page.evaluate(() => localStorage.getItem('skillpilot_token') || localStorage.getItem('token') || '')}` },
      });
      if (gapAfterResp.ok()) {
        const gapAfter = await gapAfterResp.json();
        expect(gapAfter.readinessScore).toEqual(gapBefore.readinessScore);
      }
    }

    // 8. Regenerate roadmap & verify version increments and previous is archived
    await page.getByRole('button', { name: /Regenerate Plan/i }).first().click();
    const regenConfirm = page.getByRole('button', { name: /Generate New Plan/i });
    await expect(regenConfirm).toBeVisible();
    const [regenResp] = await Promise.all([
      page.waitForResponse(
        res => res.url().includes('/api/user/roadmap/generate') && res.request().method() === 'POST',
        { timeout: 25_000 }
      ),
      regenConfirm.click(),
    ]);
    expect(regenResp.ok()).toBeTruthy();
    const regenData = await regenResp.json();
    expect(regenData.versionNumber).toBeGreaterThanOrEqual(2);
    expect(regenData.supersedesRoadmapId).toBeTruthy();

    // 9. Mobile viewport check (390px) — no horizontal overflow
    await page.setViewportSize({ width: 390, height: 844 });
    await page.waitForTimeout(300);
    const hasOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth + 2
    );
    expect(hasOverflow).toBeFalsy();

    expect(serverErrors, `Unexpected 5xx responses: ${serverErrors.join(', ')}`).toHaveLength(0);
    expect(
      consoleErrors.filter(e => !e.includes('404') && !e.includes('[vite]') && !e.includes('WebSocket')),
      `Console errors: ${consoleErrors.join('; ')}`
    ).toHaveLength(0);
  });
});
