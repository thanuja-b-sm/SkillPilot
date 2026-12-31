import React, { useEffect, useState } from 'react';
import { 
  Activity, 
  ShieldCheck, 
  Cpu, 
  Database, 
  AlertTriangle, 
  CheckCircle2, 
  ArrowRight, 
  LifeBuoy, 
  Sliders, 
  Layers, 
  RefreshCw, 
  Users, 
  Clock, 
  Server,
  FileText,
  AlertCircle,
  HelpCircle,
  BookOpen,
  Briefcase
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { adminPhase3Api } from '../../assessment-v2/api';
import type { AdminAssessmentOverviewDto } from '../../assessment-v2/types';

interface AdminOverviewWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
  onNavigate: (workspaceId: string) => void;
}

export const AdminOverviewWorkspace: React.FC<AdminOverviewWorkspaceProps> = ({ adminCenter, onNavigate }) => {
  const { 
    systemHealth, 
    metricsSummary, 
    maintenanceState, 
    integrityReport, 
    ticketStats, 
    recentErrors, 
    recentAuditLogs, 
    backups,
    databaseSafety,
    resolveError, 
    refreshOverview, 
    isLoadingOverview,
    skills,
    careers
  } = adminCenter;

  const [assessmentOverview, setAssessmentOverview] = useState<AdminAssessmentOverviewDto | null>(null);

  useEffect(() => {
    let active = true;
    adminPhase3Api.getAssessmentOverview()
      .then(data => { if (active) setAssessmentOverview(data); })
      .catch(() => { if (active) setAssessmentOverview(null); });
    return () => { active = false; };
  }, []);

  const memUsedMb = systemHealth?.jvmUsedMemoryMb 
    ?? (metricsSummary?.jvmMemoryUsedBytes ? Math.round(metricsSummary.jvmMemoryUsedBytes / (1024 * 1024)) : 'UNAVAILABLE');
  const memMaxMb = systemHealth?.jvmMaxMemoryMb 
    ?? (metricsSummary?.jvmMemoryMaxBytes ? Math.round(metricsSummary.jvmMemoryMaxBytes / (1024 * 1024)) : 'UNAVAILABLE');
  
  const memPercent = (typeof memUsedMb === 'number' && typeof memMaxMb === 'number' && memMaxMb > 0)
    ? Math.min(100, Math.round((memUsedMb / memMaxMb) * 100))
    : 'UNAVAILABLE';

  const formatUptime = (seconds?: number) => {
    if (seconds === undefined || seconds === null) return 'UNAVAILABLE';
    const d = Math.floor(seconds / (3600 * 24));
    const h = Math.floor((seconds % (3600 * 24)) / 3600);
    const m = Math.floor((seconds % 3600) / 60);
    if (d > 0) return `${d}d ${h}h ${m}m`;
    if (h > 0) return `${h}h ${m}m`;
    return `${m}m`;
  };

  // Real Dynamic Counts
  const dynamicSkillsCount = systemHealth?.masterDataCounts?.skills 
    ?? metricsSummary?.activeSkills 
    ?? (skills.length > 0 ? skills.length : (integrityReport?.skillCount ?? 'UNAVAILABLE'));

  const dynamicCareersCount = systemHealth?.masterDataCounts?.careers 
    ?? metricsSummary?.activeCareers 
    ?? (careers.length > 0 ? careers.length : (integrityReport?.careerCount ?? 'UNAVAILABLE'));

  const dynamicAssessmentItemsCount = assessmentOverview?.activeItemCount ?? 'UNAVAILABLE';
  const dynamicAssessmentSublabel = assessmentOverview
    ? `${assessmentOverview.publishedVersionCode || 'No published version'} · L1:${assessmentOverview.level1ItemCount} / L2:${assessmentOverview.level2ItemCount}`
    : 'Phase 3 Progressive Bank';

  const dynamicResourcesCount = systemHealth?.masterDataCounts?.resources 
    ?? metricsSummary?.activeResources 
    ?? (integrityReport?.learningResourceCount ?? 'UNAVAILABLE');

  const openTicketsCount = ticketStats?.openCount ?? ticketStats?.openTickets ?? 'UNAVAILABLE';
  const unresolvedErrorsCount = recentErrors.filter(e => !e.isResolved).length;
  const lastBackup = backups.length > 0 ? backups[0] : null;

  return (
    <div className="space-y-6 text-left">
      {/* Top Telemetry & Control Bar */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <span className={`w-3 h-3 rounded-full ${maintenanceState?.isMaintenanceMode ? 'bg-amber-400 animate-pulse' : 'bg-emerald-400'}`} />
            <h2 className="text-lg font-bold text-white">Platform Command Center</h2>
            <span className={`px-2 py-0.5 text-xs font-semibold rounded border ${
              maintenanceState?.isMaintenanceMode 
                ? 'bg-amber-950 text-amber-300 border-amber-800' 
                : 'bg-emerald-950 text-emerald-300 border-emerald-800'
            }`}>
              {maintenanceState?.isMaintenanceMode ? 'MAINTENANCE MODE' : 'SYSTEM OPERATIONAL'}
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Real-time control plane telemetry, authoritative master data governance, guidance engine configurations, and operations.
          </p>
        </div>

        <div className="flex items-center gap-2.5">
          <button
            onClick={() => refreshOverview()}
            disabled={isLoadingOverview}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-300 bg-slate-800 hover:bg-slate-700 rounded-lg border border-slate-700 transition cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoadingOverview ? 'animate-spin' : ''}`} />
            <span>Refresh Telemetry</span>
          </button>
          <button
            onClick={() => onNavigate('operations')}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-indigo-300 bg-indigo-950/60 hover:bg-indigo-900/60 border border-indigo-800/80 rounded-lg transition cursor-pointer"
          >
            <span>Operations & Safety</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      {/* PLATFORM ACTIVITY SUMMARY */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 text-xs">
        <div
          onClick={() => onNavigate('users')}
          className="bg-slate-900 border border-slate-800 hover:border-slate-700 rounded-xl p-4 cursor-pointer transition space-y-1"
        >
          <span className="text-[10px] uppercase font-bold text-slate-500 flex items-center gap-1.5">
            <Users className="w-3.5 h-3.5 text-indigo-400" /> Users (Active / Total)
          </span>
          <p className="font-mono font-bold text-white text-base">
            {metricsSummary ? `${metricsSummary.activeUsers} / ${metricsSummary.totalUsers}` : 'UNAVAILABLE'}
          </p>
        </div>

        <div
          onClick={() => onNavigate('assessment')}
          className="bg-slate-900 border border-slate-800 hover:border-slate-700 rounded-xl p-4 cursor-pointer transition space-y-1"
        >
          <span className="text-[10px] uppercase font-bold text-slate-500">Completed Assessments</span>
          <p className="font-mono font-bold text-white text-base">
            {assessmentOverview ? assessmentOverview.completedSessions : 'UNAVAILABLE'}
          </p>
        </div>

        <div
          onClick={() => onNavigate('guidance-config')}
          className="bg-slate-900 border border-slate-800 hover:border-slate-700 rounded-xl p-4 cursor-pointer transition space-y-1"
        >
          <span className="text-[10px] uppercase font-bold text-slate-500">Phase 4 Evaluations</span>
          <p className="font-mono font-bold text-white text-base">
            {metricsSummary ? metricsSummary.totalRecommendationRuns : 'UNAVAILABLE'}
          </p>
        </div>

        <div
          onClick={() => onNavigate('analytics')}
          className="bg-slate-900 border border-slate-800 hover:border-slate-700 rounded-xl p-4 cursor-pointer transition space-y-1"
        >
          <span className="text-[10px] uppercase font-bold text-slate-500">Generated Roadmaps</span>
          <p className="font-mono font-bold text-white text-base">
            {metricsSummary ? metricsSummary.totalRoadmaps : 'UNAVAILABLE'}
          </p>
        </div>
      </div>

      {/* 4 CORE SECTIONS GRID */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">

        {/* SECTION 1: SYSTEM STATUS */}
        <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 flex flex-col justify-between space-y-4">
          <div className="space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Server className="w-4 h-4 text-cyan-400" />
                <h3 className="font-bold text-white text-sm">System Status</h3>
              </div>
              <span className={`text-[11px] font-mono font-semibold ${systemHealth?.apiStatus ? 'text-emerald-400' : 'text-slate-400'}`}>
                {systemHealth?.apiStatus || 'UNAVAILABLE'}
              </span>
            </div>

            <div className="grid grid-cols-2 gap-3 text-xs">
              <div className="bg-slate-950/60 p-3 rounded-lg border border-slate-800">
                <span className="text-[10px] uppercase font-bold text-slate-500 block mb-1">API Status</span>
                <span className={`font-semibold ${systemHealth?.apiStatus ? 'text-emerald-400' : 'text-slate-400'}`}>
                  {systemHealth?.apiStatus || 'UNAVAILABLE'}
                </span>
                <div className="text-[10px] text-slate-500 mt-1">REST Controllers Active</div>
              </div>

              <div className="bg-slate-950/60 p-3 rounded-lg border border-slate-800">
                <span className="text-[10px] uppercase font-bold text-slate-500 block mb-1">Database</span>
                <span className="font-semibold text-white">
                  {systemHealth?.databaseStatus || (metricsSummary?.databaseStatus === 'UP' ? 'CONNECTED' : metricsSummary?.databaseStatus ? metricsSummary.databaseStatus : 'UNAVAILABLE')}
                </span>
                <div className="text-[10px] text-slate-400 font-mono mt-1">
                  Latency: {systemHealth?.databaseLatencyMs !== undefined ? `${systemHealth.databaseLatencyMs} ms` : (metricsSummary?.databaseLatencyMs !== undefined ? `${metricsSummary.databaseLatencyMs} ms` : 'UNAVAILABLE')}
                </div>
              </div>

              <div className="bg-slate-950/60 p-3 rounded-lg border border-slate-800">
                <span className="text-[10px] uppercase font-bold text-slate-500 block mb-1">Application Runtime</span>
                <span className="font-mono text-slate-200">
                  Uptime: {systemHealth?.uptimeFormatted || formatUptime(metricsSummary?.jvmUptimeSeconds)}
                </span>
                <div className="text-[10px] text-slate-400 mt-1">
                  Threads: {systemHealth?.activeThreadCount ?? metricsSummary?.jvmThreadCount ?? 'UNAVAILABLE'}
                </div>
              </div>

              <div className="bg-slate-950/60 p-3 rounded-lg border border-slate-800">
                <span className="text-[10px] uppercase font-bold text-slate-500 block mb-1">Maintenance State</span>
                <span className={`font-semibold ${maintenanceState?.isMaintenanceMode ? 'text-amber-400' : 'text-emerald-400'}`}>
                  {maintenanceState?.isMaintenanceMode ? 'ACTIVE (Student Blocked)' : 'DISABLED (Public)'}
                </span>
                <div className="text-[10px] text-slate-400 truncate mt-1" title={maintenanceState?.maintenanceMessage}>
                  {maintenanceState?.maintenanceMessage || 'System operational.'}
                </div>
              </div>
            </div>
          </div>

          <button
            onClick={() => onNavigate('operations')}
            className="w-full py-2 bg-slate-800 hover:bg-slate-750 text-slate-200 text-xs font-semibold rounded-lg border border-slate-700 flex items-center justify-center gap-1.5 transition cursor-pointer"
          >
            <span>Manage Runtime & Maintenance</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>

        {/* SECTION 2: INTELLIGENCE */}
        <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 flex flex-col justify-between space-y-4">
          <div className="space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Sliders className="w-4 h-4 text-indigo-400" />
                <h3 className="font-bold text-white text-sm">Intelligence Engines</h3>
              </div>
              <span className="text-[11px] font-mono text-indigo-400 font-semibold">
                Phase 4 / v7.0
              </span>
            </div>

            <div className="space-y-2.5 text-xs">
              <div className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 flex items-center justify-between">
                <div>
                  <span className="text-[10px] uppercase font-bold text-slate-500 block">Active Career Evaluation</span>
                  <span className="font-bold text-white">Phase 4 Guidance Engine</span>
                </div>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-indigo-950 text-indigo-300 border border-indigo-800">
                  suitability-v1 / readiness-v1
                </span>
              </div>

              <div className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 flex items-center justify-between">
                <div>
                  <span className="text-[10px] uppercase font-bold text-slate-500 block">Adaptive Roadmap Engine</span>
                  <span className="font-bold text-white">Adaptive Roadmap v7.0</span>
                </div>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-cyan-950 text-cyan-300 border border-cyan-800">
                  Capacity-Aware
                </span>
              </div>

              <div className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 flex items-center justify-between">
                <div>
                  <span className="text-[10px] uppercase font-bold text-slate-500 block">Authoritative Dataset Version</span>
                  <span className="font-mono font-bold text-white">{systemHealth?.activeDatasetVersion || 'Unavailable'}</span>
                </div>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-emerald-950 text-emerald-300 border border-emerald-800">
                  {systemHealth?.activeDatasetVersion ? 'ACTIVE' : 'UNAVAILABLE'}
                </span>
              </div>
            </div>
          </div>

          <button
            onClick={() => onNavigate('guidance-config')}
            className="w-full py-2 bg-slate-800 hover:bg-slate-750 text-slate-200 text-xs font-semibold rounded-lg border border-slate-700 flex items-center justify-center gap-1.5 transition cursor-pointer"
          >
            <span>Open Phase 4 Guidance Config</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>

        {/* SECTION 3: DATA HEALTH */}
        <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 flex flex-col justify-between space-y-4">
          <div className="space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Layers className="w-4 h-4 text-emerald-400" />
                <h3 className="font-bold text-white text-sm">Data Health & Catalog</h3>
              </div>
              <span className={`px-2 py-0.5 text-xs font-bold rounded border ${
                !integrityReport?.overallStatus
                  ? 'bg-slate-800 text-slate-400 border-slate-700'
                  : integrityReport.overallStatus === 'ERROR'
                    ? 'bg-rose-950 text-rose-300 border-rose-800'
                    : 'bg-emerald-950 text-emerald-300 border-emerald-800'
              }`}>
                {integrityReport?.overallStatus || 'UNAVAILABLE'}
              </span>
            </div>

            <div className="grid grid-cols-2 gap-3 text-xs">
              <div 
                onClick={() => onNavigate('careers')}
                className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 hover:border-slate-700 cursor-pointer transition"
              >
                <div className="flex items-center justify-between text-slate-400 mb-1">
                  <span className="flex items-center gap-1.5 text-[11px] font-bold">
                    <Briefcase className="w-3.5 h-3.5 text-indigo-400" /> Careers
                  </span>
                  <span className="font-mono font-bold text-white text-sm">{dynamicCareersCount}</span>
                </div>
                <span className="text-[10px] text-slate-500">Target Role Archetypes</span>
              </div>

              <div 
                onClick={() => onNavigate('skills')}
                className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 hover:border-slate-700 cursor-pointer transition"
              >
                <div className="flex items-center justify-between text-slate-400 mb-1">
                  <span className="flex items-center gap-1.5 text-[11px] font-bold">
                    <Layers className="w-3.5 h-3.5 text-emerald-400" /> Skills Universe
                  </span>
                  <span className="font-mono font-bold text-white text-sm">{dynamicSkillsCount}</span>
                </div>
                <span className="text-[10px] text-slate-500">Governed DAG Nodes</span>
              </div>

              <div 
                onClick={() => onNavigate('assessment')}
                className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 hover:border-slate-700 cursor-pointer transition"
              >
                <div className="flex items-center justify-between text-slate-400 mb-1">
                  <span className="flex items-center gap-1.5 text-[11px] font-bold">
                    <HelpCircle className="w-3.5 h-3.5 text-amber-400" /> Assessment Items
                  </span>
                  <span className="font-mono font-bold text-white text-sm">{dynamicAssessmentItemsCount}</span>
                </div>
                <span className="text-[10px] text-slate-500">{dynamicAssessmentSublabel}</span>
              </div>

              <div 
                onClick={() => onNavigate('resources')}
                className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 hover:border-slate-700 cursor-pointer transition"
              >
                <div className="flex items-center justify-between text-slate-400 mb-1">
                  <span className="flex items-center gap-1.5 text-[11px] font-bold">
                    <BookOpen className="w-3.5 h-3.5 text-cyan-400" /> Learning Catalog
                  </span>
                  <span className="font-mono font-bold text-white text-sm">{dynamicResourcesCount}</span>
                </div>
                <span className="text-[10px] text-slate-500">Curated & Verified URLs</span>
              </div>
            </div>
          </div>

          <button
            onClick={() => onNavigate('integrity')}
            className="w-full py-2 bg-slate-800 hover:bg-slate-750 text-slate-200 text-xs font-semibold rounded-lg border border-slate-700 flex items-center justify-center gap-1.5 transition cursor-pointer"
          >
            <span>Run Authoritative Integrity Validation</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>

        {/* SECTION 4: OPERATIONS & INCIDENTS */}
        <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 flex flex-col justify-between space-y-4">
          <div className="space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Activity className="w-4 h-4 text-rose-400" />
                <h3 className="font-bold text-white text-sm">Operations & Telemetry</h3>
              </div>
              <span className="text-[11px] font-mono text-slate-400">
                {recentAuditLogs.length} Recent Audit Entries
              </span>
            </div>

            <div className="grid grid-cols-2 gap-3 text-xs">
              <div 
                onClick={() => onNavigate('support')}
                className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 hover:border-slate-700 cursor-pointer transition"
              >
                <span className="text-[10px] uppercase font-bold text-slate-500 block mb-1">Open Support Tickets</span>
                <span className="font-mono font-bold text-amber-400 text-base">{openTicketsCount}</span>
                <div className="text-[10px] text-slate-400 mt-1">Pending Admin Action</div>
              </div>

              <div 
                onClick={() => onNavigate('operations')}
                className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 hover:border-slate-700 cursor-pointer transition"
              >
                <span className="text-[10px] uppercase font-bold text-slate-500 block mb-1">Unresolved Errors</span>
                <span className={`font-mono font-bold text-base ${unresolvedErrorsCount > 0 ? 'text-rose-400' : 'text-emerald-400'}`}>
                  {unresolvedErrorsCount}
                </span>
                <div className="text-[10px] text-slate-400 mt-1">Telemetry Exception Events</div>
              </div>

              <div
                onClick={() => onNavigate('operations')}
                className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 hover:border-slate-700 cursor-pointer transition"
              >
                <span className="text-[10px] uppercase font-bold text-slate-500 block mb-1">Database Safety</span>
                <span className={`font-mono font-bold text-xs ${
                  !databaseSafety
                    ? 'text-slate-400'
                    : databaseSafety.upgradeBlocked
                    ? 'text-rose-400'
                    : 'text-emerald-400'
                }`}>
                  {databaseSafety ? `V${databaseSafety.currentVersion} (${databaseSafety.compatibilityStatus})` : 'UNAVAILABLE'}
                </span>
                <div className="text-[10px] text-slate-400 truncate mt-1">
                  {databaseSafety ? (databaseSafety.upgradeBlocked ? 'Upgrade blocked' : 'Migration safe') : 'Status unavailable'}
                </div>
              </div>

              <div 
                onClick={() => onNavigate('operations')}
                className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 hover:border-slate-700 cursor-pointer transition"
              >
                <span className="text-[10px] uppercase font-bold text-slate-500 block mb-1">Last Database Backup</span>
                <span className="font-mono font-bold text-slate-200 text-xs">
                  {lastBackup ? `${Math.round(lastBackup.sizeBytes / (1024 * 1024))} MB` : 'UNAVAILABLE'}
                </span>
                <div className={`text-[10px] truncate mt-1 ${
                  !lastBackup
                    ? 'text-slate-400'
                    : lastBackup.status === 'RESTORE_VERIFIED'
                    ? 'text-emerald-400'
                    : lastBackup.status === 'FAILED'
                    ? 'text-rose-400'
                    : 'text-amber-300'
                }`}>
                  {lastBackup ? (lastBackup.status === 'RESTORE_VERIFIED' ? 'Restore verified' : lastBackup.status === 'FAILED' ? 'Backup failed' : 'Export complete; restore not verified') : 'No backup on record'}
                </div>
              </div>
            </div>
          </div>

          <button
            onClick={() => onNavigate('audit')}
            className="w-full py-2 bg-slate-800 hover:bg-slate-750 text-slate-200 text-xs font-semibold rounded-lg border border-slate-700 flex items-center justify-center gap-1.5 transition cursor-pointer"
          >
            <span>View Full Administrative Audit Trail</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>

      </div>
    </div>
  );
};
