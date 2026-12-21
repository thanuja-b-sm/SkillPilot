import React, { useState, useMemo } from 'react';
import { useApp } from '../context/AppContext';
import { CareerMatchResult, Career } from '../types';
import { 
  Target, 
  ArrowRight, 
  CheckCircle2, 
  AlertCircle, 
  Sparkles, 
  ShieldCheck, 
  Search, 
  X, 
  RefreshCw, 
  GitCommit, 
  Compass, 
  Check,
  ChevronRight,
  Briefcase
} from 'lucide-react';

import { useTargetCareer } from '../features/target/useTargetCareer';
import { useCareerMatches } from '../features/matches/useCareerMatches';

export const TargetCareerSelectionPage: React.FC = () => {
  const { userRole, navigateTo } = useApp();
  const { 
    careers, 
    selectedTargetCareer, 
    selectTarget: selectTargetCareer,
    isLoading: isLoadingTarget
  } = useTargetCareer();
  const { matches: careerMatches, isLoading: isLoadingMatches } = useCareerMatches();


  const [isChangeModalOpen, setIsChangeModalOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [isSavingTarget, setIsSavingTarget] = useState(false);

  // Retrieve the existing authoritative Career Intelligence match for the selected target
  const targetMatch = useMemo<CareerMatchResult | null>(() => {
    if (!selectedTargetCareer) return null;
    return careerMatches.find(m => m.career.id === selectedTargetCareer.id) || null;
  }, [careerMatches, selectedTargetCareer]);

  // Top 3–5 non-excluded recommendations for the compact chooser
  const recommendedChoices = useMemo<CareerMatchResult[]>(() => {
    return careerMatches
      .filter(m => !m.isExcluded && m.userPreference !== 'NOT_FOR_ME' && m.userPreference !== 'DISMISSED')
      .sort((a, b) => {
        const scoreA = a.fitScore ?? a.matchScore ?? 0;
        const scoreB = b.fitScore ?? b.matchScore ?? 0;
        if (scoreB !== scoreA) {
          return scoreB - scoreA;
        }
        return a.career.title.localeCompare(b.career.title);
      })
      .slice(0, 5);
  }, [careerMatches]);

  // Search results across all active careers when search query is entered
  const searchResults = useMemo<{ career: Career; match?: CareerMatchResult }[]>(() => {
    if (!searchQuery.trim()) return [];
    const q = searchQuery.toLowerCase().trim();
    return careers
      .filter(c => c.title.toLowerCase().includes(q) || (c.category && c.category.toLowerCase().includes(q)))
      .map(c => ({
        career: c,
        match: careerMatches.find(m => m.career.id === c.id)
      }));
  }, [careers, careerMatches, searchQuery]);

  const handleSelectCareer = async (careerId: string) => {
    setIsSavingTarget(true);
    try {
      const success = await selectTargetCareer(careerId);
      if (success) {
        setIsChangeModalOpen(false);
        setSearchQuery('');
      }
    } finally {
      setIsSavingTarget(false);
    }
  };

  // Guest State
  if (userRole === 'guest') {
    return (
      <div className="max-w-xl mx-auto my-14 p-8 bg-white rounded-3xl border border-slate-200 text-center space-y-5 shadow-lg">
        <div className="w-16 h-16 rounded-2xl bg-blue-50 text-blue-600 mx-auto flex items-center justify-center">
          <Target className="w-8 h-8" />
        </div>
        <div className="space-y-2">
          <h2 className="text-2xl font-black text-slate-900 tracking-tight">Sign in to set your Career Goal</h2>
          <p className="text-sm text-slate-600 leading-relaxed">
            Your career target represents your committed focus. It drives your skill gap analysis and custom learning roadmap.
          </p>
        </div>
        <button 
          onClick={() => navigateTo('login')} 
          className="px-6 py-3 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-md transition-all cursor-pointer"
        >
          Sign In to Your Account
        </button>
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // NO TARGET STATE
  // ---------------------------------------------------------------------------
  if (!selectedTargetCareer) {
    return (
      <div className="max-w-2xl mx-auto my-12 p-8 sm:p-12 bg-white rounded-3xl border border-slate-200 text-center space-y-6 shadow-sm">
        <div className="w-16 h-16 rounded-2xl bg-blue-50 text-blue-600 mx-auto flex items-center justify-center">
          <Target className="w-8 h-8" />
        </div>
        <div className="space-y-2">
          <h1 className="text-2xl sm:text-3xl font-black text-slate-950 tracking-tight">
            Choose your career target
          </h1>
          <p className="text-sm text-slate-600 max-w-md mx-auto leading-relaxed">
            Explore your matches and choose one career to work toward. Your target career will guide your skill gap analysis and customized learning roadmap.
          </p>
        </div>

        <div className="flex flex-col sm:flex-row items-center justify-center gap-3 pt-2">
          <button
            onClick={() => navigateTo('results')}
            className="w-full sm:w-auto px-6 py-3.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-md transition-all flex items-center justify-center gap-2 cursor-pointer"
          >
            <Compass className="w-4 h-4" />
            <span>Choose from My Matches</span>
            <ArrowRight className="w-4 h-4" />
          </button>
          <button
            onClick={() => setIsChangeModalOpen(true)}
            className="w-full sm:w-auto px-5 py-3.5 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl transition-colors cursor-pointer border border-slate-200"
          >
            Browse Active Careers
          </button>
        </div>

        {/* Change Target Compact Modal (Shared) */}
        {renderChangeTargetModal()}
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // ACTIVE TARGET STATE (My Target Page)
  // ---------------------------------------------------------------------------
  return (
    <div className="max-w-5xl mx-auto space-y-8 text-left pb-20">
      
      {/* Page Title & Breadcrumb */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-blue-50 border border-blue-200 text-blue-700 text-xs font-semibold">
              <Target className="w-3.5 h-3.5" /> Career Goal
            </span>
            <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-emerald-50 text-emerald-800 border border-emerald-200 text-xs font-semibold">
              <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" /> Confirmed Commitment
            </span>
          </div>
          <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-950 mt-2 tracking-tight">
            My Target
          </h1>
          <p className="text-xs sm:text-sm text-slate-600 font-normal mt-0.5">
            Your selected career path. This role is the single authoritative target driving your gap analysis and roadmap.
          </p>
        </div>

        {/* Change Target CTA */}
        <div className="shrink-0">
          <button
            onClick={() => setIsChangeModalOpen(true)}
            className="px-4 py-2.5 bg-white hover:bg-slate-50 text-slate-700 text-xs font-bold rounded-xl flex items-center gap-2 transition-all border border-slate-200 shadow-2xs cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5 text-slate-500" />
            <span>Change Target</span>
          </button>
        </div>
      </div>

      {/* --------------------------------------------------------------- */}
      {/* CURRENT TARGET HERO CARD                                        */}
      {/* --------------------------------------------------------------- */}
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-slate-200/90 shadow-sm space-y-6">
        
        {/* Role Header */}
        <div className="space-y-2 pb-4 border-b border-slate-100">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs font-bold text-slate-600 bg-slate-100 px-2.5 py-0.5 rounded-lg border border-slate-200">
              {selectedTargetCareer.category}
            </span>
            {targetMatch?.fitLabel && (
              <span className={`text-xs font-bold px-2.5 py-0.5 rounded-lg border ${getFitLabelBadgeClass(targetMatch.fitLabel)}`}>
                {targetMatch.fitLabel}
              </span>
            )}
          </div>

          <h2 className="text-2xl sm:text-3xl font-black text-slate-950 tracking-tight">
            {selectedTargetCareer.title}
          </h2>
          <p className="text-xs sm:text-sm text-slate-600 leading-relaxed max-w-3xl">
            {selectedTargetCareer.description}
          </p>
        </div>

        {/* Match Summary Row from Authoritative Career Intelligence */}
        {targetMatch ? (
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 p-4 bg-slate-50/70 rounded-2xl border border-slate-200/80">
            {/* Metric 1: Career Fit */}
            <div className="flex items-center gap-3.5 p-3 rounded-xl bg-white border border-slate-100 shadow-2xs">
              <div className="w-12 h-12 rounded-xl bg-slate-900 text-blue-400 flex flex-col items-center justify-center shrink-0">
                <span className="text-base font-black leading-none">{targetMatch.fitScore ?? targetMatch.matchScore}</span>
                <span className="text-[9px] text-slate-400 font-semibold">/100</span>
              </div>
              <div>
                <span className="text-[10px] font-bold text-slate-400 uppercase block tracking-wider">Career Fit</span>
                <span className="text-sm font-extrabold text-slate-900">{targetMatch.fitLabel || 'Fit Score'}</span>
                <span className="text-[10px] text-slate-500 block">Overall Alignment</span>
              </div>
            </div>

            {/* Metric 2: Skill Evidence */}
            <div className="flex items-center gap-3.5 p-3 rounded-xl bg-white border border-slate-100 shadow-2xs">
              <div className="w-12 h-12 rounded-xl bg-blue-50 text-blue-700 flex flex-col items-center justify-center shrink-0 border border-blue-100">
                <span className="text-sm font-black leading-none">
                  {targetMatch.assessedSkillsCount !== undefined && targetMatch.totalRequiredSkillsCount !== undefined
                    ? `${targetMatch.assessedSkillsCount}/${targetMatch.totalRequiredSkillsCount}`
                    : `${Math.round(targetMatch.skillCoverage ?? 0)}%`}
                </span>
                <span className="text-[8px] text-blue-600 font-semibold uppercase mt-0.5">Assessed</span>
              </div>
              <div>
                <span className="text-[10px] font-bold text-slate-400 uppercase block tracking-wider">Skill Evidence</span>
                <span className="text-sm font-extrabold text-slate-900">
                  {targetMatch.assessedSkillsCount !== undefined && targetMatch.totalRequiredSkillsCount !== undefined
                    ? `${targetMatch.assessedSkillsCount} of ${targetMatch.totalRequiredSkillsCount} Assessed`
                    : `${Math.round(targetMatch.skillCoverage ?? 0)}% Assessed`}
                </span>
                <span className="text-[10px] text-slate-500 block">
                  {Math.round(targetMatch.skillCoverage ?? 0)}% of requirements evaluated
                </span>
              </div>
            </div>

            {/* Metric 3: Confidence */}
            <div className="flex items-center gap-3.5 p-3 rounded-xl bg-white border border-slate-100 shadow-2xs">
              <div className="w-12 h-12 rounded-xl bg-emerald-50 text-emerald-700 flex flex-col items-center justify-center shrink-0 border border-emerald-100">
                <span className="text-sm font-black leading-none">{targetMatch.confidence || targetMatch.confidenceLevel || 'MEDIUM'}</span>
              </div>
              <div>
                <span className="text-[10px] font-bold text-slate-400 uppercase block tracking-wider">Confidence</span>
                <span className="text-sm font-extrabold text-slate-900">{targetMatch.confidence || 'Evidence'}</span>
                <span className="text-[10px] text-slate-500 block">Based on profile & assessment</span>
              </div>
            </div>
          </div>
        ) : (
          <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200 text-xs text-slate-600">
            {isLoadingMatches ? (
              <span className="italic">Loading Career Intelligence match data…</span>
            ) : (
              <span>Match evidence will populate automatically from your completed Career Discovery.</span>
            )}
          </div>
        )}

        {/* Fit Reason from Engine */}
        {targetMatch?.fitReason && (
          <div className="p-4 bg-blue-50/60 rounded-2xl border border-blue-200/80 space-y-1">
            <span className="text-[10px] font-extrabold text-blue-700 uppercase tracking-wider block">
              Why this target fits you
            </span>
            <p className="text-xs sm:text-sm text-slate-800 font-medium leading-relaxed">
              {targetMatch.fitReason}
            </p>
          </div>
        )}

        {/* ------------------------------------------------------------- */}
        {/* EVIDENCE SNAPSHOT: STRENGTHS & PRIORITY GAPS                  */}
        {/* ------------------------------------------------------------- */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          {/* Strengths */}
          <div className="p-4 bg-emerald-50/40 rounded-2xl border border-emerald-200/80 space-y-2">
            <div className="flex items-center gap-1.5 text-xs font-bold text-emerald-800">
              <CheckCircle2 className="w-4 h-4 text-emerald-600" />
              <span>Top Current Strengths ({(targetMatch?.strengths || []).length})</span>
            </div>
            <ul className="space-y-1.5">
              {(targetMatch?.strengths || []).length > 0 ? (
                targetMatch!.strengths!.slice(0, 4).map((s, idx) => (
                  <li key={idx} className="text-xs text-slate-700 flex items-start gap-2">
                    <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 mt-1.5 shrink-0" />
                    <span>{s}</span>
                  </li>
                ))
              ) : (targetMatch?.assessedSkillsCount ?? 0) > 0 ? (
                <li className="text-xs text-slate-600 leading-relaxed">
                  None of your assessed skills currently meet the target proficiency level for this role.
                </li>
              ) : (
                <li className="text-xs text-slate-400 italic">
                  Complete skill self-assessments in Discovery to reveal your matched strengths.
                </li>
              )}
            </ul>
          </div>

          {/* Priority Gaps Preview */}
          <div className="p-4 bg-amber-50/40 rounded-2xl border border-amber-200/80 space-y-2">
            <div className="flex items-center gap-1.5 text-xs font-bold text-amber-800">
              <AlertCircle className="w-4 h-4 text-amber-600" />
              <span>Priority Gaps ({(targetMatch?.gaps || []).length})</span>
            </div>
            <ul className="space-y-1.5">
              {(targetMatch?.gaps || []).length > 0 ? (
                targetMatch!.gaps!.slice(0, 4).map((g, idx) => (
                  <li key={idx} className="text-xs text-slate-700 flex items-start gap-2">
                    <span className="w-1.5 h-1.5 rounded-full bg-amber-500 mt-1.5 shrink-0" />
                    <span>{g}</span>
                  </li>
                ))
              ) : (
                <li className="text-xs text-slate-400 italic">No critical skill gaps identified.</li>
              )}
            </ul>
          </div>
        </div>

        {/* ------------------------------------------------------------- */}
        {/* PRIMARY ACTION: CONTINUE TO GAP ANALYSIS                      */}
        {/* ------------------------------------------------------------- */}
        <div className="pt-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-t border-slate-100">
          <div className="space-y-0.5">
            <span className="text-xs font-bold text-slate-900 block">Ready to bridge the difference?</span>
            <p className="text-[11px] text-slate-500">
              Proceed to Gap Analysis to inspect every skill requirement, current levels, and recommended actions.
            </p>
          </div>

          <button
            onClick={() => navigateTo('skill-gap')}
            className="px-6 py-3.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-md transition-all flex items-center justify-center gap-2 shrink-0 cursor-pointer"
          >
            <GitCommit className="w-4 h-4" />
            <span>Analyze My Skill Gaps</span>
            <ArrowRight className="w-4 h-4" />
          </button>
        </div>

      </div>

      {/* Change Target Compact Modal (Shared) */}
      {renderChangeTargetModal()}

    </div>
  );

  // ---------------------------------------------------------------------------
  // COMPACT CHANGE TARGET CHOOSER MODAL
  // ---------------------------------------------------------------------------
  function renderChangeTargetModal() {
    if (!isChangeModalOpen) return null;

    return (
      <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
        <div className="bg-white rounded-3xl max-w-xl w-full max-h-[85vh] overflow-y-auto p-6 sm:p-7 space-y-5 shadow-2xl border border-slate-200 text-left">
          
          {/* Modal Header */}
          <div className="flex items-start justify-between gap-4 pb-3 border-b border-slate-100">
            <div>
              <h3 className="text-xl font-black text-slate-950 tracking-tight">
                Change Career Target
              </h3>
              <p className="text-xs text-slate-500 mt-0.5">
                Select an alternative career to commit to as your primary goal.
              </p>
            </div>
            <button
              onClick={() => { setIsChangeModalOpen(false); setSearchQuery(''); }}
              className="p-1.5 text-slate-400 hover:text-slate-700 rounded-lg hover:bg-slate-100 transition-colors cursor-pointer"
            >
              <X className="w-5 h-5" />
            </button>
          </div>

          {/* Search Bar */}
          <div className="relative">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-3" />
            <input
              type="text"
              value={searchQuery}
              onChange={e => setSearchQuery(e.target.value)}
              placeholder="Search across all active careers..."
              className="w-full pl-9 pr-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 placeholder-slate-400"
            />
            {searchQuery && (
              <button 
                onClick={() => setSearchQuery('')}
                className="absolute right-3 top-2.5 text-slate-400 hover:text-slate-600"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}
          </div>

          {/* Options List */}
          <div className="space-y-3">
            {/* When Search Query is Present */}
            {searchQuery.trim() ? (
              <div>
                <span className="text-[10px] font-extrabold uppercase tracking-wider text-slate-400 block mb-2">
                  Search Results ({searchResults.length})
                </span>
                {searchResults.length === 0 ? (
                  <p className="text-xs text-slate-500 italic py-4 text-center">
                    No careers found matching &quot;{searchQuery}&quot;.
                  </p>
                ) : (
                  <div className="space-y-2">
                    {searchResults.map(({ career, match }) => {
                      const isCurrent = selectedTargetCareer?.id === career.id;
                      return (
                        <div
                          key={career.id}
                          className={`p-3.5 rounded-xl border flex items-center justify-between gap-3 transition-all ${
                            isCurrent 
                              ? 'bg-blue-50/60 border-blue-200' 
                              : 'bg-white border-slate-200 hover:border-slate-300'
                          }`}
                        >
                          <div className="min-w-0 flex-1">
                            <div className="flex items-center gap-1.5">
                              <span className="text-xs font-bold text-slate-900 block truncate">
                                {career.title}
                              </span>
                              {match && (
                                <span className={`text-[10px] font-bold px-1.5 py-0.2 rounded border shrink-0 ${getFitLabelBadgeClass(match.fitLabel || 'FIT')}`}>
                                  {match.fitScore} Fit
                                </span>
                              )}
                            </div>
                            <span className="text-[10px] text-slate-500 block truncate">
                              {career.category}
                            </span>
                          </div>

                          <div className="shrink-0">
                            {isCurrent ? (
                              <span className="inline-flex items-center gap-1 text-[11px] font-bold text-blue-700 bg-blue-100/70 px-2.5 py-1 rounded-lg">
                                <Check className="w-3 h-3" /> Current
                              </span>
                            ) : (
                              <button
                                onClick={() => handleSelectCareer(career.id)}
                                disabled={isSavingTarget}
                                className="px-3 py-1.5 bg-slate-900 hover:bg-slate-800 text-white font-bold text-[11px] rounded-lg transition-colors cursor-pointer disabled:opacity-50"
                              >
                                {isSavingTarget ? 'Selecting…' : 'Select'}
                              </button>
                            )}
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            ) : (
              /* When No Search: Recommended for you (Top 3-5 Non-Excluded Matches) */
              <div>
                <span className="text-[10px] font-extrabold uppercase tracking-wider text-slate-400 block mb-2">
                  Recommended For You ({recommendedChoices.length})
                </span>
                <div className="space-y-2.5">
                  {recommendedChoices.map(m => {
                    const isCurrent = selectedTargetCareer?.id === m.career.id;
                    const score = m.fitScore ?? m.matchScore ?? 0;

                    return (
                      <div
                        key={m.career.id}
                        className={`p-3.5 rounded-xl border flex items-start justify-between gap-3 transition-all ${
                          isCurrent 
                            ? 'bg-blue-50/60 border-blue-300' 
                            : 'bg-white border-slate-200 hover:border-slate-300 shadow-2xs'
                        }`}
                      >
                        <div className="min-w-0 flex-1 space-y-1">
                          <div className="flex items-center gap-1.5">
                            <span className="text-xs font-bold text-slate-950 block truncate">
                              {m.career.title}
                            </span>
                            <span className={`text-[10px] font-bold px-1.5 py-0.5 rounded border shrink-0 ${getFitLabelBadgeClass(m.fitLabel || 'FIT')}`}>
                              {score} · {m.fitLabel || 'FIT'}
                            </span>
                          </div>
                          <span className="text-[10px] text-slate-500 block">
                            {m.career.category}
                          </span>
                          {m.fitReason && (
                            <p className="text-[11px] text-slate-600 line-clamp-2 leading-tight pt-0.5">
                              {m.fitReason}
                            </p>
                          )}
                        </div>

                        <div className="shrink-0 self-center">
                          {isCurrent ? (
                            <span className="inline-flex items-center gap-1 text-[11px] font-bold text-blue-700 bg-blue-100/70 px-2.5 py-1.5 rounded-lg">
                              <Check className="w-3 h-3" /> Current
                            </span>
                          ) : (
                            <button
                              onClick={() => handleSelectCareer(m.career.id)}
                              disabled={isSavingTarget}
                              className="px-3.5 py-1.5 bg-slate-900 hover:bg-slate-800 text-white font-bold text-xs rounded-lg transition-colors cursor-pointer disabled:opacity-50"
                            >
                              {isSavingTarget ? 'Selecting…' : 'Select Target'}
                            </button>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </div>

          {/* Modal Footer */}
          <div className="pt-3 flex items-center justify-between border-t border-slate-100 text-xs text-slate-500">
            <button
              onClick={() => {
                setIsChangeModalOpen(false);
                navigateTo('results');
              }}
              className="text-blue-600 hover:underline flex items-center gap-1 font-semibold cursor-pointer"
            >
              <span>Explore all career comparisons</span>
              <ChevronRight className="w-3 h-3" />
            </button>
            <button
              onClick={() => { setIsChangeModalOpen(false); setSearchQuery(''); }}
              className="px-3.5 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-lg transition-colors cursor-pointer"
            >
              Close
            </button>
          </div>

        </div>
      </div>
    );
  }
};

// Helper for Fit Label badge styling
function getFitLabelBadgeClass(label: string): string {
  switch (label.toUpperCase()) {
    case 'STRONG FIT':
      return 'bg-emerald-50 text-emerald-800 border-emerald-200';
    case 'GOOD FIT':
      return 'bg-blue-50 text-blue-800 border-blue-200';
    case 'POSSIBLE FIT':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}
