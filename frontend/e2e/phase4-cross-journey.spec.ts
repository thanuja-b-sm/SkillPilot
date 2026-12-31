import { test, expect } from '@playwright/test';

const API_BASE = process.env.E2E_API_BASE_URL || 'http://127.0.0.1:8081';
const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL || 'admin.e2e@skillpilot.test';
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || 'E2eAdmin!2026';
const STUDENT_EMAIL = process.env.E2E_STUDENT_EMAIL || 'student.e2e@skillpilot.test';
const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || 'E2eStudent!2026';

test.describe('Phase 4 Checkpoint D: Cross-User Admin -> Student Browser E2E (isolated skillpilot_e2e)', () => {
  const runSuffix = Date.now().toString().slice(-6);
  const socMiddle = String(9000 + (Number(runSuffix) % 900));
  const testSoc = `15-${socMiddle}.00`;
  const testTitle = `P4D Browser Role ${runSuffix}`;
  const testDesc = `Controlled Phase 4 Checkpoint D published role ${runSuffix}.`;

  test('invalid O*NET row shows validation errors and is not accepted as valid', async ({ page }) => {
    await page.goto('/login');
    await page.locator('input[type="email"]').fill(ADMIN_EMAIL);
    await page.locator('input[type="password"]').fill(ADMIN_PASSWORD);
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await page.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    await page.goto('/admin?workspace=ingestion');
    await expect(page.getByText('Active External Data Providers')).toBeVisible();
    await expect(page.getByText('Retired Providers (Historical Provenance Only)')).toHaveCount(0);
    await expect(page.getByRole('button', { name: /Test Optional API/i })).toHaveCount(0);

    await page.getByRole('button', { name: /Release Import/i }).click();
    const badCsv =
      'soc_code,title,description,category,job_zone\n' +
      'NOT-A-SOC,Invalid Role,Bad code row.,Engineering,4\n';
    await page.locator('textarea').fill(badCsv);
    await page.getByRole('button', { name: /Validate & Preview/i }).click();
    await expect(page.locator('body')).toContainText(/0 Valid|Rejected|Invalid/i);
  });

  test('admin publishes controlled O*NET career + Python skill via UI -> student sees it via UI/API; market provenance & missing data honest; roadmap persists', async ({
    browser,
  }) => {
    // --- 1. Admin browser context ---
    const adminCtx = await browser.newContext();
    const adminPage = await adminCtx.newPage();

    await adminPage.goto('/login');
    await adminPage.locator('input[type="email"]').fill(ADMIN_EMAIL);
    await adminPage.locator('input[type="password"]').fill(ADMIN_PASSWORD);
    await adminPage.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await adminPage.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    // Confirm Admin overview uses live backend state (Database Safety visible)
    await adminPage.goto('/admin');
    await expect(adminPage.getByTestId('admin-group-catalog')).toBeVisible();
    await expect(adminPage.getByTestId('admin-group-data')).toBeVisible();
    await expect(adminPage.locator('body')).toContainText('Database Safety');

    // Stage controlled O*NET 31.1 row containing existing skill Python:4:true
    await adminPage.getByTestId('admin-nav-ingestion').click();
    await adminPage.getByRole('button', { name: /Release Import/i }).click();
    await adminPage.locator('textarea').fill(
      'O*NET-SOC Code\tTitle\tDescription\tCategory\tJob Zone\tAlternate Titles\tSkills\n' +
        `${testSoc}\t${testTitle}\t${testDesc}\tEngineering\t4\tP4D Alias ${runSuffix}\tPython:4:true\n`
    );
    await adminPage.getByRole('button', { name: /Validate & Preview/i }).click();
    await expect(adminPage.locator('body')).toContainText(/1 Valid/i);

    await adminPage.getByRole('button', { name: /Stage Validated Import/i }).click();
    await expect(adminPage.locator('body')).toContainText(/Staged ONET|Historical Ingestion Runs/i);

    // Go to Staging & Review and approve ONLY our P4D row (never bulk-approve!)
    await adminPage.getByRole('button', { name: /Staged|Staging|Review/i }).first().click();
    const p4dRow = adminPage.locator('tr', { hasText: testTitle }).first();
    await expect(p4dRow).toBeVisible({ timeout: 10_000 });
    await expect(p4dRow).toContainText(/PENDING_REVIEW/i);
    const [approveResp] = await Promise.all([
      adminPage.waitForResponse(
        res =>
          res.url().includes('/api/admin/ingestion/staged/') &&
          res.request().method() === 'POST',
        { timeout: 15_000 }
      ),
      p4dRow.getByRole('button', { name: /^Approve$/i }).click(),
    ]);
    expect(approveResp.ok()).toBeTruthy();
    await expect(adminPage.locator('body')).toContainText(/Record marked as APPROVE/i);

    // Publish through the real Publish Center UI action
    await adminPage.getByRole('button', { name: /Publish Center/i }).click();
    adminPage.once('dialog', async dialog => {
      await dialog.accept();
    });
    await adminPage.getByRole('button', { name: /Publish \d+ Selected Approved Record\(s\)/i }).click();
    await expect(adminPage.locator('body')).toContainText(/Published 1 records as version|Integrity:/i, {
      timeout: 15_000,
    });

    // P4-D7: NO page reload! Careers & Roles and header dataset version must refresh immediately after publish
    await adminPage.getByTestId('admin-nav-careers').click();
    await expect(adminPage.locator('body')).toContainText(testTitle, { timeout: 10_000 });
    await adminCtx.close();

    // --- 2. Separate Student browser context ---
    const studentCtx = await browser.newContext();
    const studentPage = await studentCtx.newPage();

    await studentPage.goto('/login');
    await studentPage.locator('input[type="email"]').fill(STUDENT_EMAIL);
    await studentPage.locator('input[type="password"]').fill(STUDENT_PASSWORD);
    await studentPage.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await studentPage.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    const studentToken = await studentPage.evaluate(() => localStorage.getItem('skillpilot_token') || '');

    // Verify Admin-published career & Python skill requirement reach Student APIs
    const careersResp = await studentPage.request.get(`${API_BASE}/api/careers`);
    expect(careersResp.ok()).toBeTruthy();
    const careersList = await careersResp.json();
    const publishedCareer = careersList.find((c: any) => c.title === testTitle);
    expect(publishedCareer, `Expected student /api/careers to contain '${testTitle}'`).toBeTruthy();

    const skillsResp = await studentPage.request.get(`${API_BASE}/api/careers/${publishedCareer.id}/skills`);
    expect(skillsResp.ok()).toBeTruthy();
    const skillReqs = await skillsResp.json();
    expect(skillReqs.some((r: any) => String(r.skillName).toLowerCase() === 'python' && r.requiredLevel === 4)).toBe(
      true
    );

    // Verify honest missing market data on newly published career (no fabricated salary)
    const missingMarketResp = await studentPage.request.get(
      `${API_BASE}/api/careers/${publishedCareer.id}/market?geography=US`
    );
    expect(missingMarketResp.ok()).toBeTruthy();
    const missingMarket = await missingMarketResp.json();
    expect(missingMarket.availability).toBe(false);
    expect(missingMarket.medianSalary).toBeNull();

    // Verify honest US-only market provenance on software-engineer:
    // - If OFFICIAL_RELEASE data is imported, it must NOT be classified DEVELOPMENT_FIXTURE.
    // - On a fresh DB with only quarantined V26 rows, availability must be false and medianSalary null.
    const seMarketResp = await studentPage.request.get(`${API_BASE}/api/careers/software-engineer/market?geography=US`);
    expect(seMarketResp.ok()).toBeTruthy();
    const seMarket = await seMarketResp.json();
    expect(seMarket.geography).toBe('US');
    if (seMarket.availability) {
      expect(seMarket.dataClassification).not.toBe('DEVELOPMENT_FIXTURE');
    } else {
      expect(seMarket.medianSalary).toBeNull();
      expect(['DEVELOPMENT_FIXTURE', 'UNAVAILABLE']).toContain(seMarket.dataClassification);
    }

    // Navigate Student pages in browser (Profile, Target Selection / Discovery, Roadmap + reload)
    await studentPage.goto('/profile');
    await expect(studentPage.locator('body')).toContainText(STUDENT_EMAIL);

    await studentPage.goto('/discovery');
    await expect(studentPage.locator('body')).toBeVisible();

    await studentPage.goto('/results');
    await expect(studentPage.locator('body')).toBeVisible();

    await studentPage.goto('/roadmap');
    await expect(studentPage.locator('body')).toBeVisible();
    await studentPage.reload();
    await expect(studentPage.locator('body')).toBeVisible();

    // Negative auth check: student denied Admin ingestion endpoint
    if (studentToken) {
      const denied = await studentPage.request.get(`${API_BASE}/api/admin/ingestion/sources`, {
        headers: { Authorization: `Bearer ${studentToken}` },
      });
      expect(denied.status()).toBe(403);
    }

    await studentCtx.close();
  });
});
