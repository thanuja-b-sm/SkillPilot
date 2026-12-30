import React, { useEffect, useMemo, useState } from 'react';
import { useApp } from '../context/AppContext';
import { useTargetCareer } from '../features/target/useTargetCareer';
import { guidanceV2Api } from '../features/guidance-v2/api';
import type { GuidanceEvaluationDto } from '../features/guidance-v2/types';
import { ConfidencePill, ReadinessBandBadge, ScoreBadge } from '../components/shared/GuidanceBadges';
import {
  ArrowRight,
  GitCommit,
  History,
  Loader2,
  RefreshCw,
  Search,
  ShieldCheck,
  Target,
  X,
} from 'lucide-react';

export const TargetCareerSelectionPage: React.FC = () => {
  const { userRole, navigateTo } = useApp();
  const {
    targetData,
    history,
    selectedTargetCareer,
    careers,
    isLoading,
    isSaving,
    selectTarget,
  } = useTargetCareer();

  const [guidanceList, setGuidanceList] = useState<GuidanceEvaluationDto[]>([]);
  const [modalOpen, setModalOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');

  useEffect(() => {
    if (userRole === 'guest') return;
    guidanceV2Api
      .listCareers('suitability')
      .then(list => setGuidanceList(Array.isArray(list) ? list : []))
      .catch(() => setGuidanceList([]));
  }, [userRole, targetData?.careerId]);

  const targetEval = useMemo(
    () => (targetData?.careerId ? guidanceList.find(g => g.careerId === targetData.careerId) ?? null : null),
    [guidanceList, targetData?.careerId]
  );

  const filteredCatalogue = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return careers
      .filter(c => c.isActive !== false)
      .filter(c => !q || c.title.toLowerCase().includes(q) || (c.category ?? '').toLowerCase().includes(q))
      .map(career => ({
        career,
        eval: guidanceList.find(g => g.careerId === career.id) ?? null,
      }))
      .sort((a, b) => a.career.title.localeCompare(b.career.title));
  }, [careers, guidanceList, searchQuery]);

  const handleSelect = async (careerId: string, evalId?: string | null) => {
    const ok = await selectTarget(careerId, {
      selectionSource: evalId ? 'GUIDANCE_V2' : 'MANUAL_CATALOGUE',
      sourceEvaluationId: evalId ?? null,
    });
    if (ok) {
      setModalOpen(false);
      setSearchQuery('');
    }
  };

  if (userRole === 'guest') {
    return (
      <div className="max-w-xl mx-auto my-14 p-8 bg-white rounded-3xl border border-slate-200 text-center space-y-5 shadow-sm">
        <Target className="w-10 h-10 text-blue-600 mx-auto" />
        <h1 className="text-2xl font-bold text-slate-900">Sign in to set your Career Target</h1>
        <p className="text-sm text-slate-600">
          Your single authoritative target drives Gap Analysis and your future Roadmap.
        </p>
        <button
          type="button"
          onClick={() => navigateTo('login')}
          className="px-6 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold cursor-pointer"
        >
          Sign In
        </button>
      </div>
    );
  }

  if (isLoading) {
    return (
      <div className="py-20 flex justify-center">
        <Loader2 className="w-6 h-6 animate-spin text-blue-600" />
      </div>
    );
  }

  return (
    <div className="max-w-5xl mx-auto space-y-6 pb-16" data-testid="target-selection-page">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-blue-50 border border-blue-200 text-blue-700 text-xs font-semibold">
            <Target className="w-3.5 h-3.5" /> Authoritative Target
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Your Career Goal</h1>
          <p className="text-xs text-slate-600 mt-0.5">
            Focus on one career goal at a time to track your progress and follow your learning plan.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setModalOpen(true)}
          data-testid="change-target-btn"
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer self-start"
        >
          <RefreshCw className="w-3.5 h-3.5" />
          {selectedTargetCareer ? 'Change Target' : 'Select Target'}
        </button>
      </div>

      {!selectedTargetCareer ? (
        <div className="bg-white border border-slate-200 rounded-2xl p-10 text-center space-y-4">
          <Target className="w-10 h-10 text-slate-300 mx-auto" />
          <h2 className="text-lg font-bold text-slate-900">No target career selected yet</h2>
          <p className="text-xs text-slate-500 max-w-md mx-auto">
            Compare independent Suitability and Readiness scores in Career Guidance, then set one target career to unlock Gap Analysis.
          </p>
          <div className="flex flex-wrap justify-center gap-3 pt-2">
            <button
              type="button"
              onClick={() => navigateTo('guidance')}
              className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
            >
              Go to Career Guidance <ArrowRight className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => setModalOpen(true)}
              className="px-5 py-2.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 text-xs font-semibold cursor-pointer"
            >
              Browse Catalogue
            </button>
          </div>
        </div>
      ) : (
        <div className="bg-white border border-slate-200 rounded-2xl p-6 shadow-xs space-y-6">
          <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4 border-b border-slate-100 pb-4">
            <div className="space-y-1.5">
              <div className="flex flex-wrap items-center gap-2 text-[11px]">
                <span className="px-2 py-0.5 rounded-full bg-slate-100 border border-slate-200 text-slate-700 font-semibold">
                  {selectedTargetCareer.category}
                </span>
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-emerald-50 border border-emerald-200 text-emerald-800 font-semibold">
                  <ShieldCheck className="w-3 h-3" /> Source: {targetData?.selectionSource ?? 'MANUAL_CATALOGUE'}
                </span>
              </div>
              <h2 className="text-2xl font-bold text-slate-900">{selectedTargetCareer.title}</h2>
              <p className="text-xs text-slate-600 max-w-3xl">{selectedTargetCareer.description}</p>
            </div>
            <button
              type="button"
              onClick={() => navigateTo('skill-gap')}
              data-testid="open-gap-analysis-btn"
              className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer shrink-0"
            >
              <GitCommit className="w-4 h-4" /> See Your Progress
            </button>
          </div>

          {targetEval ? (
            <div className="grid sm:grid-cols-3 gap-4">
              <div className="p-4 rounded-xl bg-blue-50/50 border border-blue-100 space-y-1">
                <p className="text-[10px] font-bold uppercase text-blue-700">Exploratory Suitability</p>
                <p className="text-2xl">
                  <ScoreBadge value={targetEval.suitability.score} unavailableLabel="Unavailable" />
                </p>
                <ConfidencePill confidence={targetEval.suitability.confidence} />
              </div>
              <div className="p-4 rounded-xl bg-emerald-50/50 border border-emerald-100 space-y-1">
                <p className="text-[10px] font-bold uppercase text-emerald-700">Readiness on Assessed Skills</p>
                <p className="text-2xl">
                  <ScoreBadge value={targetEval.readiness.readinessScore} unavailableLabel="Unassessed" />
                </p>
                <ReadinessBandBadge band={targetEval.readiness.band} />
              </div>
              <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-1">
                <p className="text-[10px] font-bold uppercase text-slate-600">Overall Requirement Fulfillment</p>
                <p className="text-2xl">
                  <ScoreBadge value={targetEval.readiness.conservativeFulfillmentScore} unavailableLabel="Unavailable" />
                </p>
                <p className="text-[11px] text-slate-500">
                  Coverage: {targetEval.readiness.skillCoveragePct === null ? 'N/A' : `${Math.round(targetEval.readiness.skillCoveragePct)}%`}
                </p>
              </div>
            </div>
          ) : (
            <div className="p-4 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900 flex flex-wrap items-center justify-between gap-3">
              <span>No Phase 4 evaluation exists for this target yet. Run Guidance Evaluation to generate Suitability and Readiness snapshots.</span>
              <button
                type="button"
                onClick={() => navigateTo('guidance')}
                className="px-3 py-1.5 rounded-lg bg-amber-600 hover:bg-amber-700 text-white font-semibold cursor-pointer"
              >
                Open Guidance
              </button>
            </div>
          )}
        </div>
      )}

      {/* Target Change History */}
      {history.length > 0 && (
        <div className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3" data-testid="target-history-panel">
          <h3 className="text-xs font-bold uppercase text-slate-700 flex items-center gap-1.5">
            <History className="w-3.5 h-3.5" /> Target Change History ({history.length})
          </h3>
          <div className="divide-y divide-slate-100 text-xs">
            {history.map(item => (
              <div key={item.id} className="py-2 flex flex-wrap justify-between gap-2">
                <span className="font-semibold text-slate-800">{item.careerName}</span>
                <span className="text-slate-500">
                  {item.selectionSource} · Replaced {item.replacedAt ? new Date(item.replacedAt).toLocaleString() : '—'}
                </span>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Change Target Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4" role="dialog" aria-modal="true">
          <div className="bg-white rounded-2xl shadow-xl border border-slate-200 max-w-xl w-full max-h-[82vh] flex flex-col">
            <div className="p-4 border-b border-slate-100 flex items-center justify-between">
              <h2 className="text-sm font-bold text-slate-900">Select Active Target Career</h2>
              <button type="button" onClick={() => setModalOpen(false)} aria-label="Close" className="text-slate-400 hover:text-slate-600 cursor-pointer">
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="p-4 border-b border-slate-100">
              <div className="relative">
                <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
                <input
                  type="text"
                  value={searchQuery}
                  onChange={e => setSearchQuery(e.target.value)}
                  placeholder="Search active careers..."
                  className="w-full pl-9 pr-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-none focus:border-blue-500"
                />
              </div>
            </div>
            <div className="overflow-y-auto divide-y divide-slate-100 p-2">
              {filteredCatalogue.map(({ career, eval: ev }) => {
                const isCurrent = career.id === targetData?.careerId;
                return (
                  <div key={career.id} className="p-3 flex items-center justify-between gap-3 hover:bg-slate-50 rounded-xl">
                    <div className="min-w-0">
                      <p className="text-xs font-bold text-slate-900 truncate">{career.title}</p>
                      <p className="text-[11px] text-slate-500">{career.category}</p>
                    </div>
                    <button
                      type="button"
                      disabled={isSaving || isCurrent}
                      onClick={() => handleSelect(career.id, ev?.evaluationId)}
                      className={`px-3 py-1.5 rounded-lg text-xs font-semibold shrink-0 cursor-pointer ${
                        isCurrent
                          ? 'bg-emerald-50 text-emerald-700 border border-emerald-200 cursor-default'
                          : 'bg-blue-600 hover:bg-blue-700 text-white disabled:bg-slate-300'
                      }`}
                    >
                      {isCurrent ? 'Current Target' : 'Set Target'}
                    </button>
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
