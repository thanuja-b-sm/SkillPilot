import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  ArrowRight,
  GitBranch,
  HelpCircle,
  Loader2,
  RefreshCw,
  ShieldCheck,
} from 'lucide-react';
import { adminPhase3Api } from '../../assessment-v2/api';
import type {
  AdminAssessmentOverviewDto,
  AdminVersionDetailDto,
  AdminVersionSummaryDto,
} from '../../assessment-v2/types';

interface AssessmentWorkspaceProps {
  onNavigate?: (workspace: string) => void;
}

export const AssessmentWorkspace: React.FC<AssessmentWorkspaceProps> = ({ onNavigate }) => {
  const [overview, setOverview] = useState<AdminAssessmentOverviewDto | null>(null);
  const [versions, setVersions] = useState<AdminVersionSummaryDto[]>([]);
  const [selectedVersionId, setSelectedVersionId] = useState<string>('');
  const [detail, setDetail] = useState<AdminVersionDetailDto | null>(null);
  const [activeTab, setActiveTab] = useState<'items' | 'rules'>('items');
  const [levelFilter, setLevelFilter] = useState<'ALL' | 'LEVEL_1' | 'LEVEL_2'>('ALL');
  const [domainFilter, setDomainFilter] = useState<'ALL' | 'RIASEC' | 'WORK_VALUE'>('ALL');
  const [loading, setLoading] = useState(true);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadSummary = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, vers] = await Promise.all([
        adminPhase3Api.getAssessmentOverview(),
        adminPhase3Api.listVersions(),
      ]);
      setOverview(ov);
      setVersions(vers);
      const defaultId = ov.publishedVersionId ?? vers[0]?.id ?? '';
      setSelectedVersionId(prev => prev || defaultId);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load Phase 3 assessment overview.');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadDetail = useCallback(async (versionId: string) => {
    if (!versionId) {
      setDetail(null);
      return;
    }
    setLoadingDetail(true);
    setError(null);
    try {
      const d = await adminPhase3Api.getVersionDetails(versionId);
      setDetail(d);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load assessment version details.');
    } finally {
      setLoadingDetail(false);
    }
  }, []);

  useEffect(() => {
    loadSummary();
  }, [loadSummary]);

  useEffect(() => {
    if (selectedVersionId) {
      loadDetail(selectedVersionId);
    }
  }, [selectedVersionId, loadDetail]);

  const filteredItems = useMemo(() => {
    if (!detail) return [];
    return detail.items.filter(item => {
      const matchesLevel = levelFilter === 'ALL' || item.level === levelFilter;
      const matchesDomain = domainFilter === 'ALL' || item.constructDomain === domainFilter;
      return matchesLevel && matchesDomain;
    });
  }, [detail, levelFilter, domainFilter]);

  return (
    <div className="space-y-6" data-testid="admin-assessment-workspace">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <h2 className="text-lg font-bold text-white flex items-center gap-2">
            <HelpCircle className="w-5 h-5 text-indigo-400" />
            Progressive Assessment (Phase 3)
          </h2>
          <p className="text-xs text-slate-400 mt-0.5">
            Read-only inspector for published discovery versions, Level 1 &amp; Level 2 items, adaptive branching rules, and real student session telemetry.
          </p>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={() => {
              loadSummary();
              if (selectedVersionId) loadDetail(selectedVersionId);
            }}
            disabled={loading}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-200 bg-slate-800 hover:bg-slate-700 border border-slate-700 rounded-lg cursor-pointer disabled:opacity-60"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
          {onNavigate && (
            <button
              type="button"
              onClick={() => onNavigate('evidence')}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg cursor-pointer"
            >
              <ShieldCheck className="w-3.5 h-3.5" />
              Evidence Verification
              <ArrowRight className="w-3.5 h-3.5" />
            </button>
          )}
        </div>
      </div>

      {error && (
        <div role="alert" className="p-3 rounded-xl bg-rose-950/60 border border-rose-800 text-rose-200 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Boundary / Provenance Note */}
      <div className="p-3.5 rounded-xl bg-slate-900 border border-indigo-800/50 text-xs text-slate-300 leading-relaxed">
        <strong className="text-indigo-300">Authoritative data boundary:</strong>{' '}
        Discovery assessment responses create exploratory <code className="text-slate-200">StudentInterestProfile</code> records (RIASEC &amp; Work Values) consumed by Phase 4 <strong>Career Suitability</strong>. They never create verified skill evidence or alter skill proficiency; proficiency and verification status are managed strictly in <strong>Evidence Verification</strong>.
      </div>

      {/* Overview KPIs */}
      {loading ? (
        <div className="py-10 flex justify-center">
          <Loader2 className="w-5 h-5 animate-spin text-indigo-400" />
        </div>
      ) : overview ? (
        <div className="grid grid-cols-2 lg:grid-cols-5 gap-3 text-xs">
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-400">Published Version</span>
            <p className="text-sm font-bold text-white font-mono">
              {overview.publishedVersionCode || 'None'}
            </p>
            <p className="text-[11px] text-slate-500">{overview.versionCount} total version(s)</p>
          </div>

          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-400">Active Items</span>
            <p className="text-lg font-bold text-white font-mono">{overview.activeItemCount}</p>
            <p className="text-[11px] text-slate-500">
              L1: {overview.level1ItemCount} · L2: {overview.level2ItemCount}
            </p>
          </div>

          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-400">Construct Split</span>
            <p className="text-sm font-bold text-white font-mono">
              R:{overview.riasecItemCount} / WV:{overview.workValueItemCount}
            </p>
            <p className="text-[11px] text-slate-500">RIASEC vs Work Values</p>
          </div>

          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-400">Adaptive Rules</span>
            <p className="text-lg font-bold text-white font-mono">{overview.activeRuleCount}</p>
            <p className="text-[11px] text-slate-500">Deterministic L2 triggers</p>
          </div>

          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-400">Student Sessions</span>
            <p className="text-lg font-bold text-emerald-400 font-mono">{overview.completedSessions}</p>
            <p className="text-[11px] text-slate-500">
              {overview.totalSessions} total · {overview.currentInterestProfileCount} current profiles
            </p>
          </div>
        </div>
      ) : null}

      {/* Version Selector + Tabs */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-4 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <label className="text-xs text-slate-400 font-medium" htmlFor="assessment-version-select">
              Version:
            </label>
            <select
              id="assessment-version-select"
              value={selectedVersionId}
              onChange={e => setSelectedVersionId(e.target.value)}
              className="rounded-lg bg-slate-950 border border-slate-700 text-xs text-white px-3 py-1.5 font-mono"
            >
              {versions.map(v => (
                <option key={v.id} value={v.id}>
                  {v.versionCode} ({v.status}) — {v.itemCount} items
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-center gap-1 bg-slate-950 p-1 rounded-lg border border-slate-800 text-xs">
            <button
              type="button"
              onClick={() => setActiveTab('items')}
              className={`px-3 py-1.5 rounded-md font-semibold cursor-pointer ${
                activeTab === 'items' ? 'bg-indigo-600 text-white' : 'text-slate-400 hover:text-white'
              }`}
            >
              Items ({detail?.items.length ?? 0})
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('rules')}
              className={`px-3 py-1.5 rounded-md font-semibold flex items-center gap-1.5 cursor-pointer ${
                activeTab === 'rules' ? 'bg-indigo-600 text-white' : 'text-slate-400 hover:text-white'
              }`}
            >
              <GitBranch className="w-3.5 h-3.5" />
              Adaptive Rules ({detail?.adaptiveRules.length ?? 0})
            </button>
          </div>
        </div>

        {loadingDetail ? (
          <div className="py-10 flex justify-center">
            <Loader2 className="w-5 h-5 animate-spin text-indigo-400" />
          </div>
        ) : !detail ? (
          <p className="text-xs text-slate-500 py-6 text-center">No assessment version selected.</p>
        ) : activeTab === 'items' ? (
          <div className="space-y-3">
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <select
                value={levelFilter}
                onChange={e => setLevelFilter(e.target.value as 'ALL' | 'LEVEL_1' | 'LEVEL_2')}
                className="rounded-lg bg-slate-950 border border-slate-700 text-slate-200 px-2.5 py-1.5"
              >
                <option value="ALL">All Levels</option>
                <option value="LEVEL_1">Level 1 (Core)</option>
                <option value="LEVEL_2">Level 2 (Adaptive Follow-Up)</option>
              </select>
              <select
                value={domainFilter}
                onChange={e => setDomainFilter(e.target.value as 'ALL' | 'RIASEC' | 'WORK_VALUE')}
                className="rounded-lg bg-slate-950 border border-slate-700 text-slate-200 px-2.5 py-1.5"
              >
                <option value="ALL">All Domains</option>
                <option value="RIASEC">RIASEC Interests</option>
                <option value="WORK_VALUE">Work Values</option>
              </select>
              <span className="text-slate-500 ml-auto font-mono">
                Showing {filteredItems.length} of {detail.items.length}
              </span>
            </div>

            <div className="divide-y divide-slate-800 border border-slate-800 rounded-xl overflow-hidden bg-slate-950">
              {filteredItems.map(item => (
                <div key={item.id} className="p-3.5 flex flex-wrap items-start justify-between gap-2 text-xs">
                  <div className="space-y-1 max-w-3xl">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-mono font-bold text-indigo-300">{item.itemCode}</span>
                      <span className="px-1.5 py-0.5 rounded bg-slate-800 text-slate-300 text-[10px] font-mono">
                        {item.level}
                      </span>
                      <span className="px-1.5 py-0.5 rounded bg-cyan-950 text-cyan-300 border border-cyan-800/70 text-[10px] font-mono">
                        {item.constructDomain}:{item.dimensionCode}
                      </span>
                      <span className="text-[10px] text-slate-500 font-mono">{item.responseFormat}</span>
                    </div>
                    <p className="text-slate-200">{item.promptText}</p>
                  </div>
                  <span className="text-[10px] font-mono text-slate-500">Order #{item.displayOrder}</span>
                </div>
              ))}
              {filteredItems.length === 0 && (
                <p className="text-xs text-slate-500 py-6 text-center">No items match the current filters.</p>
              )}
            </div>
          </div>
        ) : (
          <div className="space-y-2.5">
            {detail.adaptiveRules.length === 0 ? (
              <p className="text-xs text-slate-500 py-6 text-center">No active adaptive branching rules configured for this version.</p>
            ) : (
              detail.adaptiveRules.map(rule => (
                <div key={rule.id} className="p-3.5 rounded-xl bg-slate-950 border border-slate-800 space-y-1.5 text-xs">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <span className="px-2 py-0.5 rounded bg-indigo-950 text-indigo-300 border border-indigo-800 font-mono text-[10px]">
                        Priority {rule.priority}
                      </span>
                      <span className="font-mono font-bold text-white">{rule.ruleCode}</span>
                      <span className="px-2 py-0.5 rounded bg-slate-800 text-slate-300 font-mono text-[10px]">
                        {rule.triggerType}
                      </span>
                    </div>
                    <span className="text-[10px] font-semibold text-emerald-400">ACTIVE</span>
                  </div>
                  {rule.description && <p className="text-slate-300">{rule.description}</p>}
                  <p className="text-[11px] text-slate-500 font-mono">Condition: {rule.conditionJson}</p>
                </div>
              ))
            )}
          </div>
        )}
      </div>
    </div>
  );
};
