import React, { useState } from 'react';
import { useApp } from '../context/AppContext';
import { useAdminCenter } from '../features/admin/hooks/useAdminCenter';
import { AdminShell, AdminWorkspaceKey } from '../features/admin/components/AdminShell';
import { ShieldAlert } from 'lucide-react';

// Workspaces
import { AdminOverviewWorkspace } from '../features/admin/workspaces/AdminOverviewWorkspace';
import { CareerWorkspace } from '../features/admin/workspaces/CareerWorkspace';
import { SkillWorkspace } from '../features/admin/workspaces/SkillWorkspace';
import { AssessmentWorkspace } from '../features/admin/workspaces/AssessmentWorkspace';
import { LearningResourcesWorkspace } from '../features/admin/workspaces/LearningResourcesWorkspace';
import { UserDirectoryWorkspace } from '../features/admin/workspaces/UserDirectoryWorkspace';
import { SupportQueueWorkspace } from '../features/admin/workspaces/SupportQueueWorkspace';
import { MatchingConfigWorkspace } from '../features/admin/workspaces/MatchingConfigWorkspace';
import { DatasetIntegrityWorkspace } from '../features/admin/workspaces/DatasetIntegrityWorkspace';
import { SystemOperationsWorkspace } from '../features/admin/workspaces/SystemOperationsWorkspace';
import { AdminAuditWorkspace } from '../features/admin/workspaces/AdminAuditWorkspace';
import { DataIngestionCenterWorkspace } from '../features/admin/workspaces/DataIngestionCenterWorkspace';
import { AiControlWorkspace } from '../features/admin/workspaces/AiControlWorkspace';
import { ProductAnalyticsWorkspace } from '../features/admin/workspaces/ProductAnalyticsWorkspace';

export const AdminDashboardPage: React.FC = () => {
  const { navigateTo } = useApp();
  const adminCenter = useAdminCenter();
  const [activeWorkspace, setActiveWorkspace] = useState<AdminWorkspaceKey>('overview');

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
      onSelectWorkspace={setActiveWorkspace}
      adminCenter={adminCenter}
    >
      {activeWorkspace === 'overview' && (
        <AdminOverviewWorkspace 
          adminCenter={adminCenter} 
          onNavigate={(ws) => setActiveWorkspace(ws as AdminWorkspaceKey)} 
        />
      )}
      {activeWorkspace === 'analytics' && (
        <ProductAnalyticsWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'matching' && (
        <MatchingConfigWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'ai' && (
        <AiControlWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'assessment' && (
        <AssessmentWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'resources' && (
        <LearningResourcesWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'users' && (
        <UserDirectoryWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'support' && (
        <SupportQueueWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'operations' && (
        <SystemOperationsWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'audit' && (
        <AdminAuditWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'careers' && (
        <CareerWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'skills' && (
        <SkillWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'integrity' && (
        <DatasetIntegrityWorkspace adminCenter={adminCenter} />
      )}
      {activeWorkspace === 'ingestion' && (
        <DataIngestionCenterWorkspace adminCenter={adminCenter} />
      )}
    </AdminShell>
  );
};

