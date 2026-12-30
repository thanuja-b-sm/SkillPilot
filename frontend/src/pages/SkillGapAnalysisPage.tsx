import React from 'react';
import { useApp } from '../context/AppContext';
import { useSkillGap } from '../features/gap/useSkillGap';
import { ReadinessBandBadge, ScoreBadge, StaleEvaluationBanner } from '../components/shared/GuidanceBadges';
import {
  AlertCircle,
  ArrowRight,
  CheckCircle2,
  FolderCheck,
  GitCommit,
  Info,
  Loader2,
  Plus,
  RefreshCw,
  ShieldCheck,
  Target,
} from 'lucide-react';

export const SkillGapAnalysisPage: React.FC = () => {
  const { userRole, navigateTo } = useApp();
  const { gap, isLoading, isRefreshing, error, refreshEvaluation } = useSkillGap();

  const jumpToSkill = (skillId: string) => {
    window.sessionStorage.setItem('sp_focus_skill_id', skillId);
    navigateTo('evidence');
  };

  if (userRole === 'guest') {
    return (
      <div className="max-w-xl mx-auto my-14 p-8 bg-white rounded-3xl border border-slate-200 text-center space-y-5 shadow-sm">
        <GitCommit className="w-10 h-10 text-blue-600 mx-auto" />
        <h1 className="text-2xl font-bold text-slate-900">Sign in to see Your Progress</h1>
        <p className="text-sm text-slate-600">
          Track how your skills compare against your chosen career goal.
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
      <div className="py-20 flex flex-col items-center gap-3 text-slate-500">
        <Loader2 className="w-6 h-6 animate-spin text-blue-600" />
        <p className="text-xs">Loading your latest results...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="max-w-xl mx-auto my-14 p-6 rounded-2xl bg-rose-50 border border-rose-200 text-rose-800 text-sm flex items-start gap-2">
        <AlertCircle className="w-5 h-5 mt-0.5 shrink-0" />
        <span>{error}</span>
      </div>
    );
  }

  if (!gap) {
    return (
      <div className="max-w-2xl mx-auto my-14 p-10 bg-white border border-slate-200 rounded-2xl text-center space-y-4">
        <Target className="w-10 h-10 text-slate-300 mx-auto" />
        <h1 className="text-xl font-bold text-slate-900">Choose a career goal first</h1>
        <p className="text-xs text-slate-600 max-w-md mx-auto">
          Once you pick a career in Explore Careers, we&apos;ll show which skills matter most and how you&apos;re progressing.
        </p>
        <button
          type="button"
          onClick={() => navigateTo('guidance')}
          className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
        >
          Explore Careers <ArrowRight className="w-4 h-4" />
        </button>
      </div>
    );
  }

  const noRequirements = gap.hasEvaluation && gap.readinessBand === 'UNAVAILABLE_NO_REQUIREMENTS';
  const assessedCount = Math.max(0, gap.totalRequiredSkillsCount - gap.unassessedSkills.length);

  return (
    <div className="max-w-5xl mx-auto space-y-6 pb-16" data-testid="skill-gap-page">
      {/* Personal Progress Hero */}
      <div className="bg-white border border-slate-200 rounded-2xl p-6 shadow-xs flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-blue-50 border border-blue-200 text-blue-700 text-xs font-semibold">
            <ShieldCheck className="w-3.5 h-3.5" /> Latest Results
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">
            Your Progress: <span className="text-blue-600">{gap.careerTitle}</span>
          </h1>
          <p className="text-xs text-slate-600 mt-0.5">
            See what you already know, which skills to build next, and which ones you haven&apos;t rated yet.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={refreshEvaluation}
            disabled={isRefreshing}
            data-testid="gap-refresh-btn"
            className="inline-flex items-center gap-1.5 px-3.5 py-2.5 rounded-xl border border-blue-200 bg-blue-50 hover:bg-blue-100 disabled:opacity-50 text-blue-700 text-xs font-semibold cursor-pointer"
          >
            {isRefreshing ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <RefreshCw className="w-3.5 h-3.5" />}
            Update My Results
          </button>
          <button
            type="button"
            onClick={() => navigateTo('roadmap')}
            data-testid="continue-to-learning-plan-btn"
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer shadow-xs"
          >
            Continue to Learning Plan <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      {/* Stale Banner */}
      {(!gap.hasEvaluation || gap.isStale) && (
        <StaleEvaluationBanner
          message={
            !gap.hasEvaluation
              ? 'No results yet for this career goal. Click Update My Results to check your progress.'
              : 'Your Results May Be Out of Date — your profile or skills changed since the last check. Click Update My Results to refresh.'
          }
          onRefresh={refreshEvaluation}
          refreshing={isRefreshing}
        />
      )}

      {/* Clear Summary Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="p-5 rounded-2xl bg-white border border-slate-200 space-y-1.5">
          <p className="text-[11px] font-bold uppercase text-slate-500">Current Skills Progress</p>
          <p className="text-3xl"><ScoreBadge value={gap.conservativeFulfillmentScore} unavailableLabel="Unavailable" /></p>
          <ReadinessBandBadge band={gap.readinessBand} />
        </div>
        <div className="p-5 rounded-2xl bg-white border border-slate-200 space-y-1.5">
          <p className="text-[11px] font-bold uppercase text-slate-500">Skills Checked</p>
          <p className="text-3xl font-bold text-slate-900">
            {assessedCount} <span className="text-base font-medium text-slate-400">of {gap.totalRequiredSkillsCount}</span>
          </p>
          <p className="text-xs text-slate-500">
            {gap.unassessedSkills.length} still to rate
          </p>
        </div>
        <div className="p-5 rounded-2xl bg-white border border-slate-200 space-y-1.5">
          <p className="text-[11px] font-bold uppercase text-slate-500">Important Skills Met</p>
          <p className="text-3xl font-bold text-slate-900">
            {gap.essentialMetCount} <span className="text-base font-medium text-slate-400">of {gap.essentialTotalCount}</span>
          </p>
          <p className="text-xs text-slate-500">
            {gap.metSkillsCount} total skills at benchmark
          </p>
        </div>
      </div>

      {/* Zero-Requirement Honest State */}
      {noRequirements ? (
        <div className="p-8 rounded-2xl bg-white border border-slate-200 text-center space-y-2" data-testid="no-requirements-banner">
          <Info className="w-8 h-8 text-blue-500 mx-auto" />
          <h2 className="text-sm font-bold text-slate-900">No Requirements Published Yet</h2>
          <p className="text-xs text-slate-600 max-w-md mx-auto">
            This career does not currently have published skill requirements yet. Skills Progress is intentionally marked Unavailable (never 0%).
          </p>
        </div>
      ) : (
        gap.hasEvaluation && (
          <div className="space-y-5">
            {/* Skills to Work On (Important + Supporting) */}
            {(gap.essentialGaps.length > 0 || gap.supportingGaps.length > 0) && (
              <section className="bg-white border border-slate-200 rounded-2xl overflow-hidden shadow-xs">
                <div className="px-5 py-3.5 bg-slate-50 border-b border-slate-200 flex items-center justify-between">
                  <h2 className="text-xs font-bold text-slate-800 uppercase">
                    Skills to Work On ({gap.essentialGaps.length + gap.supportingGaps.length})
                  </h2>
                </div>
                <div className="divide-y divide-slate-100">
                  {[...gap.essentialGaps, ...gap.supportingGaps].map(g => {
                    const curr = g.effectiveProficiency ?? 0;
                    const req = g.requiredLevel;
                    return (
                      <div key={g.skillId} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                        <div className="space-y-1.5 flex-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="text-sm font-bold text-slate-900">{g.skillName}</span>
                            <span className={`text-[10px] font-semibold px-2 py-0.5 rounded-full ${g.isEssential ? 'bg-blue-100 text-blue-800' : 'bg-slate-100 text-slate-600'}`}>
                              {g.isEssential ? 'Important' : 'Supporting'}
                            </span>
                          </div>
                          <div className="flex items-center gap-3 text-xs text-slate-600">
                            <span>Your level: <strong>{curr}/5</strong></span>
                            <span>Needed: <strong>{req}/5</strong></span>
                          </div>
                          <div className="w-full max-w-sm h-2 rounded-full bg-slate-100 overflow-hidden relative">
                            <div className="h-full bg-blue-500 rounded-full" style={{ width: `${(curr / 5) * 100}%` }} />
                            <div className="absolute top-0 bottom-0 w-0.5 bg-slate-900" style={{ left: `${(req / 5) * 100}%` }} title={`Target level ${req}/5`} />
                          </div>
                        </div>
                        <button
                          type="button"
                          onClick={() => jumpToSkill(g.skillId)}
                          data-testid={`gap-add-evidence-${g.skillId}`}
                          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-blue-200 bg-blue-50 hover:bg-blue-100 text-blue-700 text-xs font-semibold cursor-pointer shrink-0"
                        >
                          <FolderCheck className="w-3.5 h-3.5" /> Update
                        </button>
                      </div>
                    );
                  })}
                </div>
              </section>
            )}

            {/* Skills We Haven't Checked Yet */}
            <section className="bg-white border border-slate-200 rounded-2xl overflow-hidden shadow-xs">
              <div className="px-5 py-3.5 bg-sky-50/70 border-b border-sky-100 flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="text-xs font-bold text-slate-900 uppercase">
                    Skills We Haven&apos;t Checked Yet ({gap.unassessedSkills.length})
                  </h2>
                  <p className="text-[11px] text-slate-600">Not knowing your level yet does not mean you&apos;re weak at these skills.</p>
                </div>
              </div>
              {gap.unassessedSkills.length === 0 ? (
                <p className="p-4 text-xs text-slate-500">You&apos;ve rated every required skill for this career.</p>
              ) : (
                <div className="divide-y divide-slate-100">
                  {gap.unassessedSkills.map(g => (
                    <div key={g.skillId} className="px-5 py-3.5 flex flex-wrap items-center justify-between gap-3">
                      <div>
                        <span className="text-sm font-semibold text-slate-900">{g.skillName}</span>
                        {g.isEssential && (
                          <span className="ml-2 text-[10px] font-semibold px-1.5 py-0.5 rounded bg-blue-100 text-blue-800">Important</span>
                        )}
                        <p className="text-xs text-slate-500">Needed for this role: level {g.requiredLevel}/5</p>
                      </div>
                      <button
                        type="button"
                        onClick={() => jumpToSkill(g.skillId)}
                        data-testid={`gap-add-evidence-${g.skillId}`}
                        className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
                      >
                        <Plus className="w-3.5 h-3.5" /> Add or Rate Skill
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </section>

            {/* Skills You've Already Developed */}
            <section className="bg-white border border-slate-200 rounded-2xl p-5 shadow-xs space-y-3">
              <h2 className="text-xs font-bold text-slate-800 uppercase">
                Skills You&apos;ve Already Developed ({gap.metSkills.length})
              </h2>
              {gap.metSkills.length === 0 ? (
                <p className="text-xs text-slate-500">Rate your skills above to see where you already meet the benchmark.</p>
              ) : (
                <div className="flex flex-wrap gap-2 text-xs">
                  {gap.metSkills.map(m => (
                    <span
                      key={m.skillId}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-emerald-50 border border-emerald-200 text-emerald-800 font-medium"
                    >
                      <CheckCircle2 className="w-3.5 h-3.5" /> {m.skillName} ({m.effectiveProficiency}/{m.requiredLevel})
                    </span>
                  ))}
                </div>
              )}
            </section>
          </div>
        )
      )}
    </div>
  );
};
