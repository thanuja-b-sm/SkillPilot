import React, { Suspense, lazy, useEffect, useState } from 'react';
import { useApp } from '../context/AppContext';
import { useAdminCenter } from '../features/admin/hooks/useAdminCenter';
import { AdminShell } from '../features/admin/components/AdminShell';
import {
  AdminWorkspaceKey,
  DEFAULT_ADMIN_WORKSPACE,
  getAdminWorkspacePath,
  isAdminWorkspaceKey,
  parseAdminWorkspaceFromLocation,
} from '../features/admin/routing';
import { Loader2, ShieldAlert } from 'lucide-react';

const AdminOverviewWorkspace = lazy(() =>
  import('../features/admin/workspaces/AdminOverviewWorkspace').then(m => ({ default: m.AdminOverviewWorkspace }))
);
const CareerWorkspace = lazy(() =>
  import('../features/admin/workspaces/CareerWorkspace').then(m => ({ default: m.CareerWorkspace }))
);
const SkillWorkspace = lazy(() =>
  import('../features/admin/workspaces/SkillWorkspace').then(m => ({ default: m.SkillWorkspace }))
);
const AssessmentWorkspace = lazy(() =>
  import('../features/admin/workspaces/AssessmentWorkspace').then(m => ({ default: m.AssessmentWorkspace }))
);
const AdminEvidenceQueueWorkspace = lazy(() =>
  import('../features/assessment-v2/AdminEvidenceQueueWorkspace').then(m => ({ default: m.AdminEvidenceQueueWorkspace }))
);
const LearningResourcesWorkspace = lazy(() =>
  import('../features/admin/workspaces/LearningResourcesWorkspace').then(m => ({ default: m.LearningResourcesWorkspace }))
);
const UserDirectoryWorkspace = lazy(() =>
  import('../features/admin/workspaces/UserDirectoryWorkspace').then(m => ({ default: m.UserDirectoryWorkspace }))
);
const SupportQueueWorkspace = lazy(() =>
  import('../features/admin/workspaces/SupportQueueWorkspace').then(m => ({ default: m.SupportQueueWorkspace }))
);
const AdminGuidanceConfigWorkspace = lazy(() =>
  import('../features/admin/workspaces/AdminGuidanceConfigWorkspace').then(m => ({ default: m.AdminGuidanceConfigWorkspace }))
);
const DatasetIntegrityWorkspace = lazy(() =>
  import('../features/admin/workspaces/DatasetIntegrityWorkspace').then(m => ({ default: m.DatasetIntegrityWorkspace }))
);
const SystemOperationsWorkspace = lazy(() =>
  import('../features/admin/workspaces/SystemOperationsWorkspace').then(m => ({ default: m.SystemOperationsWorkspace }))
);
const AdminAuditWorkspace = lazy(() =>
  import('../features/admin/workspaces/AdminAuditWorkspace').then(m => ({ default: m.AdminAuditWorkspace }))
);
const DataIngestionCenterWorkspace = lazy(() =>
  import('../features/admin/workspaces/DataIngestionCenterWorkspace').then(m => ({ default: m.DataIngestionCenterWorkspace }))
);
const AiControlWorkspace = lazy(() =>
  import('../features/admin/workspaces/AiControlWorkspace').then(m => ({ default: m.AiControlWorkspace }))
);
const ProductAnalyticsWorkspace = lazy(() =>
  import('../features/admin/workspaces/ProductAnalyticsWorkspace').then(m => ({ default: m.ProductAnalyticsWorkspace }))
);

function readWorkspaceFromUrl(): AdminWorkspaceKey {
  if (typeof window === 'undefined') return DEFAULT_ADMIN_WORKSPACE;
  const parsed = parseAdminWorkspaceFromLocation(window.location.pathname, window.location.search);
  return parsed ? parsed.workspace : DEFAULT_ADMIN_WORKSPACE;
}

const WorkspaceFallback: React.FC = () => (
  <div className="py-16 flex items-center justify-center gap-2 text-xs text-slate-400">
    <Loader2 className="w-4 h-4 animate-spin text-indigo-400" />
    <span>Loading workspace...</span>
  </div>
);

export const AdminDashboardPage: React.FC = () => {
  const { navigateTo } = useApp();
  const adminCenter = useAdminCenter();
  const [activeWorkspace, setActiveWorkspace] = useState<AdminWorkspaceKey>(() => readWorkspaceFromUrl());

  // Normalize /admin, legacy ?workspace=..., or unknown /admin/* URLs to canonical /admin/<workspace>
  useEffect(() => {
    if (typeof window === 'undefined') return;
    const parsed = parseAdminWorkspaceFromLocation(window.location.pathname, window.location.search);
    if (parsed && parsed.shouldReplace) {
      window.history.replaceState(
        { page: 'admin', workspace: parsed.workspace },
        '',
        parsed.canonicalPath
      );
      setActiveWorkspace(parsed.workspace);
    }
  }, []);

  const handleSelectWorkspace = (ws: AdminWorkspaceKey) => {
    if (!isAdminWorkspaceKey(ws)) return;
    setActiveWorkspace(ws);
    if (typeof window !== 'undefined') {
      const targetPath = getAdminWorkspacePath(ws);
      if (window.location.pathname !== targetPath || window.location.search) {
        window.history.pushState({ page: 'admin', workspace: ws }, '', targetPath);
      }
    }
  };

  useEffect(() => {
    const onPopState = (event: PopStateEvent) => {
      const parsed = parseAdminWorkspaceFromLocation(window.location.pathname, window.location.search);
      if (parsed) {
        setActiveWorkspace(parsed.workspace);
        return;
      }
      const stateWs = event.state?.workspace;
      if (isAdminWorkspaceKey(stateWs)) {
        setActiveWorkspace(stateWs);
      }
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  const { isAdmin } = adminCenter;

  if (!isAdmin) {
    return (
      <div className="w-screen h-screen bg-slate-950 flex items-center justify-center p-4">
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-8 max-w-md w-full text-center space-y-4 shadow-2xl">
          <div className="w-14 h-14 rounded-2xl bg-rose-950/60 border border-rose-800/80 text-rose-500 flex items-center justify-center mx-auto">
            <ShieldAlert className="w-7 h-7" />
          </div>
          <h2 className="text-lg font-bold text-white">Administrative Access Required</h2>
          <p className="text-xs text-slate-400 leading-relaxed">
            You must be authenticated with active administrative privileges (ROLE_ADMIN) to enter the SkillPilot Platform Control Center.
          </p>
          <div className="pt-2">
            <button
              onClick={() => navigateTo('login')}
              className="w-full py-2.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl text-xs font-bold transition shadow-xs cursor-pointer"
            >
              Sign In with Administrator Account
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <AdminShell
      activeWorkspace={activeWorkspace}
      onSelectWorkspace={handleSelectWorkspace}
      adminCenter={adminCenter}
    >
      <Suspense fallback={<WorkspaceFallback />}>
        {activeWorkspace === 'overview' && (
          <AdminOverviewWorkspace
            adminCenter={adminCenter}
            onNavigate={(ws) => handleSelectWorkspace(ws as AdminWorkspaceKey)}
          />
        )}
        {activeWorkspace === 'analytics' && <ProductAnalyticsWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'guidance-config' && <AdminGuidanceConfigWorkspace />}
        {activeWorkspace === 'ai' && <AiControlWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'assessment' && (
          <AssessmentWorkspace onNavigate={(ws) => handleSelectWorkspace(ws as AdminWorkspaceKey)} />
        )}
        {activeWorkspace === 'evidence' && <AdminEvidenceQueueWorkspace />}
        {activeWorkspace === 'resources' && <LearningResourcesWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'users' && <UserDirectoryWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'support' && <SupportQueueWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'operations' && <SystemOperationsWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'audit' && <AdminAuditWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'careers' && <CareerWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'skills' && <SkillWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'integrity' && <DatasetIntegrityWorkspace adminCenter={adminCenter} />}
        {activeWorkspace === 'ingestion' && <DataIngestionCenterWorkspace adminCenter={adminCenter} />}
      </Suspense>
    </AdminShell>
  );
};
