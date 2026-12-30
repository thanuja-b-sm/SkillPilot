import { test, expect } from '@playwright/test';
import path from 'path';

const STUDENT_EMAIL = process.env.E2E_STUDENT_EMAIL || 'student.e2e@skillpilot.test';
const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || 'E2eStudent!2026';
const SCREENSHOT_DIR = path.resolve(process.cwd(), 'e2e-screenshots-phase6f');

test.describe('Phase 6.F: Blue Theme, Career-Aware Evidence & Unified Student Journey', () => {
  test('full journey: Explore Careers -> Two-View Cards -> Set Goal -> Your Progress -> Deep-Link Evidence +/- Stepper -> Return', async ({
    page,
  }) => {
    test.setTimeout(90_000);
    const consoleErrors: string[] = [];
    const failedApiRequests: string[] = [];

    page.on('console', msg => {
      if (msg.type() === 'error') consoleErrors.push(msg.text());
    });
    page.on('response', res => {
      if (res.url().includes('/api/') && res.status() >= 500) {
        failedApiRequests.push(`${res.status()} ${res.url()}`);
      }
    });

    await page.setViewportSize({ width: 1280, height: 800 });

    // 1. Login
    await page.goto('/login');
    await page.locator('input[type="email"]').fill(STUDENT_EMAIL);
    await page.locator('input[type="password"]').fill(STUDENT_PASSWORD);
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await page.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    // 2. Verify clean 7-item main nav (NO Support, NO legacy Discovery/Matches)
    await expect(page.getByTestId('nav-profile')).toContainText('Your Profile');
    await expect(page.getByTestId('nav-assessment-v2')).toContainText('Discover Yourself');
    await expect(page.getByTestId('nav-evidence')).toContainText('Your Skills');
    await expect(page.getByTestId('nav-guidance')).toContainText('Explore Careers');
    await expect(page.getByTestId('nav-target-selection')).toContainText('Your Career Goal');
    await expect(page.getByTestId('nav-skill-gap')).toContainText('Your Progress');
    await expect(page.getByTestId('nav-roadmap')).toContainText('Learning Plan');
    await expect(page.locator('header').getByRole('button', { name: /Support/i })).toHaveCount(0);

    // 3. Profile
    await page.getByTestId('nav-profile').click();
    await page.waitForLoadState('networkidle');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '01_profile.png'), fullPage: false });

    // 4. Explore Careers -> Update My Results -> Two Separate Views -> Top 3 + Show 5 more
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
    const evals = await evalResp.json();
    expect(evals.length).toBeGreaterThanOrEqual(8);

    // Two-dimension overview cards visible, 2x2 plot collapsed
    await expect(page.getByTestId('guidance-dimensions-overview')).toBeVisible();
    await expect(page.getByTestId('guidance-comparison-table').locator('tbody tr')).toHaveCount(3);
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '02_guidance.png'), fullPage: false });

    await page.getByTestId('show-more-careers-btn').click();
    await expect(page.getByTestId('guidance-comparison-table').locator('tbody tr')).toHaveCount(8);

    // 5. Set as Goal (pick first enabled Set as Goal button so reruns are always deterministic) -> AUTOMATIC redirect to Your Career Goal
    const enabledSetBtn = page.locator('[data-testid^="set-target-"]:not([disabled])').first();
    const targetTestId = (await enabledSetBtn.getAttribute('data-testid')) || '';
    const pickedCareerId = targetTestId.replace('set-target-', '');
    const targetCareer = evals.find((e: { careerId: string }) => e.careerId === pickedCareerId) || evals[0];
    const [targetResp] = await Promise.all([
      page.waitForResponse(
        res => res.url().includes('/api/user/target-career') && res.request().method() === 'PUT',
        { timeout: 15_000 }
      ),
      enabledSetBtn.click(),
    ]);
    expect(targetResp.ok()).toBeTruthy();

    await expect(page.getByTestId('target-selection-page')).toBeVisible();
    await expect(page.getByTestId('target-selection-page')).toContainText(targetCareer.careerTitle);
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '03_career_goal.png'), fullPage: false });

    // 6. Your Progress (no green primary buttons!)
    await page.getByTestId('open-gap-analysis-btn').click();
    await expect(page.getByTestId('skill-gap-page')).toBeVisible();
    const continueBtnClass = await page.getByTestId('continue-to-learning-plan-btn').getAttribute('class');
    expect(continueBtnClass).toContain('bg-blue-600');
    expect(continueBtnClass).not.toContain('bg-emerald');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '04_your_progress.png'), fullPage: false });

    // 7. Deep-link from Your Progress -> preselected skill in Your Skills with - / + stepper
    const firstAddBtn = page.locator('[data-testid^="gap-add-evidence-"]').first();
    if (await firstAddBtn.isVisible()) {
      await firstAddBtn.click();
      await expect(page.getByTestId('evidence-v2-page')).toBeVisible();
      await expect(page.getByTestId('career-skills-section')).toBeVisible();
      await expect(page.getByTestId('evidence-form')).toBeVisible();
      await expect(page.getByTestId('selected-skill-level')).toBeVisible();
      await page.getByTestId('level-plus-btn').click();
      await expect(page.getByTestId('selected-skill-level')).toContainText('3 / 5');
      await page.getByTestId('level-minus-btn').click();
      await expect(page.getByTestId('selected-skill-level')).toContainText('2 / 5');
      await page.screenshot({ path: path.join(SCREENSHOT_DIR, '05_evidence_career_aware.png'), fullPage: false });
    }

    // 8. Mobile responsive check (390px)
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto('/guidance');
    await expect(page.getByTestId('guidance-v2-page')).toBeVisible();
    const hasOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth + 2
    );
    expect(hasOverflow).toBeFalsy();
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '06_guidance_mobile.png'), fullPage: false });

    expect(failedApiRequests).toEqual([]);
    const unexpectedConsoleErrors = consoleErrors.filter(
      e =>
        !e.includes('favicon') &&
        !e.includes('status of 404 (Not Found)') &&
        !e.includes('[vite]') &&
        !e.toLowerCase().includes('websocket')
    );
    expect(unexpectedConsoleErrors).toEqual([]);
  });
});
