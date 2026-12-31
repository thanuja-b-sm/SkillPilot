import { test, expect } from '@playwright/test';

const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL || 'admin.e2e@skillpilot.test';
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || 'E2eAdmin!2026';

test.describe('Admin 4-Group Redesign & Data E2E Journey (isolated e2e DB)', () => {
  test('admin navigates 4 groups, deep-links ingestion, tests O*NET/DCS, and checks ops/backups', async ({ page }) => {
    await page.goto('/login');
    await page.locator('input[type="email"]').fill(ADMIN_EMAIL);
    await page.locator('input[type="password"]').fill(ADMIN_PASSWORD);
    await page.getByRole('main').getByRole('button', { name: /sign in|log in/i }).click();
    await page.waitForURL(url => !url.pathname.includes('/login'), { timeout: 15_000 });

    await page.goto('/admin');
    await expect(page.getByTestId('admin-group-catalog')).toBeVisible();
    await expect(page.getByTestId('admin-group-data')).toBeVisible();
    await expect(page.getByTestId('admin-group-operations')).toBeVisible();
    await expect(page.getByTestId('admin-group-intelligence')).toBeVisible();
    await expect(page.locator('body')).toContainText('Database Safety');

    // Deep-link reload to Data Ingestion
    await page.getByTestId('admin-nav-ingestion').click();
    await expect(page).toHaveURL(/\/admin\/ingestion$/);
    await page.reload();
    await expect(page).toHaveURL(/\/admin\/ingestion$/);
    await expect(page.getByText('Active External Data Providers')).toBeVisible();
    await expect(page.getByText('Retired Providers (Historical Provenance Only)')).toHaveCount(0);
    await expect(page.getByRole('button', { name: /Test Optional API/i })).toHaveCount(0);

    // Preview O*NET development fixture (read-only)
    await page.getByRole('button', { name: /Release Import/i }).click();
    await page.getByRole('checkbox').check(); // Dev Fixture
    const onetCsv =
      'soc_code,title,description,category,job_zone\n' +
      '15-9999.01,E2E Browser Role,Synthetic E2E fixture role.,Engineering,4\n';
    await page.locator('textarea').fill(onetCsv);
    await page.getByRole('button', { name: /Validate & Preview/i }).click();
    await expect(page.locator('body')).toContainText(/1 Valid|Preview complete/i);

    // Stage validated O*NET fixture
    await page.getByRole('button', { name: /Stage Validated Import/i }).click();
    await expect(page.locator('body')).toContainText(/Staged ONET|Historical Ingestion Runs/i);

    // Database Safety & Backups in Operations
    await page.getByTestId('admin-nav-operations').click();
    await expect(page.getByText('Database Safety & Migration Compatibility')).toBeVisible();
    await expect(page.locator('body')).toContainText('UP_TO_DATE');
    await page.getByRole('button', { name: /Database Backups/i }).click();
    await expect(page.getByText('Database Backup Center')).toBeVisible();

    // Support Queue & Audit Trail
    await page.getByTestId('admin-nav-support').click();
    await expect(page.locator('body')).toContainText(/support/i);
    await page.getByTestId('admin-nav-audit').click();
    await expect(page.locator('body')).toContainText(/DATA_IMPORT_STAGE|Audit/i);
  });
});
