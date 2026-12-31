import { test, expect } from '@playwright/test';

const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL || 'admin.e2e@skillpilot.test';
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || 'E2eAdmin!2026';
const STUDENT_EMAIL = process.env.E2E_STUDENT_EMAIL || 'student.e2e@skillpilot.test';
const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || 'E2eStudent!2026';

test.describe('Phase 3: Progressive Assessment, Skill Evidence & Admin Verification E2E', () => {
  test('student completes consent -> L1 -> profile -> evidence CRUD -> admin verifies -> responsive check', async ({
    browser,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    const evidenceTitle = `P3 E2E Project ${suffix}`;

    // --- 1. Sign in as pre-verified isolated E2E student ---
    const studentCtx = await browser.newContext({ viewport: { width: 1280, height: 800 } });
    const studentPage = await studentCtx.newPage();

    await studentPage.goto('/login');
    await studentPage.locator('input[type="email"]').fill(STUDENT_EMAIL);
    await studentPage.locator('input[type="password"]').fill(STUDENT_PASSWORD);
    await studentPage.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await studentPage.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    // --- 2. Open /assessment-v2 and verify informed consent gate ---
    await studentPage.goto('/assessment-v2');
    await expect(studentPage.getByTestId('assessment-v2-page')).toBeVisible();
    await expect(studentPage.getByTestId('start-level1-btn')).toBeDisabled();

    await studentPage.getByTestId('assessment-consent-checkbox').check();
    await expect(studentPage.getByTestId('start-level1-btn')).toBeEnabled();

    const [startResp] = await Promise.all([
      studentPage.waitForResponse(
        res => res.url().includes('/api/v2/assessment/sessions') && res.request().method() === 'POST'
      ),
      studentPage.getByTestId('start-level1-btn').click(),
    ]);
    expect(startResp.status()).toBe(201);

    // --- 3. Answer all 24 Level 1 items (verify keyboard/ARIA radiogroup) ---
    await expect(studentPage.getByRole('radiogroup')).toBeVisible();
    for (let i = 0; i < 24; i++) {
      // Alternate values 3 and 4 so top dimensions stay close and invite Level 2
      const val = i % 2 === 0 ? 4 : 3;
      const [saveResp] = await Promise.all([
        studentPage.waitForResponse(
          res => res.url().includes('/responses/') && res.request().method() === 'PUT'
        ),
        studentPage.getByTestId(`option-value-${val}`).click(),
      ]);
      expect(saveResp.ok()).toBeTruthy();

      if (i < 23) {
        await studentPage.getByTestId('next-item-btn').click();
      }
    }

    // Complete Level 1
    const [completeResp] = await Promise.all([
      studentPage.waitForResponse(
        res => res.url().includes('/complete') && res.request().method() === 'POST'
      ),
      studentPage.getByTestId('complete-session-btn').click(),
    ]);
    expect(completeResp.ok()).toBeTruthy();
    const completeJson = await completeResp.json();

    // Wait deterministically based on backend recommendation
    if (completeJson?.profile?.level2Recommendation?.recommended) {
      await expect(studentPage.getByTestId('level2-invitation-card')).toBeVisible({ timeout: 10_000 });
      await studentPage.getByTestId('skip-level2-btn').click();
    }
    await expect(studentPage.getByTestId('exploratory-profile-view')).toBeVisible({ timeout: 10_000 });
    await expect(studentPage.getByTestId('exploratory-profile-view')).toContainText('Exploratory Profile');

    // Responsive checks on profile view: tablet & mobile
    for (const vp of [
      { width: 768, height: 1024 },
      { width: 390, height: 844 },
    ]) {
      await studentPage.setViewportSize(vp);
      const hasOverflow = await studentPage.evaluate(
        () => document.documentElement.scrollWidth > window.innerWidth + 2
      );
      expect(hasOverflow).toBeFalsy();
    }
    await studentPage.setViewportSize({ width: 1280, height: 800 });

    // --- 4. Level 3 Skill Evidence Manager: create evidence ---
    await studentPage.getByTestId('goto-evidence-btn').click();
    await expect(studentPage.getByTestId('evidence-v2-page')).toBeVisible();
    await studentPage.getByTestId('add-evidence-btn').click();
    await expect(studentPage.getByTestId('evidence-form')).toBeVisible();

    await expect(studentPage.getByTestId('evidence-skill-select').locator('option', { hasText: 'Python' })).toHaveCount(1, { timeout: 10_000 });
    await studentPage.getByTestId('evidence-skill-select').selectOption({ label: 'Python' });
    await studentPage.getByTestId('evidence-title-input').fill(evidenceTitle);
    await studentPage.getByTestId('evidence-source-select').selectOption('PROJECT');
    await studentPage.getByRole('button', { name: /Leave unrated/i }).click(); // Unassessed (NULL)
    await expect(studentPage.getByTestId('selected-skill-level')).toHaveText('—');
    await studentPage.getByTestId('evidence-url-input').fill('https://github.com/example/p3-project');

    const [evCreateResp] = await Promise.all([
      studentPage.waitForResponse(
        res => res.url().endsWith('/api/v2/evidence') && res.request().method() === 'POST'
      ),
      studentPage.getByTestId('save-evidence-btn').click(),
    ]);
    expect(evCreateResp.status()).toBe(201);
    const createdEv = await evCreateResp.json();

    const evCard = studentPage.getByTestId(`evidence-card-${createdEv.id}`);
    await expect(evCard).toBeVisible();
    await expect(evCard).toContainText('Skill Level: Unassessed');
    await expect(evCard).toContainText('Source: Project');
    await expect(evCard).toContainText('Evidence Status: Unverified');

    // --- 5. Admin verifies evidence in /admin/evidence ---
    const adminCtx = await browser.newContext({
      viewport: { width: 1280, height: 800 },
      baseURL: process.env.E2E_BASE_URL || 'http://127.0.0.1:3000',
    });
    const adminPage = await adminCtx.newPage();

    await adminPage.goto('/login');
    await adminPage.locator('input[type="email"]').fill(ADMIN_EMAIL);
    await adminPage.locator('input[type="password"]').fill(ADMIN_PASSWORD);
    await adminPage.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await adminPage.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    await adminPage.goto('/admin/evidence');
    await expect(adminPage.getByTestId('admin-evidence-workspace')).toBeVisible();
    await expect(adminPage.getByTestId('admin-evidence-workspace')).toContainText('sp-discovery-v1');

    const adminRow = adminPage.getByTestId(`admin-evidence-row-${createdEv.id}`);
    await expect(adminRow).toBeVisible({ timeout: 10_000 });
    await adminRow.getByRole('button', { name: /Review/i }).click();
    await adminRow.getByTestId('admin-verify-status-select').selectOption('VERIFIED');
    await adminRow.getByTestId('admin-verify-rationale-input').fill('Verified repository link during E2E test.');

    const [verifyResp] = await Promise.all([
      adminPage.waitForResponse(
        res => res.url().includes(`/api/admin/evidence/${createdEv.id}/verify`) && res.request().method() === 'POST'
      ),
      adminRow.getByTestId('admin-verify-submit-btn').click(),
    ]);
    expect(verifyResp.ok()).toBeTruthy();

    // Student reloads evidence page and sees VERIFIED badge
    await studentPage.reload();
    await expect(studentPage.getByTestId(`evidence-card-${createdEv.id}`)).toContainText('Evidence Status: Verified');

    await adminCtx.close();
    await studentCtx.close();
  });
});
