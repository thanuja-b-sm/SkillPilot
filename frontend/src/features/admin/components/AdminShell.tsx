import React, { useState } from 'react';
import { useApp } from '../../../context/AppContext';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { 
  Activity, 
  Briefcase, 
  Layers, 
  HelpCircle, 
  BookOpen, 
  Users, 
  LifeBuoy, 
  Sliders, 
  ShieldCheck, 
  Server, 
  RefreshCw, 
  ArrowLeft, 
  ShieldAlert,
  ChevronRight,
  LogOut,
  FileText,
  Menu,
  X,
  ExternalLink,
  Shield,
  Database,
  Sparkles,
  BarChart3
} from 'lucide-react';

export type AdminWorkspaceKey = 
  | 'overview' 
  | 'analytics'
  | 'matching' 
  | 'ai'
  | 'assessment' 
  | 'resources' 
  | 'users' 
  | 'support' 
  | 'operations' 
  | 'audit' 
  | 'careers' 
  | 'skills' 
  | 'integrity'
  | 'ingestion';


interface AdminShellProps {
  activeWorkspace: AdminWorkspaceKey;
  onSelectWorkspace: (key: AdminWorkspaceKey) => void;
  adminCenter: ReturnType<typeof useAdminCenter>;
  children: React.ReactNode;
}

export const AdminShell: React.FC<AdminShellProps> = ({
  activeWorkspace,
  onSelectWorkspace,
  adminCenter,
  children
}) => {
  const { userProfile, navigateTo, logout } = useApp();
  const [isSidebarCollapsed, setIsSidebarCollapsed] = useState(false);
  const [isMobileSidebarOpen, setIsMobileSidebarOpen] = useState(false);

  const {
    maintenanceState,
    activeConfig,
    systemHealth,
    ticketStats,
    recentErrors,
    skills,
    refreshOverview,
    isLoadingOverview
  } = adminCenter;

  const openTicketsCount = ticketStats?.openCount ?? ticketStats?.openTickets ?? 0;
  const unresolvedErrorsCount = recentErrors.filter(e => !e.isResolved).length;
  const activeSkillsCount = skills.length;

  const primaryNavItems: Array<{
    key: AdminWorkspaceKey;
    label: string;
    icon: React.ComponentType<{ className?: string }>;
    badge?: number;
    badgeColor?: string;
  }> = [
    { key: 'overview', label: 'Platform Overview', icon: Activity },
    { key: 'analytics', label: 'Product Intelligence', icon: BarChart3 },
    { key: 'matching', label: 'Intelligence (v5.0)', icon: Sliders },
    { key: 'ai', label: 'AI Experience (Gemini)', icon: Sparkles },
    { key: 'assessment', label: 'Assessment (12Q)', icon: HelpCircle },
    { key: 'resources', label: 'Learning Catalog', icon: BookOpen },
    { key: 'users', label: 'User Directory', icon: Users },
    { 
      key: 'support', 
      label: 'Support Queue', 
      icon: LifeBuoy, 
      badge: openTicketsCount > 0 ? openTicketsCount : undefined, 
      badgeColor: 'bg-amber-950 text-amber-300 border border-amber-800' 
    },
    { 
      key: 'operations', 
      label: 'Operations & Safety', 
      icon: Server, 
      badge: unresolvedErrorsCount > 0 ? unresolvedErrorsCount : undefined, 
      badgeColor: 'bg-rose-950 text-rose-300 border border-rose-800' 
    },
    { key: 'audit', label: 'Audit Trail', icon: FileText },
  ];

  const secondaryNavItems: Array<{
    key: AdminWorkspaceKey;
    label: string;
    icon: React.ComponentType<{ className?: string }>;
    badge?: number;
  }> = [
    { key: 'careers', label: 'Careers & Roles (12)', icon: Briefcase },
    { key: 'skills', label: 'Skills DAG (38)', icon: Layers, badge: activeSkillsCount > 0 ? activeSkillsCount : undefined },
    { key: 'integrity', label: 'Dataset Integrity', icon: ShieldCheck },
    { key: 'ingestion', label: 'Data Ingestion Center', icon: Database },
  ];


  return (
    <div className="w-screen h-screen overflow-hidden flex flex-col bg-slate-950 text-slate-100 font-sans select-none">
      {/* ========================================================= */}
      {/* 1. ADMIN COMMAND HEADER (Occupies top full width)        */}
      {/* ========================================================= */}
      <header className="h-14 bg-slate-900 border-b border-slate-800/90 px-4 flex items-center justify-between shrink-0 z-30">
        {/* Left: Branding & System State */}
        <div className="flex items-center gap-3">
          {/* Mobile menu toggle */}
          <button
            onClick={() => setIsMobileSidebarOpen(prev => !prev)}
            className="md:hidden p-1.5 text-slate-400 hover:text-white rounded-lg transition"
            title="Toggle Menu"
          >
            {isMobileSidebarOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
          </button>

          {/* Platform Identity */}
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-lg bg-indigo-600 flex items-center justify-center font-bold text-white text-xs shadow-md shadow-indigo-500/20">
              <Shield className="w-4 h-4" />
            </div>
            <div>
              <div className="font-extrabold text-white text-sm tracking-tight flex items-center gap-1.5 leading-none">
                SkillPilot Admin
                <span className="text-[9px] font-mono font-bold px-1.5 py-0.2 rounded bg-indigo-950 text-indigo-300 border border-indigo-700/80">
                  CONTROL PLANE
                </span>
              </div>
              <p className="text-[10px] text-slate-400 font-medium leading-tight mt-0.5 hidden sm:block">
                Master Governance & Operations
              </p>
            </div>
          </div>

          <span className="text-slate-700 hidden lg:inline">|</span>

          {/* Live Telemetry Status Pills */}
          <div className="hidden lg:flex items-center gap-2.5 text-[11px]">
            <div className="flex items-center gap-1.5 bg-slate-950/80 px-2.5 py-1 rounded-md border border-slate-800">
              <span className={`w-2 h-2 rounded-full ${
                maintenanceState?.isMaintenanceMode ? 'bg-amber-400 animate-pulse' : 'bg-emerald-400'
              }`} />
              <span className="font-semibold text-slate-200">
                {maintenanceState?.isMaintenanceMode ? 'MAINTENANCE MODE' : 'OPERATIONAL'}
              </span>
            </div>

            <div className="flex items-center gap-1 text-slate-400 font-mono">
              <span>Dataset:</span>
              <strong className="text-indigo-400">{systemHealth?.activeDatasetVersion || 'golden-2026.10'}</strong>
            </div>

            <div className="flex items-center gap-1 text-slate-400 font-mono">
              <span>Intelligence:</span>
              <strong className="text-cyan-400">{activeConfig?.version || 'config-v5.0'}</strong>
            </div>
          </div>
        </div>

        {/* Right: Actions, Cross-App Switcher, Admin Profile, Logout */}
        <div className="flex items-center gap-2.5">
          {/* Telemetry Refresh */}
          <button
            onClick={() => refreshOverview()}
            disabled={isLoadingOverview}
            className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded-lg transition cursor-pointer"
            title="Refresh System Telemetry"
          >
            <RefreshCw className={`w-4 h-4 ${isLoadingOverview ? 'animate-spin text-indigo-400' : ''}`} />
          </button>

          {/* EXPLICIT CROSS-APPLICATION SWITCH: "Student Portal" */}
          <button
            onClick={() => navigateTo('results')}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-200 bg-slate-800 hover:bg-slate-700 hover:text-white border border-slate-700 rounded-lg transition cursor-pointer shadow-xs"
            title="Switch from Control Plane to Student Portal View"
          >
            <ArrowLeft className="w-3.5 h-3.5 text-indigo-400" />
            <span>Student Portal</span>
          </button>

          {/* Admin Identity Badge */}
          <div className="hidden sm:flex items-center gap-2 pl-2 border-l border-slate-800">
            <div className="w-7 h-7 rounded-lg bg-indigo-950 border border-indigo-700/60 flex items-center justify-center font-bold text-indigo-300 text-xs shrink-0">
              {userProfile.name ? userProfile.name.charAt(0) : 'A'}
            </div>
            <div className="text-left leading-tight">
              <span className="text-xs font-bold text-white block truncate max-w-[110px]">
                {userProfile.name || 'Administrator'}
              </span>
              <span className="text-[10px] text-indigo-400 font-mono block">ROLE_ADMIN</span>
            </div>
          </div>

          {/* Logout */}
          <button
            onClick={logout}
            className="p-1.5 hover:bg-red-950/50 hover:text-red-400 text-slate-400 rounded-lg transition border border-transparent hover:border-red-900/50 cursor-pointer"
            title="Terminate Administrative Session"
          >
            <LogOut className="w-4 h-4" />
          </button>
        </div>
      </header>

      {/* ========================================================= */}
      {/* 2. BODY CONTAINER: SIDEBAR + SCROLLABLE WORKSPACE        */}
      {/* ========================================================= */}
      <div className="flex-1 flex overflow-hidden relative">
        {/* Persistent Left Sidebar */}
        <aside className={`
          ${isSidebarCollapsed ? 'w-16' : 'w-60'}
          bg-slate-900/90 border-r border-slate-800/80 flex flex-col shrink-0 transition-all duration-200 z-20
          hidden md:flex
        `}>
          {/* Sidebar Navigation */}
          <div className="flex-1 overflow-y-auto p-2.5 space-y-4 text-xs">
            {/* Primary Operations Section */}
            <div>
              {!isSidebarCollapsed && (
                <div className="px-2 pb-1 text-[10px] font-bold text-slate-500 uppercase tracking-wider">
                  Primary Operations
                </div>
              )}
              <div className="space-y-0.5">
                {primaryNavItems.map(item => {
                  const Icon = item.icon;
                  const isActive = activeWorkspace === item.key;
                  return (
                    <button
                      key={item.key}
                      onClick={() => onSelectWorkspace(item.key)}
                      className={`w-full flex items-center ${isSidebarCollapsed ? 'justify-center p-2' : 'justify-between px-2.5 py-1.5'} rounded-lg text-xs font-medium transition cursor-pointer ${
                        isActive 
                          ? 'bg-indigo-600 text-white font-semibold shadow-sm' 
                          : 'text-slate-400 hover:text-white hover:bg-slate-800/70'
                      }`}
                      title={item.label}
                    >
                      <div className="flex items-center gap-2.5">
                        <Icon className={`w-4 h-4 shrink-0 ${isActive ? 'text-white' : 'text-slate-400'}`} />
                        {!isSidebarCollapsed && <span>{item.label}</span>}
                      </div>
                      {!isSidebarCollapsed && item.badge !== undefined && (
                        <span className={`px-1.5 py-0.2 rounded-full text-[10px] font-mono ${item.badgeColor || 'bg-slate-800 text-slate-300'}`}>
                          {item.badge}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Master Data & Governance Section */}
            <div>
              {!isSidebarCollapsed && (
                <div className="px-2 pb-1 text-[10px] font-bold text-slate-500 uppercase tracking-wider">
                  Master Data & Governance
                </div>
              )}
              <div className="space-y-0.5">
                {secondaryNavItems.map(item => {
                  const Icon = item.icon;
                  const isActive = activeWorkspace === item.key;
                  return (
                    <button
                      key={item.key}
                      onClick={() => onSelectWorkspace(item.key)}
                      className={`w-full flex items-center ${isSidebarCollapsed ? 'justify-center p-2' : 'justify-between px-2.5 py-1.5'} rounded-lg text-xs font-medium transition cursor-pointer ${
                        isActive 
                          ? 'bg-indigo-600 text-white font-semibold shadow-sm' 
                          : 'text-slate-400 hover:text-white hover:bg-slate-800/70'
                      }`}
                      title={item.label}
                    >
                      <div className="flex items-center gap-2.5">
                        <Icon className={`w-4 h-4 shrink-0 ${isActive ? 'text-white' : 'text-slate-400'}`} />
                        {!isSidebarCollapsed && <span>{item.label}</span>}
                      </div>
                      {!isSidebarCollapsed && item.badge !== undefined && (
                        <span className="px-1.5 py-0.2 rounded-full text-[10px] font-mono bg-slate-800 text-slate-300">
                          {item.badge}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            </div>
          </div>

          {/* Collapse Sidebar Toggle */}
          <div className="p-2 border-t border-slate-800 flex justify-end">
            <button
              onClick={() => setIsSidebarCollapsed(prev => !prev)}
              className="p-1.5 text-slate-500 hover:text-slate-300 hover:bg-slate-800 rounded transition cursor-pointer text-[10px] w-full flex items-center justify-center gap-1 font-mono"
            >
              <span>{isSidebarCollapsed ? '>>' : '<< Collapse'}</span>
            </button>
          </div>
        </aside>

        {/* Mobile Slide-over Sidebar */}
        {isMobileSidebarOpen && (
          <div className="fixed inset-0 z-40 bg-slate-950/80 backdrop-blur-xs md:hidden flex">
            <div className="w-64 bg-slate-900 border-r border-slate-800 p-4 space-y-4 flex flex-col h-full animate-in slide-in-from-left duration-200">
              <div className="flex items-center justify-between pb-3 border-b border-slate-800">
                <span className="font-bold text-white text-sm">Navigation Menu</span>
                <button onClick={() => setIsMobileSidebarOpen(false)} className="text-slate-400 hover:text-white">
                  <X className="w-5 h-5" />
                </button>
              </div>

              <div className="flex-1 overflow-y-auto space-y-4 text-xs">
                <div>
                  <div className="text-[10px] font-bold text-slate-500 uppercase pb-1">Primary</div>
                  {primaryNavItems.map(item => (
                    <button
                      key={item.key}
                      onClick={() => {
                        onSelectWorkspace(item.key);
                        setIsMobileSidebarOpen(false);
                      }}
                      className={`w-full flex items-center justify-between px-3 py-2 rounded-lg ${
                        activeWorkspace === item.key ? 'bg-indigo-600 text-white font-bold' : 'text-slate-300 hover:bg-slate-800'
                      }`}
                    >
                      <span>{item.label}</span>
                      {item.badge !== undefined && (
                        <span className="px-1.5 py-0.5 rounded text-[10px] font-mono bg-slate-800">{item.badge}</span>
                      )}
                    </button>
                  ))}
                </div>

                <div>
                  <div className="text-[10px] font-bold text-slate-500 uppercase pb-1">Master Data</div>
                  {secondaryNavItems.map(item => (
                    <button
                      key={item.key}
                      onClick={() => {
                        onSelectWorkspace(item.key);
                        setIsMobileSidebarOpen(false);
                      }}
                      className={`w-full flex items-center justify-between px-3 py-2 rounded-lg ${
                        activeWorkspace === item.key ? 'bg-indigo-600 text-white font-bold' : 'text-slate-300 hover:bg-slate-800'
                      }`}
                    >
                      <span>{item.label}</span>
                    </button>
                  ))}
                </div>
              </div>

              <div className="pt-3 border-t border-slate-800">
                <button
                  onClick={() => navigateTo('results')}
                  className="w-full py-2 bg-slate-800 text-slate-200 rounded-lg text-xs font-semibold flex items-center justify-center gap-1.5"
                >
                  <ArrowLeft className="w-3.5 h-3.5" />
                  <span>Student Portal</span>
                </button>
              </div>
            </div>
          </div>
        )}

        {/* ========================================================= */}
        {/* 3. DEDICATED SCROLLABLE ADMIN WORKSPACE                  */}
        {/* ========================================================= */}
        <main className="flex-1 overflow-y-auto p-4 sm:p-6 bg-slate-950">
          <div className="max-w-7xl mx-auto">
            {children}
          </div>
        </main>
      </div>
    </div>
  );
};
