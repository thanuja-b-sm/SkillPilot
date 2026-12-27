import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const currentDir = dirname(fileURLToPath(import.meta.url));
const ingestionPath = resolve(currentDir, '../features/admin/workspaces/DataIngestionCenterWorkspace.tsx');
const overviewPath = resolve(currentDir, '../features/admin/workspaces/AdminOverviewWorkspace.tsx');

const ingestionSrc = readFileSync(ingestionPath, 'utf-8');
const overviewSrc = readFileSync(overviewPath, 'utf-8');

describe('Phase 4 Checkpoint D.1: Admin UI Consistency (P4-D7–D10)', () => {
  it('P4-D7: handlePublish refreshes staged records, sources, careers, and overview only on success', () => {
    const startIdx = ingestionSrc.indexOf('const handlePublish = async () =>');
    const endIdx = ingestionSrc.indexOf('// Unified Release Import Preview');
    assert.ok(startIdx > -1, 'handlePublish should exist');
    assert.ok(endIdx > startIdx, 'end boundary after handlePublish should exist');

    const fnBody = ingestionSrc.slice(startIdx, endIdx);
    const [tryPart, catchAndFinally = ''] = fnBody.split('} catch (');

    assert.ok(tryPart.includes('loadStagedRecords()'));
    assert.ok(tryPart.includes('loadSources()'));
    assert.ok(tryPart.includes('adminCenter?.refreshCareers?.()'));
    assert.ok(tryPart.includes('adminCenter?.refreshOverview?.()'));

    assert.ok(!catchAndFinally.includes('refreshCareers'));
    assert.ok(!catchAndFinally.includes('refreshOverview'));
    assert.ok(!catchAndFinally.includes('loadStagedRecords'));
  });

  it('P4-D8: AdminOverviewWorkspace does not hardcode golden-2026.10 fallback', () => {
    assert.ok(!overviewSrc.includes('golden-2026.10'));
    assert.ok(overviewSrc.includes("systemHealth?.activeDatasetVersion || 'Unavailable'"));
    assert.ok(overviewSrc.includes("systemHealth?.activeDatasetVersion ? 'ACTIVE' : 'UNAVAILABLE'"));
  });

  it('P4-D9: DataIngestionCenterWorkspace does not fall back to HIGH confidence', () => {
    assert.ok(!ingestionSrc.includes("|| 'HIGH'"));
    assert.ok(ingestionSrc.includes('Confidence unavailable'));
  });

  it('P4-D10: BLS version placeholder replaces legacy DCS/LFS wording with OEWS/Projections releases', () => {
    assert.ok(!ingestionSrc.includes('LFS-2026-Q2'));
    assert.ok(ingestionSrc.includes('OEWS-2025-MAY'));
    assert.ok(ingestionSrc.includes('EP-2025-2035'));
  });
});
