import React, { useState, useEffect, useCallback } from 'react';
import {
  BarChart3,
  TrendingUp,
  Users,
  Compass,
  Map,
  BookOpen,
  Cpu,
  ShieldCheck,
  Download,
  RefreshCw,
  AlertCircle,
  CheckCircle2,
  ArrowRight,
  Filter,
  Calendar,
  Layers,
  Sparkles,
  HelpCircle,
  FileText
} from 'lucide-react';
import {
  analyticsApi,
  AnalyticsOverviewResponse,
  FunnelResponse,
  FeatureAdoptionResponse,
  CareerAnalyticsResponse,
  RoadmapAnalyticsResponse,
  ResourceAnalyticsResponse,
  AiProductAnalyticsResponse,
  SupportAnalyticsResponse,
  AnalyticsIntegrityReportResponse
} from '../../../api/analytics.api';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { useApp } from '../../../context/AppContext';

interface ProductAnalyticsWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

type AnalyticsSubTab = 'overview' | 'funnels' | 'features' | 'careers' | 'roadmap' | 'resources' | 'ai' | 'integrity';

export const ProductAnalyticsWorkspace: React.FC<ProductAnalyticsWorkspaceProps> = () => {
  const { showToast } = useApp();

  const [activeTab, setActiveTab] = useState<AnalyticsSubTab>('overview');
  const [windowPeriod, setWindowPeriod] = useState<string>('30d');
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isExporting, setIsExporting] = useState<boolean>(false);

  // Data states
  const [overview, setOverview] = useState<AnalyticsOverviewResponse | null>(null);
  const [activationFunnel, setActivationFunnel] = useState<FunnelResponse | null>(null);
  const [discoveryFunnel, setDiscoveryFunnel] = useState<FunnelResponse | null>(null);
  const [featureAdoption, setFeatureAdoption] = useState<FeatureAdoptionResponse | null>(null);
  const [careerAnalytics, setCareerAnalytics] = useState<CareerAnalyticsResponse | null>(null);
  const [roadmapAnalytics, setRoadmapAnalytics] = useState<RoadmapAnalyticsResponse | null>(null);
  const [resourceAnalytics, setResourceAnalytics] = useState<ResourceAnalyticsResponse | null>(null);
  const [aiAnalytics, setAiAnalytics] = useState<AiProductAnalyticsResponse | null>(null);
  const [supportAnalytics, setSupportAnalytics] = useState<SupportAnalyticsResponse | null>(null);
  const [integrityReport, setIntegrityReport] = useState<AnalyticsIntegrityReportResponse | null>(null);

  const fetchAnalytics = useCallback(async () => {
    setIsLoading(true);
    try {
      const [
        ov,
        actFn,
        discFn,
        feat,
        career,
        rdmp,
        res,
        ai,
        supp,
        integ
      ] = await Promise.all([
        analyticsApi.getOverview(windowPeriod),
        analyticsApi.getFunnel('ACTIVATION', windowPeriod),
        analyticsApi.getFunnel('DISCOVERY', windowPeriod),
        analyticsApi.getFeatureAdoption(windowPeriod),
        analyticsApi.getCareerAnalytics(windowPeriod),
        analyticsApi.getRoadmapAnalytics(windowPeriod),
        analyticsApi.getResourceAnalytics(windowPeriod),
        analyticsApi.getAiAnalytics(windowPeriod),
        analyticsApi.getSupportAnalytics(windowPeriod),
        analyticsApi.getIntegrityReport()
      ]);

      setOverview(ov);
      setActivationFunnel(actFn);
      setDiscoveryFunnel(discFn);
      setFeatureAdoption(feat);
      setCareerAnalytics(career);
      setRoadmapAnalytics(rdmp);
      setResourceAnalytics(res);
      setAiAnalytics(ai);
      setSupportAnalytics(supp);
      setIntegrityReport(integ);
    } catch (err: any) {
      showToast(err?.message || 'Failed to load product analytics', 'error');
    } finally {
      setIsLoading(false);
    }
  }, [windowPeriod, showToast]);

  useEffect(() => {
    fetchAnalytics();
  }, [fetchAnalytics]);

  const handleExportCsv = async () => {
    setIsExporting(true);
    try {
      const csvText = await analyticsApi.exportCsv(windowPeriod);
      const blob = new Blob([csvText], { type: 'text/csv;charset=utf-8;' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', `skillpilot_product_analytics_${windowPeriod}_${Date.now()}.csv`);
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      showToast('Export downloaded successfully', 'success');
    } catch (err: any) {
      showToast(err?.message || 'CSV export failed', 'error');
    } finally {
      setIsExporting(false);
    }
  };

  const navTabs: { id: AnalyticsSubTab; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
    { id: 'overview', label: 'Executive Summary', icon: BarChart3 },
    { id: 'funnels', label: 'User Funnels', icon: TrendingUp },
    { id: 'features', label: 'Feature Adoption', icon: Layers },
    { id: 'careers', label: 'Career Exploration', icon: Compass },
    { id: 'roadmap', label: 'Roadmap Execution', icon: Map },
    { id: 'resources', label: 'Learning Catalog', icon: BookOpen },
    { id: 'ai', label: 'AI Telemetry', icon: Cpu },
    { id: 'integrity', label: 'Data Hygiene', icon: ShieldCheck }
  ];

  return (
    <div className="flex-1 overflow-y-auto p-6 space-y-6 bg-slate-950 text-slate-100">
      {/* Workspace Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 pb-4 border-b border-slate-800">
        <div>
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-indigo-600/20 text-indigo-400 rounded-xl border border-indigo-500/30">
              <BarChart3 className="w-5 h-5" />
            </div>
            <h1 className="text-xl font-bold tracking-tight text-white">Product Analytics & Behavior Intelligence</h1>
          </div>
          <p className="text-xs text-slate-400 mt-1">
            Authoritative behavioral telemetry, conversion funnels, feature adoption, and AI operational usage
          </p>
        </div>

        {/* Controls: Time Window & Actions */}
        <div className="flex items-center gap-3">
          <div className="flex items-center gap-1.5 bg-slate-900 border border-slate-800 rounded-xl px-2.5 py-1.5 text-xs text-slate-300">
            <Calendar className="w-3.5 h-3.5 text-slate-400" />
            <select
              value={windowPeriod}
              onChange={(e) => setWindowPeriod(e.target.value)}
              className="bg-transparent border-none text-xs font-semibold text-white focus:outline-hidden cursor-pointer"
            >
              <option value="7d" className="bg-slate-900 text-white">Last 7 Days</option>
              <option value="14d" className="bg-slate-900 text-white">Last 14 Days</option>
              <option value="30d" className="bg-slate-900 text-white">Last 30 Days</option>
              <option value="90d" className="bg-slate-900 text-white">Last 90 Days</option>
              <option value="all" className="bg-slate-900 text-white">All Time</option>
            </select>
          </div>

          <button
            onClick={fetchAnalytics}
            disabled={isLoading}
            className="flex items-center gap-1.5 px-3 py-1.5 bg-slate-900 hover:bg-slate-800 border border-slate-800 rounded-xl text-xs font-medium text-slate-200 transition cursor-pointer disabled:opacity-50"
            title="Refresh Analytics"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin text-indigo-400' : ''}`} />
            <span>Refresh</span>
          </button>

          <button
            onClick={handleExportCsv}
            disabled={isExporting}
            className="flex items-center gap-1.5 px-3 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl text-xs font-semibold transition shadow-xs cursor-pointer disabled:opacity-50"
          >
            <Download className="w-3.5 h-3.5" />
            <span>{isExporting ? 'Exporting...' : 'Export CSV'}</span>
          </button>
        </div>
      </div>

      {/* Primary KPI Ribbon */}
      <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-8 gap-3">
        {[
          { label: 'Total Events', value: overview?.totalEvents ?? 0, icon: BarChart3, color: 'text-indigo-400' },
          { label: 'Active Users', value: overview?.activeUsers ?? 0, icon: Users, color: 'text-blue-400' },
          { label: 'New Signups', value: overview?.newUsers ?? 0, icon: Users, color: 'text-emerald-400' },
          { label: 'Discovery Done', value: overview?.discoveryCompletions ?? 0, icon: Compass, color: 'text-amber-400' },
          { label: 'Target Selected', value: overview?.targetSelections ?? 0, icon: TrendingUp, color: 'text-purple-400' },
          { label: 'Roadmaps Gen', value: overview?.roadmapsGenerated ?? 0, icon: Map, color: 'text-cyan-400' },
          { label: 'Tasks Finished', value: overview?.tasksCompleted ?? 0, icon: CheckCircle2, color: 'text-emerald-400' },
          { label: 'Resource Clicks', value: overview?.resourcesOpened ?? 0, icon: BookOpen, color: 'text-rose-400' }
        ].map((kpi, idx) => {
          const Icon = kpi.icon;
          return (
            <div key={idx} className="p-3.5 bg-slate-900/80 border border-slate-800/80 rounded-2xl flex flex-col justify-between">
              <div className="flex items-center justify-between text-slate-400 mb-2">
                <span className="text-[11px] font-medium truncate">{kpi.label}</span>
                <Icon className={`w-3.5 h-3.5 ${kpi.color}`} />
              </div>
              <div className="text-xl font-bold text-white tracking-tight">
                {isLoading ? '...' : kpi.value.toLocaleString()}
              </div>
            </div>
          );
        })}
      </div>

      {/* Sub-tab Navigation */}
      <div className="flex items-center gap-1 overflow-x-auto pb-1 border-b border-slate-800/80">
        {navTabs.map((tab) => {
          const Icon = tab.icon;
          const isActive = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              onClick={() => setActiveTab(tab.id)}
              className={`flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-semibold whitespace-nowrap transition cursor-pointer ${
                isActive
                  ? 'bg-indigo-600 text-white shadow-xs'
                  : 'text-slate-400 hover:text-slate-200 hover:bg-slate-900'
              }`}
            >
              <Icon className="w-3.5 h-3.5" />
              <span>{tab.label}</span>
            </button>
          );
        })}
      </div>

      {/* Tab 1: Executive Summary */}
      {activeTab === 'overview' && (
        <div className="space-y-6">
          {/* Daily Activity Timeline */}
          <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-white">Daily Behavioral Activity Trend</h3>
                <p className="text-xs text-slate-400">Events and active user volume per day</p>
              </div>
              <span className="text-xs text-indigo-400 font-medium">Window: {windowPeriod}</span>
            </div>

            {(() => {
              const activityPoints = overview?.dailyActivity || overview?.timeline || [];
              if (activityPoints.length === 0) {
                return (
                  <div className="py-8 text-center text-slate-500 text-xs">
                    No activity records found in this window yet.
                  </div>
                );
              }
              const maxEvents = Math.max(...activityPoints.map(t => (t.eventCount ?? t.totalEvents ?? 0)), 1);
              return (
                <div className="space-y-2 pt-2">
                  <div className="grid grid-cols-12 text-[10px] font-bold text-slate-500 uppercase pb-1 border-b border-slate-800">
                    <div className="col-span-3">Date</div>
                    <div className="col-span-6">Event Activity Bar</div>
                    <div className="col-span-3 text-right">Events / Active Users</div>
                  </div>
                  {activityPoints.slice(-14).map((pt, i) => {
                    const count = pt.eventCount ?? pt.totalEvents ?? 0;
                    const pct = Math.min(100, Math.round((count / maxEvents) * 100));
                    return (
                      <div key={i} className="grid grid-cols-12 items-center text-xs py-1 hover:bg-slate-800/40 rounded-lg px-1 transition">
                        <div className="col-span-3 font-mono text-slate-300 text-[11px]">{pt.date}</div>
                        <div className="col-span-6 pr-4">
                          <div className="w-full bg-slate-800 rounded-full h-2 overflow-hidden">
                            <div className="bg-indigo-500 h-2 rounded-full transition-all" style={{ width: `${pct}%` }} />
                          </div>
                        </div>
                        <div className="col-span-3 text-right font-mono text-[11px]">
                          <span className="text-white font-bold">{count}</span>
                          <span className="text-slate-500"> / </span>
                          <span className="text-blue-400">{pt.activeUsers} u</span>
                        </div>
                      </div>
                    );
                  })}
                </div>
              );
            })()}
          </div>

          {/* Quick Pillar Diagnostics */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div className="p-4 bg-slate-900/60 border border-slate-800 rounded-2xl space-y-2">
              <div className="flex items-center gap-2 text-indigo-400 font-semibold text-xs">
                <Cpu className="w-4 h-4" />
                <span>AI Operational Summary</span>
              </div>
              <div className="text-2xl font-bold text-white">
                {overview?.aiRequests ?? 0} <span className="text-xs text-slate-400 font-normal">total requests</span>
              </div>
              <div className="text-xs text-slate-400">
                Fallbacks: <span className="text-amber-400 font-semibold">{overview?.aiFallbacks ?? 0}</span> ({overview?.aiRequests && overview.aiRequests > 0 ? Math.round(((overview.aiFallbacks || 0) / overview.aiRequests) * 1000) / 10 : 0}%)
              </div>
            </div>

            <div className="p-4 bg-slate-900/60 border border-slate-800 rounded-2xl space-y-2">
              <div className="flex items-center gap-2 text-emerald-400 font-semibold text-xs">
                <Map className="w-4 h-4" />
                <span>Roadmap Execution</span>
              </div>
              <div className="text-2xl font-bold text-white">
                {overview?.tasksCompleted ?? 0} <span className="text-xs text-slate-400 font-normal">tasks completed</span>
              </div>
              <div className="text-xs text-slate-400">
                Generated: <span className="text-slate-200 font-semibold">{overview?.roadmapsGenerated ?? 0}</span> roadmaps
              </div>
            </div>

            <div className="p-4 bg-slate-900/60 border border-slate-800 rounded-2xl space-y-2">
              <div className="flex items-center gap-2 text-rose-400 font-semibold text-xs">
                <HelpCircle className="w-4 h-4" />
                <span>Support Volume</span>
              </div>
              <div className="text-2xl font-bold text-white">
                {overview?.supportTicketsCreated ?? 0} <span className="text-xs text-slate-400 font-normal">tickets created</span>
              </div>
              <div className="text-xs text-slate-400">
                Active tickets in current window
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Tab 2: User Funnels */}
      {activeTab === 'funnels' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Funnel A: Activation */}
          <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-white">User Activation Funnel</h3>
                <p className="text-xs text-slate-400">Registration → Sign In → Profile Setup</p>
              </div>
              <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${
                (activationFunnel?.coverageStatus || activationFunnel?.dataCoverageStatus) === 'INSUFFICIENT_DATA'
                  ? 'bg-amber-950 text-amber-300 border border-amber-800'
                  : 'bg-emerald-950 text-emerald-300 border border-emerald-800'
              }`}>
                {activationFunnel?.coverageStatus || activationFunnel?.dataCoverageStatus || 'SUFFICIENT_DATA'}
              </span>
            </div>

            <div className="space-y-4 pt-2">
              {activationFunnel?.steps.map((step, idx) => {
                const stepUsers = step.uniqueUsers ?? step.userCount ?? 0;
                const maxUsers = (activationFunnel.steps[0]?.uniqueUsers ?? activationFunnel.steps[0]?.userCount ?? 1) || 1;
                const widthPct = Math.max(8, Math.min(100, Math.round((stepUsers / maxUsers) * 100)));
                const convRate = step.conversionFromPrevious ?? step.stepConversionRate ?? 0;
                return (
                  <div key={idx} className="space-y-1.5">
                    <div className="flex items-center justify-between text-xs">
                      <span className="font-semibold text-slate-200">
                        {idx + 1}. {step.stepName}
                      </span>
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-white font-bold">{stepUsers} users</span>
                        {idx > 0 && (
                          <span className="text-[10px] font-mono text-slate-400 bg-slate-800 px-1.5 py-0.5 rounded-md">
                            {convRate}% conv
                          </span>
                        )}
                      </div>
                    </div>
                    <div className="w-full bg-slate-800 rounded-full h-2.5 overflow-hidden">
                      <div
                        className="bg-indigo-600 h-2.5 rounded-full transition-all"
                        style={{ width: `${widthPct}%` }}
                      />
                    </div>
                  </div>
                );
              })}
            </div>

            <div className="pt-2 border-t border-slate-800 flex justify-between text-xs text-slate-400">
              <span>Overall Activation Conversion:</span>
              <span className="font-bold text-indigo-400">
                {activationFunnel?.overallConversionRate != null ? `${activationFunnel.overallConversionRate}%` : 'INSUFFICIENT_DATA'}
              </span>
            </div>
          </div>

          {/* Funnel B: Discovery & Execution */}
          <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-white">Career Discovery & Execution Funnel</h3>
                <p className="text-xs text-slate-400">Matches Viewed → Target Selected → Roadmap → Task Complete</p>
              </div>
              <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${
                (discoveryFunnel?.coverageStatus || discoveryFunnel?.dataCoverageStatus) === 'INSUFFICIENT_DATA'
                  ? 'bg-amber-950 text-amber-300 border border-amber-800'
                  : 'bg-emerald-950 text-emerald-300 border border-emerald-800'
              }`}>
                {discoveryFunnel?.coverageStatus || discoveryFunnel?.dataCoverageStatus || 'SUFFICIENT_DATA'}
              </span>
            </div>

            <div className="space-y-4 pt-2">
              {discoveryFunnel?.steps.map((step, idx) => {
                const stepUsers = step.uniqueUsers ?? step.userCount ?? 0;
                const maxUsers = (discoveryFunnel.steps[0]?.uniqueUsers ?? discoveryFunnel.steps[0]?.userCount ?? 1) || 1;
                const widthPct = Math.max(8, Math.min(100, Math.round((stepUsers / maxUsers) * 100)));
                const convRate = step.conversionFromPrevious ?? step.stepConversionRate ?? 0;
                return (
                  <div key={idx} className="space-y-1.5">
                    <div className="flex items-center justify-between text-xs">
                      <span className="font-semibold text-slate-200">
                        {idx + 1}. {step.stepName}
                      </span>
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-white font-bold">{stepUsers} users</span>
                        {idx > 0 && (
                          <span className="text-[10px] font-mono text-slate-400 bg-slate-800 px-1.5 py-0.5 rounded-md">
                            {convRate}% conv
                          </span>
                        )}
                      </div>
                    </div>
                    <div className="w-full bg-slate-800 rounded-full h-2.5 overflow-hidden">
                      <div
                        className="bg-emerald-600 h-2.5 rounded-full transition-all"
                        style={{ width: `${widthPct}%` }}
                      />
                    </div>
                  </div>
                );
              })}
            </div>

            <div className="pt-2 border-t border-slate-800 flex justify-between text-xs text-slate-400">
              <span>Overall End-to-End Execution Rate:</span>
              <span className="font-bold text-emerald-400">
                {discoveryFunnel?.overallConversionRate != null ? `${discoveryFunnel.overallConversionRate}%` : 'INSUFFICIENT_DATA'}
              </span>
            </div>
          </div>
        </div>
      )}

      {/* Tab 3: Feature Adoption */}
      {activeTab === 'features' && (
        <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-bold text-white">Feature Adoption & Penetration</h3>
              <p className="text-xs text-slate-400">Relative user engagement across platform functional areas</p>
            </div>
            <span className="text-xs text-slate-400">
              Active Users Base: <strong className="text-white">{featureAdoption?.activeUsers ?? 0}</strong>
            </span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-800 text-slate-400 uppercase text-[10px] font-bold">
                  <th className="py-2.5 px-3">Feature Domain</th>
                  <th className="py-2.5 px-3">Total Interactions</th>
                  <th className="py-2.5 px-3">Unique Users</th>
                  <th className="py-2.5 px-3">Adoption Rate</th>
                  <th className="py-2.5 px-3">Penetration Gauge</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {featureAdoption?.features && featureAdoption.features.length > 0 ? (
                  featureAdoption.features.map((feat, idx) => (
                    <tr key={idx} className="hover:bg-slate-800/40 transition">
                      <td className="py-3 px-3 font-semibold text-slate-200">{feat.featureName}</td>
                      <td className="py-3 px-3 font-mono text-white font-bold">{feat.totalEvents.toLocaleString()}</td>
                      <td className="py-3 px-3 font-mono text-indigo-400">{feat.uniqueUsers.toLocaleString()}</td>
                      <td className="py-3 px-3 font-mono font-semibold text-emerald-400">{feat.adoptionPercentage}%</td>
                      <td className="py-3 px-3 w-48">
                        <div className="w-full bg-slate-800 rounded-full h-2 overflow-hidden">
                          <div
                            className="bg-indigo-500 h-2 rounded-full"
                            style={{ width: `${Math.min(100, feat.adoptionPercentage)}%` }}
                          />
                        </div>
                      </td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan={5} className="py-8 text-center text-slate-500">
                      No feature interactions logged in this period.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Tab 4: Career Exploration */}
      {activeTab === 'careers' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Top Targeted Careers */}
          <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-white">Top Targeted Careers</h3>
                <p className="text-xs text-slate-400">Careers explicitly chosen as primary learning goals</p>
              </div>
              <span className="text-xs font-mono text-indigo-400 font-bold">
                Total Selections: {careerAnalytics?.totalTargetSelections ?? 0}
              </span>
            </div>

            <div className="space-y-2 pt-2">
              {careerAnalytics?.topTargetedCareers && careerAnalytics.topTargetedCareers.length > 0 ? (
                careerAnalytics.topTargetedCareers.map((item, idx) => (
                  <div key={idx} className="p-3 bg-slate-800/40 border border-slate-800/80 rounded-xl flex items-center justify-between text-xs">
                    <div className="flex items-center gap-2.5">
                      <span className="w-5 h-5 rounded-md bg-indigo-950 text-indigo-400 border border-indigo-800 flex items-center justify-center font-mono font-bold text-[10px]">
                        {idx + 1}
                      </span>
                      <span className="font-semibold text-slate-200">{item.entityName}</span>
                    </div>
                    <div className="flex items-center gap-3 font-mono">
                      <span className="text-slate-400">{item.uniqueUsers} users</span>
                      <span className="text-indigo-400 font-bold">{item.eventCount} targets</span>
                    </div>
                  </div>
                ))
              ) : (
                <div className="py-8 text-center text-slate-500 text-xs">
                  Not enough targeting data yet in this window.
                </div>
              )}
            </div>
          </div>

          {/* Top Saved Careers */}
          <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-white">Top Bookmarked Careers</h3>
                <p className="text-xs text-slate-400">Roles saved by users to watchlist</p>
              </div>
              <span className="text-xs font-mono text-purple-400 font-bold">
                Total Saved: {careerAnalytics?.totalCareersSaved ?? 0}
              </span>
            </div>

            <div className="space-y-2 pt-2">
              {careerAnalytics?.topSavedCareers && careerAnalytics.topSavedCareers.length > 0 ? (
                careerAnalytics.topSavedCareers.map((item, idx) => (
                  <div key={idx} className="p-3 bg-slate-800/40 border border-slate-800/80 rounded-xl flex items-center justify-between text-xs">
                    <div className="flex items-center gap-2.5">
                      <span className="w-5 h-5 rounded-md bg-purple-950 text-purple-400 border border-purple-800 flex items-center justify-center font-mono font-bold text-[10px]">
                        {idx + 1}
                      </span>
                      <span className="font-semibold text-slate-200">{item.entityName}</span>
                    </div>
                    <div className="flex items-center gap-3 font-mono">
                      <span className="text-slate-400">{item.uniqueUsers} users</span>
                      <span className="text-purple-400 font-bold">{item.eventCount} saves</span>
                    </div>
                  </div>
                ))
              ) : (
                <div className="py-8 text-center text-slate-500 text-xs">
                  Not enough bookmarked data yet in this window.
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Tab 5: Roadmap Execution */}
      {activeTab === 'roadmap' && (
        <div className="space-y-6">
          <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-7 gap-3">
            {[
              { label: 'Roadmaps Generated', value: roadmapAnalytics?.roadmapsGenerated ?? 0, color: 'text-indigo-400' },
              { label: 'Regenerated', value: roadmapAnalytics?.roadmapsRegenerated ?? 0, color: 'text-blue-400' },
              { label: 'Tasks Started', value: roadmapAnalytics?.tasksStarted ?? 0, color: 'text-cyan-400' },
              { label: 'Tasks Completed', value: roadmapAnalytics?.tasksCompleted ?? 0, color: 'text-emerald-400' },
              { label: 'Tasks Skipped', value: roadmapAnalytics?.tasksSkipped ?? 0, color: 'text-amber-400' },
              { label: 'Tasks Deferred', value: roadmapAnalytics?.tasksDeferred ?? 0, color: 'text-purple-400' },
              { label: 'Tasks Moved', value: roadmapAnalytics?.tasksMoved ?? 0, color: 'text-rose-400' }
            ].map((stat, i) => (
              <div key={i} className="p-3 bg-slate-900 border border-slate-800 rounded-xl">
                <div className="text-[10px] text-slate-400 uppercase font-semibold">{stat.label}</div>
                <div className={`text-xl font-bold font-mono mt-1 ${stat.color}`}>
                  {stat.value.toLocaleString()}
                </div>
              </div>
            ))}
          </div>

          <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
            <h3 className="text-sm font-bold text-white">Execution Completion Ratio</h3>
            <p className="text-xs text-slate-400">
              Ratio of completed tasks vs total disposition (completed + skipped + deferred)
            </p>

            <div className="p-4 bg-slate-950 rounded-xl border border-slate-800 flex items-center justify-between">
              <div>
                <span className="text-xs text-slate-400">Task Completion Velocity</span>
                <div className="text-2xl font-bold font-mono text-emerald-400 mt-0.5">
                  {roadmapAnalytics?.taskCompletionRatio != null ? `${roadmapAnalytics.taskCompletionRatio}%` : 'INSUFFICIENT_DATA'}
                </div>
              </div>
              <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${
                roadmapAnalytics?.dataCoverageStatus === 'INSUFFICIENT_DATA'
                  ? 'bg-amber-950 text-amber-300 border border-amber-800'
                  : 'bg-emerald-950 text-emerald-300 border border-emerald-800'
              }`}>
                {roadmapAnalytics?.dataCoverageStatus || 'SUFFICIENT_DATA'}
              </span>
            </div>
          </div>
        </div>
      )}

      {/* Tab 6: Learning Resources */}
      {activeTab === 'resources' && (
        <div className="space-y-6">
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
            <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl">
              <span className="text-xs text-slate-400 font-medium">Resources Opened</span>
              <div className="text-2xl font-bold font-mono text-indigo-400 mt-1">
                {resourceAnalytics?.resourcesOpened ?? 0}
              </div>
            </div>
            <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl">
              <span className="text-xs text-slate-400 font-medium">Resources Saved</span>
              <div className="text-2xl font-bold font-mono text-purple-400 mt-1">
                {resourceAnalytics?.resourcesSaved ?? 0}
              </div>
            </div>
            <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl">
              <span className="text-xs text-slate-400 font-medium">Resources Unsaved</span>
              <div className="text-2xl font-bold font-mono text-slate-400 mt-1">
                {resourceAnalytics?.resourcesUnsaved ?? 0}
              </div>
            </div>
            <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl">
              <span className="text-xs text-slate-400 font-medium">Ratings Submitted</span>
              <div className="text-2xl font-bold font-mono text-amber-400 mt-1">
                {resourceAnalytics?.resourcesRated ?? 0}
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-3">
              <h3 className="text-sm font-bold text-white">Top Opened Learning Resources</h3>
              <div className="space-y-2">
                {resourceAnalytics?.topOpenedResources && resourceAnalytics.topOpenedResources.length > 0 ? (
                  resourceAnalytics.topOpenedResources.map((res, i) => (
                    <div key={i} className="p-3 bg-slate-800/40 border border-slate-800/80 rounded-xl flex items-center justify-between text-xs">
                      <span className="font-semibold text-slate-200">{res.entityName}</span>
                      <span className="font-mono text-indigo-400 font-bold">{res.eventCount} opens</span>
                    </div>
                  ))
                ) : (
                  <div className="py-6 text-center text-slate-500 text-xs">No resource open data yet.</div>
                )}
              </div>
            </div>

            <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-3">
              <h3 className="text-sm font-bold text-white">Top Saved Resources</h3>
              <div className="space-y-2">
                {resourceAnalytics?.topSavedResources && resourceAnalytics.topSavedResources.length > 0 ? (
                  resourceAnalytics.topSavedResources.map((res, i) => (
                    <div key={i} className="p-3 bg-slate-800/40 border border-slate-800/80 rounded-xl flex items-center justify-between text-xs">
                      <span className="font-semibold text-slate-200">{res.entityName}</span>
                      <span className="font-mono text-purple-400 font-bold">{res.eventCount} saves</span>
                    </div>
                  ))
                ) : (
                  <div className="py-6 text-center text-slate-500 text-xs">No resource save data yet.</div>
                )}
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Tab 7: AI Telemetry */}
      {activeTab === 'ai' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
            <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl">
              <span className="text-xs text-slate-400 font-medium">Total AI Requests</span>
              <div className="text-2xl font-bold font-mono text-white mt-1">
                {aiAnalytics?.totalRequests ?? 0}
              </div>
            </div>
            <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl">
              <span className="text-xs text-slate-400 font-medium">Gemini Primary Responses</span>
              <div className="text-2xl font-bold font-mono text-indigo-400 mt-1">
                {aiAnalytics?.successfulResponses ?? 0}
              </div>
            </div>
            <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl">
              <span className="text-xs text-slate-400 font-medium">Deterministic Rule Fallbacks</span>
              <div className="text-2xl font-bold font-mono text-amber-400 mt-1">
                {aiAnalytics?.fallbackResponses ?? 0}
              </div>
            </div>
            <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl">
              <span className="text-xs text-slate-400 font-medium">Fallback Rate</span>
              <div className="text-2xl font-bold font-mono text-emerald-400 mt-1">
                {aiAnalytics?.fallbackRate ?? 0}%
              </div>
            </div>
          </div>

          <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
            <h3 className="text-sm font-bold text-white">Requests by Context / Use Case</h3>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              {aiAnalytics?.requestsByUseCase && Object.keys(aiAnalytics.requestsByUseCase).length > 0 ? (
                Object.entries(aiAnalytics.requestsByUseCase).map(([useCase, count]) => (
                  <div key={useCase} className="p-3.5 bg-slate-950 border border-slate-800 rounded-xl flex items-center justify-between text-xs">
                    <span className="font-semibold text-slate-300">{useCase}</span>
                    <span className="font-mono text-indigo-400 font-bold">{count} calls</span>
                  </div>
                ))
              ) : (
                <div className="col-span-3 py-6 text-center text-slate-500 text-xs">
                  No AI request telemetry logged in this period.
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Tab 8: Data Hygiene & Integrity */}
      {activeTab === 'integrity' && (
        <div className="p-5 bg-slate-900/80 border border-slate-800 rounded-2xl space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-bold text-white">Analytics Pipeline Data Hygiene & Integrity</h3>
              <p className="text-xs text-slate-400">Enforcement of taxonomy, privacy scrubbing, and future timestamp bounds</p>
            </div>
            <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${
              integrityReport?.status === 'HEALTHY'
                ? 'bg-emerald-950 text-emerald-300 border border-emerald-800'
                : 'bg-amber-950 text-amber-300 border border-amber-800'
            }`}>
              {integrityReport?.status || 'HEALTHY'}
            </span>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 pt-2">
            <div className="p-3.5 bg-slate-950 border border-slate-800 rounded-xl">
              <span className="text-[11px] text-slate-400 font-medium">Total Events Recorded</span>
              <div className="text-xl font-bold font-mono text-white mt-1">
                {integrityReport?.totalEventsTracked.toLocaleString() ?? 0}
              </div>
            </div>
            <div className="p-3.5 bg-slate-950 border border-slate-800 rounded-xl">
              <span className="text-[11px] text-slate-400 font-medium">Future Timestamps Clamped</span>
              <div className="text-xl font-bold font-mono text-amber-400 mt-1">
                {integrityReport?.futureTimestampCount ?? 0}
              </div>
            </div>
            <div className="p-3.5 bg-slate-950 border border-slate-800 rounded-xl">
              <span className="text-[11px] text-slate-400 font-medium">Sensitive Keys Scrubbed</span>
              <div className="text-xl font-bold font-mono text-blue-400 mt-1">
                {integrityReport?.prohibitedKeyDetections ?? 0}
              </div>
            </div>
            <div className="p-3.5 bg-slate-950 border border-slate-800 rounded-xl">
              <span className="text-[11px] text-slate-400 font-medium">Idempotent Deduplications</span>
              <div className="text-xl font-bold font-mono text-purple-400 mt-1">
                {integrityReport?.duplicateIdempotencyCount ?? 0}
              </div>
            </div>
          </div>

          <div className="space-y-2 pt-2">
            <h4 className="text-xs font-bold text-slate-300">Integrity & Quarantine Diagnostics</h4>
            {integrityReport?.integrityWarnings && integrityReport.integrityWarnings.length > 0 ? (
              integrityReport.integrityWarnings.map((warn, i) => (
                <div key={i} className="p-3 bg-amber-950/20 border border-amber-900/50 rounded-xl flex items-center gap-2 text-xs text-amber-300">
                  <AlertCircle className="w-4 h-4 shrink-0" />
                  <span>{warn}</span>
                </div>
              ))
            ) : (
              <div className="p-3 bg-emerald-950/20 border border-emerald-900/50 rounded-xl flex items-center gap-2 text-xs text-emerald-300">
                <CheckCircle2 className="w-4 h-4 shrink-0" />
                <span>All event streams conform strictly to canonical taxonomy and privacy bounds.</span>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
