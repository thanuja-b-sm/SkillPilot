export type AdminWorkspaceKey =
  | 'overview'
  | 'analytics'
  | 'guidance-config'
  | 'ai'
  | 'assessment'
  | 'evidence'
  | 'resources'
  | 'users'
  | 'support'
  | 'operations'
  | 'audit'
  | 'careers'
  | 'skills'
  | 'integrity'
  | 'ingestion';

export const ADMIN_WORKSPACE_KEYS: readonly AdminWorkspaceKey[] = [
  'careers', 'skills', 'assessment', 'evidence', 'resources',
  'ingestion', 'integrity',
  'overview', 'users', 'support', 'operations', 'audit',
  'analytics', 'guidance-config', 'ai',
];

export const DEFAULT_ADMIN_WORKSPACE: AdminWorkspaceKey = 'overview';

export function isAdminWorkspaceKey(value: string | null | undefined): value is AdminWorkspaceKey {
  if (!value) return false;
  return (ADMIN_WORKSPACE_KEYS as readonly string[]).includes(value);
}

export function getAdminWorkspacePath(workspace: AdminWorkspaceKey): string {
  return `/admin/${workspace}`;
}

export interface ParsedAdminLocation {
  workspace: AdminWorkspaceKey;
  canonicalPath: string;
  shouldReplace: boolean;
}

/**
 * Parses an /admin or /admin/* browser location into a canonical workspace route.
 * Returns null if the pathname is outside the /admin section.
 *
 * - /admin/careers            -> { workspace: 'careers', canonicalPath: '/admin/careers', shouldReplace: false }
 * - /admin                    -> { workspace: 'overview', canonicalPath: '/admin/overview', shouldReplace: true }
 * - /admin?workspace=skills   -> { workspace: 'skills', canonicalPath: '/admin/skills', shouldReplace: true }
 * - /admin/unknown            -> { workspace: 'overview', canonicalPath: '/admin/overview', shouldReplace: true }
 */
export function parseAdminWorkspaceFromLocation(
  pathname: string,
  search = ''
): ParsedAdminLocation | null {
  const trimmed = (pathname || '').trim().toLowerCase();
  const normalized = trimmed.replace(/\/+$/, '') || '/';

  if (normalized === '/admin') {
    const queryWorkspace = search ? new URLSearchParams(search).get('workspace')?.trim().toLowerCase() : null;
    const workspace = isAdminWorkspaceKey(queryWorkspace) ? queryWorkspace : DEFAULT_ADMIN_WORKSPACE;
    return {
      workspace,
      canonicalPath: getAdminWorkspacePath(workspace),
      shouldReplace: true,
    };
  }

  if (!normalized.startsWith('/admin/')) {
    return null;
  }

  const remainder = normalized.slice('/admin/'.length);
  if (!remainder.includes('/') && isAdminWorkspaceKey(remainder)) {
    const canonicalPath = getAdminWorkspacePath(remainder);
    return {
      workspace: remainder,
      canonicalPath,
      shouldReplace: pathname !== canonicalPath || Boolean(search),
    };
  }

  return {
    workspace: DEFAULT_ADMIN_WORKSPACE,
    canonicalPath: getAdminWorkspacePath(DEFAULT_ADMIN_WORKSPACE),
    shouldReplace: true,
  };
}
