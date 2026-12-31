import test, { describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import {
  ADMIN_WORKSPACE_KEYS,
  DEFAULT_ADMIN_WORKSPACE,
  getAdminWorkspacePath,
  isAdminWorkspaceKey,
  parseAdminWorkspaceFromLocation,
} from '../features/admin/routing';

describe('Admin URL Navigation & Browser History Tests', () => {
  test('All 15 admin workspaces have canonical /admin/<workspace> routes', () => {
    assert.strictEqual(ADMIN_WORKSPACE_KEYS.length, 15);
    for (const key of ADMIN_WORKSPACE_KEYS) {
      const targetPath = getAdminWorkspacePath(key);
      assert.strictEqual(targetPath, `/admin/${key}`);
      const parsed = parseAdminWorkspaceFromLocation(targetPath);
      assert.deepStrictEqual(parsed, {
        workspace: key,
        canonicalPath: `/admin/${key}`,
        shouldReplace: false,
      });
    }
  });

  test('/admin and /admin/ redirect cleanly to /admin/overview', () => {
    assert.deepStrictEqual(parseAdminWorkspaceFromLocation('/admin'), {
      workspace: DEFAULT_ADMIN_WORKSPACE,
      canonicalPath: '/admin/overview',
      shouldReplace: true,
    });
    assert.deepStrictEqual(parseAdminWorkspaceFromLocation('/admin/'), {
      workspace: DEFAULT_ADMIN_WORKSPACE,
      canonicalPath: '/admin/overview',
      shouldReplace: true,
    });
  });

  test('Legacy ?workspace=<valid> query normalizes to canonical path URL', () => {
    assert.deepStrictEqual(parseAdminWorkspaceFromLocation('/admin', '?workspace=guidance-config'), {
      workspace: 'guidance-config',
      canonicalPath: '/admin/guidance-config',
      shouldReplace: true,
    });
    assert.deepStrictEqual(parseAdminWorkspaceFromLocation('/admin', '?workspace=invalid'), {
      workspace: 'overview',
      canonicalPath: '/admin/overview',
      shouldReplace: true,
    });
  });

  test('Unknown or nested /admin/* paths normalize to /admin/overview', () => {
    assert.deepStrictEqual(parseAdminWorkspaceFromLocation('/admin/nonexistent'), {
      workspace: 'overview',
      canonicalPath: '/admin/overview',
      shouldReplace: true,
    });
    assert.deepStrictEqual(parseAdminWorkspaceFromLocation('/admin/careers/extra'), {
      workspace: 'overview',
      canonicalPath: '/admin/overview',
      shouldReplace: true,
    });
    assert.deepStrictEqual(parseAdminWorkspaceFromLocation('/admin/matching'), {
      workspace: 'overview',
      canonicalPath: '/admin/overview',
      shouldReplace: true,
    });
  });

  test('Non-admin paths return null', () => {
    assert.strictEqual(parseAdminWorkspaceFromLocation('/'), null);
    assert.strictEqual(parseAdminWorkspaceFromLocation('/guidance'), null);
    assert.strictEqual(parseAdminWorkspaceFromLocation('/roadmap'), null);
    assert.strictEqual(parseAdminWorkspaceFromLocation('/administrator'), null);
  });

  test('Direct URL open and refresh preserve active workspace', () => {
    const assessmentRefresh = parseAdminWorkspaceFromLocation('/admin/assessment');
    assert.strictEqual(assessmentRefresh?.workspace, 'assessment');
    assert.strictEqual(assessmentRefresh?.shouldReplace, false);

    const guidanceDirect = parseAdminWorkspaceFromLocation('/admin/guidance-config');
    assert.strictEqual(guidanceDirect?.workspace, 'guidance-config');
    assert.strictEqual(guidanceDirect?.shouldReplace, false);
  });

  test('Simulated browser Back/Forward history across Overview -> Careers -> Assessments', () => {
    const stack: string[] = ['/admin/overview'];
    let index = 0;

    const push = (ws: (typeof ADMIN_WORKSPACE_KEYS)[number]) => {
      const target = getAdminWorkspacePath(ws);
      if (stack[index] !== target) {
        stack.splice(index + 1);
        stack.push(target);
        index = stack.length - 1;
      }
    };
    const back = () => {
      if (index > 0) index--;
      return parseAdminWorkspaceFromLocation(stack[index])?.workspace;
    };
    const forward = () => {
      if (index < stack.length - 1) index++;
      return parseAdminWorkspaceFromLocation(stack[index])?.workspace;
    };

    push('careers');
    push('assessment');
    assert.strictEqual(stack[index], '/admin/assessment');
    assert.strictEqual(back(), 'careers');
    assert.strictEqual(back(), 'overview');
    assert.strictEqual(forward(), 'careers');
    assert.strictEqual(forward(), 'assessment');
  });

  test('AdminDashboardPage uses pushState for workspace switches and AppContext recognizes /admin/*', () => {
    const adminPageSrc = fs.readFileSync(
      path.join(process.cwd(), 'src/pages/AdminDashboardPage.tsx'),
      'utf8'
    );
    const appCtxSrc = fs.readFileSync(
      path.join(process.cwd(), 'src/context/AppContext.tsx'),
      'utf8'
    );

    assert.ok(adminPageSrc.includes("window.history.pushState({ page: 'admin', workspace: ws }, '', targetPath)"));
    assert.ok(appCtxSrc.includes("clean === '/admin' || clean.startsWith('/admin/')"));
    assert.strictEqual(isAdminWorkspaceKey('matching'), false);
    assert.strictEqual(isAdminWorkspaceKey('guidance-config'), true);
  });
});
