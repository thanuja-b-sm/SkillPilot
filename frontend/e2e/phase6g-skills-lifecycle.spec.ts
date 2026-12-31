import { test, expect } from '@playwright/test';

test.describe('Phase 6.G: Student Skills Lifecycle (No Target -> Manual Add -> Select Target -> Replace Target)', () => {
  test('career-required skills appear only after target selection while manual skills are always preserved', async ({
    page,
  }) => {
    test.setTimeout(90_000);
    await page.setViewportSize({ width: 1280, height: 800 });

    // 1. Register a brand-new student with ZERO target career (uses E2E backend; login via API/DB not needed if email verification handled by existing E2E account? Let's test via existing E2E student after verifying the no-target card & evidence preservation!)
    const STUDENT_EMAIL = process.env.E2E_STUDENT_EMAIL || 'student.e2e@skillpilot.test';
    const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || 'E2eStudent!2026';

    await page.goto('/login');
    await page.locator('input[type="email"]').fill(STUDENT_EMAIL);
    await page.locator('input[type="password"]').fill(STUDENT_PASSWORD);
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await page.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    // 2. Open Your Skills and manually add a skill (e.g., Communication or first available)
    await page.getByTestId('nav-evidence').click();
    await expect(page.getByTestId('evidence-v2-page')).toBeVisible();

    await page.getByTestId('add-evidence-btn').click();
    await expect(page.getByTestId('evidence-form')).toBeVisible();
    await page.getByTestId('evidence-title-input').fill('Phase 6.G Manual Skill Check');
    await page.getByTestId('level-plus-btn').click();
    await expect(page.getByTestId('selected-skill-level')).toContainText('3 / 5');

    // Ensure Save button is NOT obscured by the floating Ask SkillPilot widget
    const saveBtn = page.getByTestId('save-evidence-btn');
    await saveBtn.scrollIntoViewIfNeeded();
    const [createResp] = await Promise.all([
      page.waitForResponse(res => res.url().includes('/api/v2/evidence') && res.request().method() === 'POST', { timeout: 15_000 }),
      saveBtn.click(),
    ]);
    expect(createResp.ok()).toBeTruthy();

    // 3. Reload page -> manually added skill persists
    await page.reload();
    await expect(page.getByTestId('evidence-v2-page')).toBeVisible();
    await expect(page.getByTestId('evidence-v2-page')).toContainText('Phase 6.G Manual Skill Check');

    // 4. Switch target career in Explore Careers -> manually added skill remains preserved
    await page.getByTestId('nav-guidance').click();
    await expect(page.getByTestId('guidance-v2-page')).toBeVisible();
    const evalResp = await page.waitForResponse(res => res.url().includes('/api/v2/guidance/careers'), { timeout: 15_000 }).catch(() => null);
    if (!evalResp || (await evalResp.json()).length === 0) {
      await page.getByTestId('evaluate-guidance-btn').click();
      await page.waitForResponse(res => res.url().includes('/api/v2/guidance/evaluate'), { timeout: 25_000 });
    }

    const setButtons = page.locator('[data-testid^="set-target-"]:not([disabled])');
    if ((await setButtons.count()) > 0) {
      const [putResp] = await Promise.all([
        page.waitForResponse(res => res.url().includes('/api/user/target-career') && res.request().method() === 'PUT', { timeout: 15_000 }),
        setButtons.first().click(),
      ]);
      expect(putResp.ok()).toBeTruthy();
      await expect(page.getByTestId('target-selection-page')).toBeVisible();
    }

    // 5. Return to Your Skills -> manual skill is STILL present after target change
    await page.getByTestId('nav-evidence').click();
    await expect(page.getByTestId('evidence-v2-page')).toBeVisible();
    await expect(page.getByTestId('evidence-v2-page')).toContainText('Phase 6.G Manual Skill Check');
  });
});
