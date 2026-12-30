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
  ChevronDown,
  ChevronRight,
  LogOut,
  FileText,
  Menu,
  X,
  Shield,
  Database,
  Sparkles,
  BarChart3
} from 'lucide-react';

export type AdminWorkspaceKey =
  | 'overview'
  | 'analytics'
  | 'matching'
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

export type AdminNavGroupKey = 'catalog' | 'data' | 'operations' | 'intelligence';

export interface AdminNavItemMeta {
  key: AdminWorkspaceKey;
  label: string;
  description: string;
  icon: React.ComponentType<{ className?: string }>;
  badge?: number;
  badgeColor?: string;
}

export interface AdminNavGroupMeta {
  key: AdminNavGroupKey;
  label: string;
  items: AdminNavItemMeta[];
}

export const ADMIN_WORKSPACE_KEYS: AdminWorkspaceKey[] = [
  'careers', 'skills', 'assessment', 'evidence', 'resources',
  'ingestion', 'integrity',
  'overview', 'users', 'support', 'operations', 'audit',
  'analytics', 'matching', 'guidance-config', 'ai'
];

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
  const [expandedGroups, setExpandedGroups] = useState<Record<AdminNavGroupKey, boolean>>({
    catalog: true,
    data: true,
    operations: true,
    intelligence: true,
  });

  const {
    maintenanceState,
    activeConfig,
    systemHealth,
    ticketStats,
    recentErrors,
    skills,
    careers,
    questions,
    refreshOverview,
    isLoadingOverview,
    databaseSafety
  } = adminCenter;

  const openTicketsCount = ticketStats?.openCount ?? ticketStats?.openTickets ?? 0;
  const unresolvedErrorsCount = recentErrors.filter(e => !e.isResolved).length;

  const navGroups: AdminNavGroupMeta[] = [
    {
      key: 'catalog',
      label: 'Catalog',
      items: [
        {
          key: 'careers',
          label: 'Careers & Roles',
          description: 'Manage occupations, requirements, education, and orientation profiles.',
          icon: Briefcase,
          badge: careers.length > 0 ? careers.length : undefined,
        },
        {
          key: 'skills',
          label: 'Skills & Taxonomy',
          description: 'Maintain skills, categories, and prerequisite DAG relationships.',
          icon: Layers,
          badge: skills.length > 0 ? skills.length : undefined,
        },
        {
          key: 'assessment',
          label: 'Assessments',
          description: 'Configure questionnaire sections, options, and skill mappings.',
          icon: HelpCircle,
          badge: questions.length > 0 ? questions.length : undefined,
        },
        {
          key: 'evidence',
          label: 'Evidence Verification',
          description: 'Inspect progressive assessment versions and verify student skill evidence.',
          icon: ShieldCheck,
        },
        {
          key: 'resources',
          label: 'Learning Resources',
          description: 'Curate and verify learning materials mapped to skill gaps.',
          icon: BookOpen,
        },
      ],
    },
    {
      key: 'data',
      label: 'Data',
      items: [
        {
          key: 'ingestion',
          label: 'Data Ingestion & Releases',
          description: 'Manage O*NET 31.1 and BLS (U.S. reference) source health, previews, staging, and publishing. Sri Lanka DCS is deferred.',
          icon: Database,
        },
        {
          key: 'integrity',
          label: 'Dataset Integrity',
          description: 'Audit catalog consistency, missing links, and dataset readiness.',
          icon: ShieldCheck,
        },
      ],
    },
    {
      key: 'operations',
      label: 'Operations',
      items: [
        {
          key: 'overview',
          label: 'Platform Overview',
          description: 'Live operational health, database safety, backup state, and pending queues.',
          icon: Activity,
        },
        {
          key: 'users',
          label: 'User Directory',
          description: 'Search accounts, inspect profiles, and manage account status or roles.',
          icon: Users,
        },
        {
          key: 'support',
          label: 'Support Queue',
          description: 'Review and resolve student support tickets with full audit history.',
          icon: LifeBuoy,
          badge: openTicketsCount > 0 ? openTicketsCount : undefined,
          badgeColor: 'bg-amber-950 text-amber-300 border border-amber-800',
        },
        {
          key: 'operations',
          label: 'Database, Backup & Ops',
          description: 'Monitor migration safety, backups, isolated restore checks, errors, and maintenance.',
          icon: Server,
          badge: unresolvedErrorsCount > 0 ? unresolvedErrorsCount : undefined,
          badgeColor: 'bg-rose-950 text-rose-300 border border-rose-800',
        },
        {
          key: 'audit',
          label: 'Audit Trail',
          description: 'Inspect immutable records of sensitive administrative actions.',
          icon: FileText,
        },
      ],
    },
    {
      key: 'intelligence',
      label: 'Intelligence',
      items: [
        {
          key: 'analytics',
          label: 'Product Analytics',
          description: 'Review usage funnels, engagement, and feature telemetry.',
          icon: BarChart3,
        },
        {
          key: 'matching',
          label: 'Matching Engine',
          description: 'Inspect and publish deterministic career matching configurations.',
          icon: Sliders,
        },
        {
          key: 'guidance-config',
          label: 'Guidance Config (V2)',
          description: 'Inspect and version Phase 4 Suitability and Readiness parameters.',
          icon: Sliders,
        },
        {
          key: 'ai',
          label: 'AI Experience',
          description: 'Inspect AI provider configuration, guardrails, and fallback telemetry.',
          icon: Sparkles,
        },
      ],
    },
  ];

  const activeGroup = navGroups.find(g => g.items.some(i => i.key === activeWorkspace)) ?? navGroups[2];
  const activeItem = activeGroup.items.find(i => i.key === activeWorkspace) ?? navGroups[2].items[0];

  const toggleGroup = (key: AdminNavGroupKey) => {
    setExpandedGroups(prev => ({ ...prev, [key]: !prev[key] }));
  };

  const renderNavGroups = (onAfterSelect?: () => void) => (
    <div className="space-y-3 text-xs">
      {navGroups.map(group => {
        const isExpanded = expandedGroups[group.key];
        return (
          <div key={group.key} className="space-y-0.5">
            {!isSidebarCollapsed && (
              <button
                type="button"
                aria-expanded={isExpanded}
                onClick={() => toggleGroup(group.key)}
                data-testid={`admin-group-${group.key}`}
                className="w-full flex items-center justify-between px-2 py-1 text-[10px] font-bold text-slate-400 hover:text-white uppercase tracking-wider cursor-pointer rounded"
              >
                <span>{group.label}</span>
                {isExpanded ? <ChevronDown className="w-3 h-3" /> : <ChevronRight className="w-3 h-3" />}
              </button>
            )}
            {(isExpanded || isSidebarCollapsed) && (
              <div className="space-y-0.5">
                {group.items.map(item => {
                  const Icon = item.icon;
                  const isActive = activeWorkspace === item.key;
                  return (
                    <button
                      key={item.key}
                      type="button"
                      data-testid={`admin-nav-${item.key}`}
                      onClick={() => {
                        onSelectWorkspace(item.key);
                        onAfterSelect?.();
                      }}
                      className={`w-full flex items-center ${isSidebarCollapsed ? 'justify-center p-2' : 'justify-between px-2.5 py-1.5'} rounded-lg text-xs font-medium transition cursor-pointer ${
                        isActive
                          ? 'bg-indigo-600 text-white font-semibold shadow-sm'
                          : 'text-slate-400 hover:text-white hover:bg-slate-800/70'
                      }`}
                      title={item.label}
                    >
                      <div className="flex items-center gap-2.5 min-w-0">
                        <Icon className={`w-4 h-4 shrink-0 ${isActive ? 'text-white' : 'text-slate-400'}`} />
                        {!isSidebarCollapsed && <span className="truncate">{item.label}</span>}
                      </div>
                      {!isSidebarCollapsed && item.badge !== undefined && (
                        <span className={`px-1.5 py-0.2 rounded-full text-[10px] font-mono shrink-0 ${item.badgeColor || 'bg-slate-800 text-slate-300'}`}>
                          {item.badge}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            )}
          </div>
        );
      })}
    </div>
  );

  return (
    <div className="w-screen h-screen overflow-hidden flex flex-col bg-slate-950 text-slate-100 font-sans">
      {/* 1. ADMIN COMMAND HEADER */}
      <header className="h-14 bg-slate-900 border-b border-slate-800/90 px-4 flex items-center justify-between shrink-0 z-30">
        <div className="flex items-center gap-3 min-w-0">
          <button
            type="button"
            onClick={() => setIsMobileSidebarOpen(prev => !prev)}
            className="md:hidden p-1.5 text-slate-400 hover:text-white rounded-lg transition"
            aria-label="Toggle admin navigation"
          >
            {isMobileSidebarOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
          </button>

          <div className="flex items-center gap-2.5 shrink-0">
            <div className="w-8 h-8 rounded-lg bg-indigo-600 flex items-center justify-center font-bold text-white text-xs shadow-md shadow-indigo-500/20">
              <Shield className="w-4 h-4" />
            </div>
            <div>
              <div className="font-extrabold text-white text-sm tracking-tight flex items-center gap-1.5 leading-none">
                SkillPilot Admin
              </div>
              <p className="text-[10px] text-slate-400 font-medium leading-tight mt-0.5 hidden sm:block">
                {activeGroup.label} / {activeItem.label}
              </p>
            </div>
          </div>

          <span className="text-slate-700 hidden lg:inline">|</span>

          <div className="hidden lg:flex items-center gap-2.5 text-[11px]">
            <div className="flex items-center gap-1.5 bg-slate-950/80 px-2.5 py-1 rounded-md border border-slate-800">
              <span className={`w-2 h-2 rounded-full ${
                maintenanceState?.isMaintenanceMode ? 'bg-amber-400 animate-pulse' : 'bg-emerald-400'
              }`} />
              <span className="font-semibold text-slate-200">
                {maintenanceState?.isMaintenanceMode ? 'MAINTENANCE' : 'OPERATIONAL'}
              </span>
            </div>

            {databaseSafety && (
              <div className="flex items-center gap-1 text-slate-400 font-mono">
                <span>DB:</span>
                <strong className={databaseSafety.upgradeBlocked ? 'text-rose-400' : 'text-emerald-400'}>
                  V{databaseSafety.currentVersion}
                </strong>
              </div>
            )}

            <div className="flex items-center gap-1 text-slate-400 font-mono">
              <span>Dataset:</span>
              <strong className="text-indigo-400">{systemHealth?.activeDatasetVersion || 'Unavailable'}</strong>
            </div>

            <div className="flex items-center gap-1 text-slate-400 font-mono">
              <span>Engine:</span>
              <strong className="text-cyan-400">{activeConfig?.version || 'Unavailable'}</strong>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2.5 shrink-0">
          <button
            type="button"
            onClick={() => refreshOverview()}
            disabled={isLoadingOverview}
            className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded-lg transition cursor-pointer"
            title="Refresh System Telemetry"
          >
            <RefreshCw className={`w-4 h-4 ${isLoadingOverview ? 'animate-spin text-indigo-400' : ''}`} />
          </button>

          <button
            type="button"
            onClick={() => navigateTo('results')}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-200 bg-slate-800 hover:bg-slate-700 hover:text-white border border-slate-700 rounded-lg transition cursor-pointer"
          >
            <ArrowLeft className="w-3.5 h-3.5 text-indigo-400" />
            <span className="hidden sm:inline">Student Portal</span>
          </button>

          <div className="hidden sm:flex items-center gap-2 pl-2 border-l border-slate-800">
            <div className="w-7 h-7 rounded-lg bg-indigo-950 border border-indigo-700/60 flex items-center justify-center font-bold text-indigo-300 text-xs shrink-0">
              {userProfile.name ? userProfile.name.charAt(0) : 'A'}
            </div>
            <div className="text-left leading-tight">
              <span className="text-xs font-bold text-white block truncate max-w-[110px]">
                {userProfile.name || 'Administrator'}
              </span>
              <span className="text-[10px] text-indigo-400 font-mono block">ADMIN</span>
            </div>
          </div>

          <button
            type="button"
            onClick={logout}
            className="p-1.5 hover:bg-red-950/50 hover:text-red-400 text-slate-400 rounded-lg transition border border-transparent hover:border-red-900/50 cursor-pointer"
            title="Sign out"
          >
            <LogOut className="w-4 h-4" />
          </button>
        </div>
      </header>

      {/* 2. BODY: FOUR-GROUP SIDEBAR + WORKSPACE */}
      <div className="flex-1 flex overflow-hidden relative">
        <aside
          aria-label="Admin navigation"
          className={`${isSidebarCollapsed ? 'w-16' : 'w-64'} bg-slate-900/90 border-r border-slate-800/80 flex flex-col shrink-0 transition-all duration-200 z-20 hidden md:flex`}
        >
          <div className="flex-1 overflow-y-auto p-3">
            {renderNavGroups()}
          </div>
          <div className="p-2 border-t border-slate-800">
            <button
              type="button"
              onClick={() => setIsSidebarCollapsed(prev => !prev)}
              className="p-1.5 text-slate-500 hover:text-slate-300 hover:bg-slate-800 rounded transition cursor-pointer text-[10px] w-full flex items-center justify-center gap-1 font-mono"
            >
              <span>{isSidebarCollapsed ? '>>' : '<< Collapse'}</span>
            </button>
          </div>
        </aside>

        {/* Mobile Drawer */}
        {isMobileSidebarOpen && (
          <div className="fixed inset-0 z-40 bg-slate-950/80 backdrop-blur-xs md:hidden flex">
            <div className="w-72 bg-slate-900 border-r border-slate-800 p-4 space-y-4 flex flex-col h-full">
              <div className="flex items-center justify-between pb-3 border-b border-slate-800">
                <span className="font-bold text-white text-sm">Admin Navigation</span>
                <button
                  type="button"
                  onClick={() => setIsMobileSidebarOpen(false)}
                  className="text-slate-400 hover:text-white"
                  aria-label="Close admin navigation"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
              <div className="flex-1 overflow-y-auto">
                {renderNavGroups(() => setIsMobileSidebarOpen(false))}
              </div>
              <div className="pt-3 border-t border-slate-800">
                <button
                  type="button"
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

        {/* Main Scrollable Workspace */}
        <main className="flex-1 overflow-y-auto p-4 sm:p-6 bg-slate-950">
          <div className="max-w-7xl mx-auto space-y-4">
            {/* Breadcrumb & Workspace Header */}
            <nav aria-label="Breadcrumb" className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
              <div className="flex items-center gap-1.5">
                <span>Admin</span>
                <ChevronRight className="w-3 h-3 text-slate-600" />
                <span className="text-indigo-300 font-medium">{activeGroup.label}</span>
                <ChevronRight className="w-3 h-3 text-slate-600" />
                <span className="text-white font-semibold">{activeItem.label}</span>
              </div>
              <span className="text-[11px] text-slate-500 hidden sm:inline">{activeItem.description}</span>
            </nav>

            {children}
          </div>
        </main>
      </div>
    </div>
  );
};
