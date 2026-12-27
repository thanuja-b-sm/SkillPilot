import { test, expect } from '@playwright/test';

const API_BASE = process.env.E2E_API_BASE_URL || 'http://127.0.0.1:8080';
const STUDENT_EMAIL = process.env.E2E_STUDENT_EMAIL || 'student.e2e@skillpilot.test';
const STUDENT_B_EMAIL = process.env.E2E_STUDENT_B_EMAIL || 'student.b.e2e@skillpilot.test';
const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || 'E2eStudent!2026';
const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL || 'admin.e2e@skillpilot.test';
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || 'E2eAdmin!2026';

test.describe('Backend Authorization & Retired-Provider Enforcement', () => {
  test('anonymous blocked, student forbidden on admin/backup/ingestion, retired return 410', async ({ request }) => {
    // 1. Anonymous access to admin endpoints returns 401
    const anonDbSafety = await request.get(`${API_BASE}/api/admin/operations/database-safety`);
    expect(anonDbSafety.status()).toBe(401);

    // 2. Login as Student A and Student B
    const loginA = await request.post(`${API_BASE}/api/auth/login`, {
      data: { email: STUDENT_EMAIL, password: STUDENT_PASSWORD },
    });
    expect(loginA.ok()).toBeTruthy();
    const tokenA = (await loginA.json()).token;

    const loginB = await request.post(`${API_BASE}/api/auth/login`, {
      data: { email: STUDENT_B_EMAIL, password: STUDENT_PASSWORD },
    });
    expect(loginB.ok()).toBeTruthy();
    const tokenB = (await loginB.json()).token;

    // 3. Student cannot invoke admin endpoints
    for (const path of [
      '/api/admin/operations/database-safety',
      '/api/admin/operations/backups',
      '/api/admin/ingestion/sources',
      '/api/admin/users',
    ]) {
      const res = await request.get(`${API_BASE}${path}`, {
        headers: { Authorization: `Bearer ${tokenA}` },
      });
      expect(res.status(), `Expected 403 for student on ${path}`).toBe(403);
    }

    // 4. Student A creates support ticket; Student B cannot read it
    const createTicket = await request.post(`${API_BASE}/api/support/tickets`, {
      headers: { Authorization: `Bearer ${tokenA}` },
      data: { subject: 'E2E Isolation Ticket', category: 'TECHNICAL', message: 'Private student A issue' },
    });
    if (createTicket.ok()) {
      const ticketId = (await createTicket.json()).id;
      const readByB = await request.get(`${API_BASE}/api/support/tickets/${ticketId}`, {
        headers: { Authorization: `Bearer ${tokenB}` },
      });
      expect([403, 404]).toContain(readByB.status());
    }

    // 5. Admin can access database safety & retired endpoints return 410 Gone
    const loginAdmin = await request.post(`${API_BASE}/api/auth/login`, {
      data: { email: ADMIN_EMAIL, password: ADMIN_PASSWORD },
    });
    expect(loginAdmin.ok()).toBeTruthy();
    const adminToken = (await loginAdmin.json()).token;

    const dbSafety = await request.get(`${API_BASE}/api/admin/operations/database-safety`, {
      headers: { Authorization: `Bearer ${adminToken}` },
    });
    expect(dbSafety.ok()).toBeTruthy();
    const safetyJson = await dbSafety.json();
    expect(safetyJson.compatibilityStatus).toBe('UP_TO_DATE');

    const triggerBls = await request.post(`${API_BASE}/api/admin/ingestion/trigger?source=BLS`, {
      headers: { Authorization: `Bearer ${adminToken}` },
    });
    // BLS is active in Phase 2 for reviewed release-file imports; the generic automated pull trigger remains unimplemented (501).
    expect(triggerBls.status()).toBe(501);

    const testEsco = await request.post(`${API_BASE}/api/admin/ingestion/sources/ESCO/test`, {
      headers: { Authorization: `Bearer ${adminToken}` },
    });
    expect(testEsco.status()).toBe(410);

    // 6. Deferred DCS import is rejected explicitly
    const dcsDeferred = await request.post(
      `${API_BASE}/api/admin/ingestion/imports/preview-text?provider=DCS&sourceVersion=LFS-2026-Q2&developmentFixture=true`,
      {
        headers: { Authorization: `Bearer ${adminToken}`, 'Content-Type': 'text/plain' },
        data: 'career_id,slsco_code,metric_type,value,unit,currency,geography,period_start,period_end\nsoftware-engineer,2512,MEDIAN_SALARY,130000,CURRENCY_ANNUAL,USD,US,2026-01-01,2026-06-30\n',
      }
    );
    expect(dcsDeferred.status()).toBe(400);
    expect((await dcsDeferred.text()).toLowerCase()).toContain('deferred');

    // 7. Active BLS rejects non-US geography (LK)
    const blsBad = await request.post(
      `${API_BASE}/api/admin/ingestion/imports/preview-text?provider=BLS&sourceVersion=OEWS-2025-MAY&developmentFixture=true`,
      {
        headers: { Authorization: `Bearer ${adminToken}`, 'Content-Type': 'text/plain' },
        data: 'career_id,soc_code,metric_type,value,unit,currency,geography,period_start,period_end\nsoftware-engineer,15-1252,MEDIAN_SALARY,130000,CURRENCY_ANNUAL,USD,LK,2025-05-01,2025-05-31\n',
      }
    );
    expect(blsBad.ok()).toBeTruthy();
    const blsJson = await blsBad.json();
    expect(blsJson.valid).toBe(false);
    expect(blsJson.errors[0].field).toBe('geography');
  });
});
