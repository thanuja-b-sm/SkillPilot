import React, { useState, useMemo } from 'react';
import { useApp } from '../context/AppContext';
import { SkillRequirementGap, GapStatus, GapPriority, FocusFirstItem, CategoryDiagnostic } from '../types';
import {
  GitCommit,
  Target,
  ArrowRight,
  ShieldCheck,
  CheckCircle2,
  AlertCircle,
  AlertTriangle,
  ChevronDown,
  ChevronUp,
  RefreshCw,
  Map,
  Layers,
  HelpCircle,
  Loader2,
  BookOpen,
  Sparkles
} from 'lucide-react';

import { useSkillGap } from '../features/gap/useSkillGap';
import { useTargetCareer } from '../features/target/useTargetCareer';
import { LearningResourcesModal } from '../components/LearningResourcesModal';
import { aiApi, AiStructuredResponse } from '../api/ai.api';
import { AiExplanationModal } from '../components/AiExplanationModal';
import { analytics } from '../services/analytics.service';

export const SkillGapAnalysisPage: React.FC = () => {
  const { userRole, navigateTo } = useApp();
  const { selectedTargetCareer } = useTargetCareer();
  const { 
    skillGap: backendSkillGap, 
    groupedRequirements, 
    isLoading: isLoadingSkillGap 
  } = useSkillGap();

  // Track expanded skill requirement IDs
  const [expandedSkillIds, setExpandedSkillIds] = useState<Set<string>>(new Set());
  const [activeSkillResourceModal, setActiveSkillResourceModal] = useState<{
    skillId: string;
    skillName: string;
    status: string;
  } | null>(null);

  // AI Grounded Skill Gap Explanation State
  const [aiModalOpen, setAiModalOpen] = useState(false);
  const [aiLoading, setAiLoading] = useState(false);
  const [aiData, setAiData] = useState<AiStructuredResponse | null>(null);
  const [aiError, setAiError] = useState<string | null>(null);
  const [aiTargetSkill, setAiTargetSkill] = useState<{ skillId?: string; skillName?: string } | null>(null);

  const triggerSkillGapAiExplanation = async (skillId?: string, skillName?: string) => {
    setAiModalOpen(true);
    setAiLoading(true);
    setAiError(null);
    setAiData(null);
    setAiTargetSkill({ skillId, skillName });
    try {
      const res = await aiApi.explainSkillGap(selectedTargetCareer?.id, skillId);
      setAiData(res);
    } catch (err: any) {
      setAiError(err?.message || 'Failed to generate grounded skill gap explanation');
    } finally {
      setAiLoading(false);
    }
  };

  React.useEffect(() => {
    analytics.pageView('skill_gap_analysis');
    if (selectedTargetCareer) {
      analytics.skillGapView(
        selectedTargetCareer.id,
        selectedTargetCareer.title,
        backendSkillGap?.skillGaps?.length
      );
    }
  }, [selectedTargetCareer, backendSkillGap]);

  const toggleSkillExpand = (skillId: string) => {
    setExpandedSkillIds(prev => {
      const next = new Set(prev);
      if (next.has(skillId)) {
        next.delete(skillId);
      } else {
        next.add(skillId);
      }
      return next;
    });
  };


  // Guest State
  if (userRole === 'guest') {
    return (
      <div className="max-w-xl mx-auto my-14 p-8 bg-white rounded-3xl border border-slate-200 text-center space-y-5 shadow-lg">
        <div className="w-16 h-16 rounded-2xl bg-blue-50 text-blue-600 mx-auto flex items-center justify-center">
          <GitCommit className="w-8 h-8" />
        </div>
        <div className="space-y-2">
          <h2 className="text-2xl font-black text-slate-900 tracking-tight">Sign in to view your Skill Gap</h2>
          <p className="text-sm text-slate-600 leading-relaxed">
            Skill gap diagnostics analyze your recorded skills against your authoritative career target.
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

  // Loading State
  if (isLoadingSkillGap) {
    return (
      <div className="max-w-2xl mx-auto my-14 p-8 sm:p-12 bg-white rounded-3xl border border-slate-200 text-center space-y-4 shadow-sm">
        <Loader2 className="w-10 h-10 animate-spin text-blue-600 mx-auto" />
        <h2 className="text-xl font-bold text-slate-950">Analyzing your skill requirements…</h2>
        <p className="text-xs text-slate-500">
          Evaluating recorded evidence and mapping diagnostic priorities for your target.
        </p>
      </div>
    );
  }

  // No Target State (Strictly enforced: no duplicate 12-career grid here)
  if (!selectedTargetCareer) {
    return (
      <div className="max-w-2xl mx-auto my-14 p-8 sm:p-12 bg-white rounded-3xl border border-slate-200 text-center space-y-6 shadow-sm">
        <div className="w-16 h-16 rounded-2xl bg-blue-50 text-blue-600 mx-auto flex items-center justify-center">
          <Target className="w-8 h-8" />
        </div>
        <div className="space-y-2">
          <h1 className="text-2xl sm:text-3xl font-black text-slate-950 tracking-tight">
            Choose a career target first
          </h1>
          <p className="text-sm text-slate-600 max-w-md mx-auto leading-relaxed">
            Skill Gap Analysis requires a committed target career to diagnose capability requirements, identify deficits, and prioritize your learning focus.
          </p>
        </div>

        <div className="pt-2">
          <button
            onClick={() => navigateTo('target-selection')}
            className="px-6 py-3.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-md transition-all inline-flex items-center gap-2 cursor-pointer"
          >
            <Target className="w-4 h-4" />
            <span>Choose My Target</span>
            <ArrowRight className="w-4 h-4" />
          </button>
        </div>
      </div>
    );
  }

  const summary = backendSkillGap?.summary || {
    readinessScore: backendSkillGap?.readinessScore ?? 0,
    assessedRequirements: 0,
    totalRequirements: backendSkillGap?.requirements?.length ?? 0,
    atBenchmark: 0,
    priorityGapCount: 0
  };

  const priorities = backendSkillGap?.priorities || [];
  const careerTitle = backendSkillGap?.career?.title || selectedTargetCareer.title;

  // FIX #2: Context-aware styling for At Benchmark KPI
  const atBenchmarkCount = summary.atBenchmark ?? 0;
  const totalReqs = summary.totalRequirements ?? 0;

  let atBenchmarkNumberClass = 'text-slate-800';
  let atBenchmarkDesc = 'None of the requirements currently meet the target proficiency.';

  if (atBenchmarkCount === 0) {
    atBenchmarkNumberClass = 'text-slate-700 font-bold';
    atBenchmarkDesc = 'None of the requirements currently meet the target proficiency.';
  } else if (atBenchmarkCount < totalReqs) {
    atBenchmarkNumberClass = 'text-emerald-700 font-black';
    atBenchmarkDesc = `${atBenchmarkCount} of ${totalReqs} requirements meet target proficiency.`;
  } else {
    // atBenchmarkCount === totalReqs (complete match)
    atBenchmarkNumberClass = 'text-emerald-600 font-black';
    atBenchmarkDesc = 'All requirements meet the target proficiency.';
  }

  // Authoritative priority gap count from backend summary
  const authoritativePriorityGapCount = summary.priorityGapCount ?? 0;

  return (
    <div className="max-w-5xl mx-auto space-y-8 text-left pb-20">
      
      {/* ----------------------------------------------------------------- */}
      {/* HEADER SECTION                                                    */}
      {/* ----------------------------------------------------------------- */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-blue-50 border border-blue-200 text-blue-700 text-xs font-semibold">
              <GitCommit className="w-3.5 h-3.5" /> Diagnostic Analysis
            </span>
            <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-emerald-50 text-emerald-800 border border-emerald-200 text-xs font-semibold">
              <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" /> Evidence-Based
            </span>
          </div>

          <h1 className="text-2xl sm:text-3xl font-black text-slate-950 mt-2 tracking-tight">
            Your Skill Gap: <span className="text-blue-600">{careerTitle}</span>
          </h1>
          <p className="text-xs sm:text-sm text-slate-600 font-normal mt-0.5 max-w-2xl">
            See what you already meet, what is missing, and what to prioritize to become capable in this role.
          </p>
        </div>

        {/* Actions Row */}
        <div className="shrink-0 flex items-center gap-2">
          <button
            onClick={() => triggerSkillGapAiExplanation()}
            className="px-4 py-2.5 bg-gradient-to-r from-indigo-600 to-cyan-600 hover:from-indigo-500 hover:to-cyan-500 text-white text-xs font-bold rounded-xl flex items-center gap-2 transition-all shadow-md cursor-pointer"
          >
            <Sparkles className="w-3.5 h-3.5 text-cyan-200" />
            <span>Explain Gaps with AI</span>
          </button>
          <button
            onClick={() => navigateTo('target-selection')}
            className="px-4 py-2.5 bg-white hover:bg-slate-50 text-slate-700 text-xs font-bold rounded-xl flex items-center gap-2 transition-all border border-slate-200 shadow-2xs cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5 text-slate-500" />
            <span>Change Target</span>
          </button>
        </div>
      </div>

      {/* ----------------------------------------------------------------- */}
      {/* SUMMARY DIAGNOSTIC METRICS                                        */}
      {/* ----------------------------------------------------------------- */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
        
        {/* Metric 1: Skill Readiness */}
        <div className="p-5 rounded-2xl bg-white border border-slate-200/90 shadow-2xs space-y-2">
          <span className="text-[10px] font-bold text-slate-400 uppercase tracking-wider block">
            Skill Readiness
          </span>
          <div className="flex items-baseline gap-1.5">
            <span className="text-3xl font-black text-slate-950 tracking-tight">
              {summary.readinessScore}%
            </span>
          </div>
          <div className="w-full bg-slate-100 h-2 rounded-full overflow-hidden border border-slate-200/60">
            <div 
              className="bg-blue-600 h-full rounded-full transition-all duration-500"
              style={{ width: `${Math.max(0, Math.min(100, summary.readinessScore))}%` }}
            />
          </div>
          <p className="text-[10px] text-slate-500 leading-tight">
            Weighted attainment of required capabilities.
          </p>
        </div>

        {/* Metric 2: Evidence Coverage */}
        <div className="p-5 rounded-2xl bg-white border border-slate-200/90 shadow-2xs space-y-2">
          <span className="text-[10px] font-bold text-slate-400 uppercase tracking-wider block">
            Evidence Coverage
          </span>
          <div className="flex items-baseline gap-1.5">
            <span className="text-3xl font-black text-slate-950 tracking-tight">
              {summary.evidenceCoverage ?? (summary.totalRequirements > 0 ? Math.round((summary.assessedRequirements / summary.totalRequirements) * 100) : 0)}%
            </span>
            <span className="text-xs font-bold text-slate-400">({summary.assessedRequirements}/{summary.totalRequirements})</span>
          </div>
          <div className="w-full bg-slate-100 h-2 rounded-full overflow-hidden border border-slate-200/60">
            <div 
              className="bg-emerald-600 h-full rounded-full transition-all duration-500"
              style={{ width: `${Math.max(0, Math.min(100, summary.evidenceCoverage ?? 0))}%` }}
            />
          </div>
          <p className="text-[10px] text-slate-500 leading-tight">
            {summary.assessedRequirements === summary.totalRequirements 
              ? 'Complete evidence on record for all requirements.'
              : `${summary.totalRequirements - summary.assessedRequirements} requirement(s) awaiting assessment.`}
          </p>
        </div>

        {/* Metric 3: At Benchmark (FIX #2: context-aware semantics, neutral when 0) */}
        <div className="p-5 rounded-2xl bg-white border border-slate-200/90 shadow-2xs space-y-2">
          <span className="text-[10px] font-bold text-slate-400 uppercase tracking-wider block">
            At Benchmark
          </span>
          <div className="flex items-baseline gap-1.5">
            <span className={`text-3xl tracking-tight ${atBenchmarkNumberClass}`}>
              {atBenchmarkCount}
            </span>
            <span className="text-xs font-bold text-slate-400">/ {totalReqs}</span>
          </div>
          <p className="text-[10px] text-slate-500 leading-tight pt-2">
            {atBenchmarkDesc}
          </p>
        </div>

        {/* Metric 4: Priority Gaps (FIX #1: authoritative backend count) */}
        <div className="p-5 rounded-2xl bg-white border border-slate-200/90 shadow-2xs space-y-2">
          <span className="text-[10px] font-bold text-slate-400 uppercase tracking-wider block">
            Priority Gaps
          </span>
          <div className="flex items-baseline gap-1.5">
            <span className={`text-3xl font-black tracking-tight ${authoritativePriorityGapCount > 0 ? 'text-amber-600' : 'text-slate-700'}`}>
              {authoritativePriorityGapCount}
            </span>
            <span className="text-xs font-bold text-slate-400">high & critical</span>
          </div>
          <p className="text-[10px] text-slate-500 leading-tight pt-2">
            Urgent capability deficits requiring focused learning.
          </p>
        </div>

      </div>

      {/* ----------------------------------------------------------------- */}
      {/* TOP PRIORITIES: FOCUS FIRST (v4.5 Deterministic Diagnostics)      */}
      {/* ----------------------------------------------------------------- */}
      <div className="space-y-3.5">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-lg font-black text-slate-950 tracking-tight flex items-center gap-2">
              <span>Focus First</span>
              <span className={`text-xs font-bold px-2 py-0.5 rounded-full border ${authoritativePriorityGapCount > 0 ? 'bg-amber-100 text-amber-800 border-amber-200' : 'bg-slate-100 text-slate-700 border-slate-200'}`}>
                {authoritativePriorityGapCount} {authoritativePriorityGapCount === 1 ? 'Priority Gap' : 'Priority Gaps'}
              </span>
            </h2>
            <p className="text-xs text-slate-500 mt-0.5">
              The highest leverage gaps to address first, ranked by prerequisite impact, essentiality, and capability deficit.
            </p>
          </div>

          {(backendSkillGap?.focusFirst?.length ?? priorities.length) > 4 && (
            <span className="text-xs font-semibold text-slate-500 hidden sm:block">
              Showing top actionable priorities
            </span>
          )}
        </div>

        {((backendSkillGap?.focusFirst && backendSkillGap.focusFirst.length === 0) || (authoritativePriorityGapCount === 0 && (!backendSkillGap?.focusFirst || backendSkillGap.focusFirst.length === 0))) ? (
          <div className="p-6 bg-white rounded-2xl border border-slate-200/90 text-center space-y-2 shadow-2xs">
            <CheckCircle2 className="w-8 h-8 text-emerald-600 mx-auto" />
            <h3 className="text-sm font-bold text-slate-900">No high or critical priority gaps</h3>
            <p className="text-xs text-slate-500 max-w-md mx-auto">
              All essential requirements for this career either meet benchmark proficiency or are developing on track.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3.5">
            {(backendSkillGap?.focusFirst && backendSkillGap.focusFirst.length > 0 
              ? backendSkillGap.focusFirst 
              : priorities.slice(0, 4)
            ).map(p => {
              const isUnassessed = p.status === 'UNASSESSED' || p.currentLevel === null;
              const isExplicitZero = p.currentLevel === 0;
              const focusItem = p as FocusFirstItem;

              return (
                <div 
                  key={p.skillId}
                  className={`p-5 rounded-2xl border shadow-2xs space-y-3 transition-colors ${
                    isUnassessed 
                      ? 'bg-white border-slate-200/90 hover:border-slate-300'
                      : isExplicitZero
                      ? 'bg-rose-50/20 border-rose-200/80 hover:border-rose-300'
                      : 'bg-white border-slate-200/90 hover:border-slate-300'
                  }`}
                >
                  {/* Header Row */}
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex items-start gap-2.5 min-w-0">
                      <div className="mt-0.5 shrink-0">
                        {isUnassessed ? (
                          <HelpCircle className="w-4 h-4 text-slate-400" />
                        ) : isExplicitZero ? (
                          <AlertCircle className="w-4 h-4 text-rose-500" />
                        ) : p.priority === 'CRITICAL' ? (
                          <AlertCircle className="w-4 h-4 text-rose-500" />
                        ) : (
                          <AlertTriangle className="w-4 h-4 text-amber-500" />
                        )}
                      </div>
                      <div className="min-w-0">
                        <span className="text-[10px] font-bold text-slate-400 uppercase tracking-wider block">
                          {p.categoryName}
                        </span>
                        <h3 className="text-base font-extrabold text-slate-950 mt-0.5 truncate">
                          {p.skillName}
                        </h3>
                      </div>
                    </div>

                    <div className="flex items-center gap-1.5 shrink-0 flex-wrap justify-end">
                      {p.isEssential && (
                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-md bg-slate-900 text-white uppercase tracking-wider">
                          Core
                        </span>
                      )}
                      {isUnassessed ? (
                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-md bg-slate-100 text-slate-700 border border-slate-200">
                          Unassessed
                        </span>
                      ) : isExplicitZero ? (
                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-md bg-rose-50 text-rose-800 border border-rose-200">
                          Level 0 · Critical
                        </span>
                      ) : (
                        <span className={`text-[10px] font-bold px-2 py-0.5 rounded-md border ${getPriorityBadgeClass(p.priority)}`}>
                          {p.priority}
                        </span>
                      )}
                    </div>
                  </div>

                  {/* Dependency Indicators */}
                  {focusItem.dependencyStatus === 'BLOCKS_OTHER_REQUIREMENTS' && focusItem.unblockedSkills && focusItem.unblockedSkills.length > 0 && (
                    <div className="px-2.5 py-1 rounded-lg bg-indigo-50 border border-indigo-200/80 text-[11px] font-semibold text-indigo-700 flex items-center gap-1.5">
                      <span className="font-bold uppercase tracking-wider text-[10px] text-indigo-800">Unlocks:</span>
                      <span className="truncate">{focusItem.unblockedSkills.join(', ')}</span>
                    </div>
                  )}
                  {focusItem.dependencyStatus === 'BLOCKED_BY_PREREQUISITES' && focusItem.missingPrerequisites && focusItem.missingPrerequisites.length > 0 && (
                    <div className="px-2.5 py-1 rounded-lg bg-amber-50 border border-amber-200/80 text-[11px] font-semibold text-amber-700 flex items-center gap-1.5">
                      <span className="font-bold uppercase tracking-wider text-[10px] text-amber-800">Prerequisite:</span>
                      <span className="truncate">{focusItem.missingPrerequisites.join(', ')}</span>
                    </div>
                  )}

                  {/* Level Comparison */}
                  <div className="p-3 bg-slate-50/80 rounded-xl border border-slate-100 flex items-center justify-between text-xs">
                    <div>
                      <span className="text-[10px] text-slate-400 block font-medium">Current</span>
                      <span className="font-bold text-slate-800">
                        {isUnassessed ? (
                          <span className="text-slate-500 italic">Not assessed</span>
                        ) : isExplicitZero ? (
                          <span className="text-rose-700 font-bold">Level 0 / 5</span>
                        ) : (
                          `Level ${p.currentLevel} / 5`
                        )}
                      </span>
                    </div>

                    <div className="text-slate-300 font-bold">→</div>

                    <div>
                      <span className="text-[10px] text-slate-400 block font-medium">Required</span>
                      <span className="font-bold text-slate-900">Level {p.requiredLevel} / 5</span>
                    </div>

                    <div className="text-right">
                      {isUnassessed ? (
                        <>
                          <span className="text-[10px] text-slate-400 block font-medium">Status</span>
                          <span className="font-semibold text-slate-600">Needs assessment</span>
                        </>
                      ) : (
                        <>
                          <span className="text-[10px] text-slate-400 block font-medium">Deficit</span>
                          <span className={`font-extrabold ${isExplicitZero ? 'text-rose-600' : 'text-amber-600'}`}>
                            +{p.gap} {p.gap === 1 ? 'level' : 'levels'}
                          </span>
                        </>
                      )}
                    </div>
                  </div>

                  {/* Focus Reason & Next Action */}
                  <div className="space-y-1.5 text-xs">
                    {(focusItem.focusReason || p.whyItMatters) && (
                      <p className="text-slate-700 leading-relaxed font-normal">
                        <span className="font-bold text-slate-900">Why Focus: </span>
                        {focusItem.focusReason || p.whyItMatters}
                      </p>
                    )}
                    {p.nextAction && (
                      <p className="text-blue-700 font-medium leading-relaxed bg-blue-50/60 px-2.5 py-1.5 rounded-lg border border-blue-100">
                        <span className="font-bold">Next Action: </span>
                        {p.nextAction}
                      </p>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* ----------------------------------------------------------------- */}
      {/* CATEGORY DIAGNOSTICS                                              */}
      {/* ----------------------------------------------------------------- */}
      {backendSkillGap?.categoryDiagnostics && backendSkillGap.categoryDiagnostics.length > 0 && (
        <div className="space-y-3.5 pt-2">
          <div>
            <h2 className="text-lg font-black text-slate-950 tracking-tight flex items-center gap-2">
              <span>Category Diagnostics</span>
              <span className="text-xs font-bold px-2 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
                {backendSkillGap.categoryDiagnostics.length} Domains
              </span>
            </h2>
            <p className="text-xs text-slate-500 mt-0.5">
              Readiness and evidence coverage broken down across functional skill categories.
            </p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3.5">
            {backendSkillGap.categoryDiagnostics.map(cat => (
              <div key={cat.categoryName} className="p-4 rounded-2xl bg-white border border-slate-200/90 shadow-2xs space-y-2.5">
                <div className="flex items-center justify-between gap-2">
                  <h3 className="text-xs font-black uppercase tracking-wider text-slate-900 truncate">
                    {cat.categoryName}
                  </h3>
                  <span className="text-xs font-black text-blue-600 shrink-0">
                    {cat.categoryReadiness}%
                  </span>
                </div>
                <div className="w-full bg-slate-100 h-1.5 rounded-full overflow-hidden border border-slate-200/60">
                  <div 
                    className="bg-blue-600 h-full rounded-full transition-all duration-500"
                    style={{ width: `${Math.max(0, Math.min(100, cat.categoryReadiness))}%` }}
                  />
                </div>
                <div className="flex items-center justify-between text-[11px] text-slate-500 pt-0.5">
                  <span>{cat.atBenchmarkCount} at benchmark</span>
                  <span>{cat.assessedCount} / {cat.totalRequirements} assessed</span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* ----------------------------------------------------------------- */}
      {/* ALL SKILL REQUIREMENTS (Grouped by Backend SkillCategory)          */}
      {/* ----------------------------------------------------------------- */}
      <div className="space-y-4 pt-2">
        <div>
          <h2 className="text-lg font-black text-slate-950 tracking-tight">
            All Skill Requirements
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Complete diagnostic breakdown across functional skill domains. Click any requirement to inspect evidence and recommended actions.
          </p>
        </div>

        <div className="space-y-5">
          {groupedRequirements.map(([categoryName, reqs]) => (
            <div key={categoryName} className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs overflow-hidden">
              
              {/* Category Group Header */}
              <div className="px-5 py-3.5 bg-slate-50/90 border-b border-slate-200/80 flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <Layers className="w-4 h-4 text-blue-600" />
                  <h3 className="text-xs font-black uppercase tracking-wider text-slate-800">
                    {categoryName}
                  </h3>
                </div>
                <span className="text-[11px] font-semibold text-slate-500">
                  {reqs.length} {reqs.length === 1 ? 'Requirement' : 'Requirements'}
                </span>
              </div>

              {/* Requirement Items */}
              <div className="divide-y divide-slate-100">
                {reqs.map(req => {
                  const isExpanded = expandedSkillIds.has(req.skillId);
                  const isAtBenchmark = req.status === 'AT_BENCHMARK';
                  const isUnassessed = req.status === 'UNASSESSED' || req.currentLevel === null;
                  const isExplicitZero = req.currentLevel === 0;

                  return (
                    <div key={req.skillId} className="transition-colors hover:bg-slate-50/50">
                      
                      {/* Summary Row */}
                      <div 
                        onClick={() => toggleSkillExpand(req.skillId)}
                        className="px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3 cursor-pointer select-none"
                      >
                        {/* Left: Skill Name & Badges (FIX #3: Unassessed strictly gets neutral icon) */}
                        <div className="flex items-center gap-3 min-w-0">
                          <div className="shrink-0">
                            {isAtBenchmark ? (
                              <CheckCircle2 className="w-5 h-5 text-emerald-600" />
                            ) : isUnassessed ? (
                              <HelpCircle className="w-5 h-5 text-slate-400" />
                            ) : isExplicitZero ? (
                              <AlertCircle className="w-5 h-5 text-rose-500" />
                            ) : req.priority === 'CRITICAL' ? (
                              <AlertCircle className="w-5 h-5 text-rose-500" />
                            ) : req.priority === 'HIGH' ? (
                              <AlertTriangle className="w-5 h-5 text-amber-500" />
                            ) : (
                              <GitCommit className="w-5 h-5 text-blue-500" />
                            )}
                          </div>

                          <div className="min-w-0">
                            <div className="flex flex-wrap items-center gap-2">
                              <span className="text-sm font-extrabold text-slate-900 truncate">
                                {req.skillName}
                              </span>
                              {req.isEssential && (
                                <span className="text-[9px] font-extrabold px-1.5 py-0.5 rounded bg-slate-900 text-white uppercase tracking-wider">
                                  Core
                                </span>
                              )}
                              {isUnassessed ? (
                                <span className="text-[10px] font-bold px-2 py-0.5 rounded border bg-slate-100 text-slate-700 border-slate-200">
                                  Unassessed
                                </span>
                              ) : isExplicitZero ? (
                                <span className="text-[10px] font-bold px-2 py-0.5 rounded border bg-rose-50 text-rose-800 border-rose-200">
                                  Level 0 · Significant Gap
                                </span>
                              ) : (
                                <span className={`text-[10px] font-bold px-2 py-0.5 rounded border ${getStatusBadgeClass(req.status)}`}>
                                  {formatStatusLabel(req.status)}
                                </span>
                              )}
                            </div>
                          </div>
                        </div>

                        {/* Right: Level Indicators & Expand Toggle */}
                        <div className="flex items-center justify-between sm:justify-end gap-5 shrink-0">
                          
                          {/* Current vs Target indicator */}
                          <div className="flex items-center gap-3 text-xs">
                            <div className="text-right">
                              <span className="text-[10px] text-slate-400 block font-medium">Current</span>
                              <span className="font-bold text-slate-800">
                                {isUnassessed ? (
                                  <span className="text-slate-400 italic">Not assessed</span>
                                ) : isExplicitZero ? (
                                  <span className="text-rose-600 font-bold">Level 0</span>
                                ) : (
                                  `Level ${req.currentLevel}`
                                )}
                              </span>
                            </div>

                            <span className="text-slate-300 font-bold">/</span>

                            <div>
                              <span className="text-[10px] text-slate-400 block font-medium">Target</span>
                              <span className="font-bold text-slate-900">Level {req.requiredLevel}</span>
                            </div>
                          </div>

                          {/* Quick Resources Button */}
                          <button
                            onClick={(e) => {
                              e.stopPropagation();
                              setActiveSkillResourceModal({
                                skillId: req.skillId,
                                skillName: req.skillName,
                                status: isUnassessed ? 'UNASSESSED' : isAtBenchmark ? 'AT_BENCHMARK' : 'SIGNIFICANT_GAP'
                              });
                            }}
                            className="px-2.5 py-1 text-[11px] font-bold text-indigo-700 bg-indigo-50 hover:bg-indigo-100 rounded-lg border border-indigo-200 transition flex items-center gap-1 cursor-pointer shrink-0"
                            title="View learning resources"
                          >
                            <BookOpen className="w-3.5 h-3.5" />
                            <span className="hidden sm:inline">Resources</span>
                          </button>

                          {/* Expand chevron */}
                          <button 
                            className="p-1 rounded-lg hover:bg-slate-100 text-slate-400 transition-colors"
                            aria-label="Toggle requirement details"
                          >
                            {isExpanded ? (
                              <ChevronUp className="w-4 h-4 text-slate-600" />
                            ) : (
                              <ChevronDown className="w-4 h-4 text-slate-400" />
                            )}
                          </button>
                        </div>
                      </div>

                      {/* Expandable Diagnostic Detail Panel (FIX #3: Neutral, informative explanations) */}
                      {isExpanded && (
                        <div className="px-5 pb-5 pt-1 bg-slate-50/70 border-t border-slate-100 text-xs space-y-4">
                          
                          {/* Details Grid */}
                          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3 p-3.5 bg-white rounded-xl border border-slate-200/80">
                            <div>
                              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                                Status
                              </span>
                              <span className="font-bold text-slate-800 block mt-0.5">
                                {isUnassessed 
                                  ? 'Unassessed' 
                                  : isExplicitZero 
                                  ? 'Significant Gap (L0)' 
                                  : formatStatusLabel(req.status)}
                              </span>
                            </div>
                            <div>
                              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                                Priority
                              </span>
                              <span className="font-bold text-slate-800 block mt-0.5">
                                {isUnassessed ? `${req.priority} (Pending)` : req.priority}
                              </span>
                            </div>
                            <div>
                              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                                Essentiality
                              </span>
                              <span className="font-bold text-slate-800 block mt-0.5">
                                {req.isEssential ? 'Core Essential' : 'Supporting'}
                              </span>
                            </div>
                            <div>
                              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                                Capability Gap
                              </span>
                              <span className="font-bold text-slate-800 block mt-0.5">
                                {isAtBenchmark 
                                  ? 'Benchmark Met' 
                                  : isUnassessed 
                                  ? 'Unassessed' 
                                  : `+${req.gap} levels`}
                              </span>
                            </div>
                            <div>
                              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                                Evidence
                              </span>
                              <span className="font-bold text-slate-800 block mt-0.5 capitalize">
                                {isUnassessed ? 'None' : `${(req.evidenceSource || 'Self-Assessment').toLowerCase().replace('_', ' ')} (${(req.evidenceConfidence || 'Medium').toLowerCase()})`}
                              </span>
                            </div>
                            <div>
                              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                                Dependency
                              </span>
                              <span className="font-bold text-slate-800 block mt-0.5">
                                {req.dependencyStatus === 'BLOCKS_OTHER_REQUIREMENTS' 
                                  ? 'Prerequisite' 
                                  : req.dependencyStatus === 'BLOCKED_BY_PREREQUISITES' 
                                  ? 'Has Prereqs' 
                                  : 'Independent'}
                              </span>
                            </div>
                          </div>

                          {/* Prerequisite Tags */}
                          {req.dependencyStatus === 'BLOCKS_OTHER_REQUIREMENTS' && req.unblockedSkills && req.unblockedSkills.length > 0 && (
                            <div className="p-2.5 rounded-xl bg-indigo-50/80 border border-indigo-200/80 text-xs text-indigo-800 flex items-center gap-2">
                              <span className="font-bold uppercase tracking-wider text-[10px] text-indigo-900">Unlocks Downstream:</span>
                              <span>{req.unblockedSkills.join(', ')}</span>
                            </div>
                          )}
                          {req.dependencyStatus === 'BLOCKED_BY_PREREQUISITES' && req.missingPrerequisites && req.missingPrerequisites.length > 0 && (
                            <div className="p-2.5 rounded-xl bg-amber-50/80 border border-amber-200/80 text-xs text-amber-800 flex items-center gap-2">
                              <span className="font-bold uppercase tracking-wider text-[10px] text-amber-900">Recommended Prerequisite(s):</span>
                              <span>{req.missingPrerequisites.join(', ')}</span>
                            </div>
                          )}

                          {/* Explanations */}
                          <div className="space-y-2.5">
                            {(req.priorityReason || req.whyItMatters) && (
                              <div className="p-3 bg-white rounded-xl border border-slate-200/70 space-y-1">
                                <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                                  Diagnostic Rationale & Priority Reason
                                </span>
                                <p className="text-xs text-slate-700 leading-relaxed font-normal">
                                  {req.priorityReason || req.whyItMatters}
                                </p>
                              </div>
                            )}

                            <div className="p-3 bg-white rounded-xl border border-slate-200/70 space-y-1">
                              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                                Your Evidence
                              </span>
                              <p className="text-xs text-slate-700 leading-relaxed font-normal">
                                {isUnassessed 
                                  ? 'No baseline rating recorded for this skill yet. Complete Discovery self-assessment to update your capability record.'
                                  : isExplicitZero
                                  ? 'Explicitly assessed at Level 0 (No current proficiency). This represents a primary capability gap to develop.'
                                  : `Recorded at Level ${req.currentLevel} of 5. ${
                                      req.currentLevel! >= req.requiredLevel 
                                        ? 'Demonstrates required capability for this career.' 
                                        : `Currently ${req.gap} level(s) below benchmark proficiency.`
                                    }`}
                              </p>
                            </div>

                            {req.nextAction && (
                              <div className={`p-3 rounded-xl border space-y-1 ${
                                isUnassessed 
                                  ? 'bg-slate-100/80 border-slate-200/80 text-slate-800'
                                  : isExplicitZero
                                  ? 'bg-rose-50/60 border-rose-200/80 text-rose-950'
                                  : isAtBenchmark
                                  ? 'bg-emerald-50/60 border-emerald-200/80 text-emerald-950'
                                  : 'bg-blue-50/60 border-blue-200/70 text-slate-800'
                              }`}>
                                <span className={`text-[10px] font-bold uppercase tracking-wider block ${
                                  isUnassessed 
                                    ? 'text-slate-600'
                                    : isExplicitZero
                                    ? 'text-rose-700'
                                    : isAtBenchmark
                                    ? 'text-emerald-700'
                                    : 'text-blue-700'
                                }`}>
                                  {isUnassessed ? 'Next Step: Complete Assessment' : 'Recommended Next Action'}
                                </span>
                                <p className="text-xs font-medium leading-relaxed">
                                  {req.nextAction}
                                </p>
                              </div>
                            )}

                            {/* Learning Resources Trigger */}
                            <div className="pt-2 flex flex-wrap items-center justify-between gap-3 border-t border-slate-200/80">
                              <button
                                onClick={(e) => {
                                  e.stopPropagation();
                                  setActiveSkillResourceModal({
                                    skillId: req.skillId,
                                    skillName: req.skillName,
                                    status: isUnassessed ? 'UNASSESSED' : isAtBenchmark ? 'AT_BENCHMARK' : 'SIGNIFICANT_GAP'
                                  });
                                }}
                                className={`px-3 py-1.5 rounded-xl font-bold text-xs flex items-center gap-1.5 transition cursor-pointer shadow-xs ${
                                  isUnassessed
                                    ? 'bg-slate-100 hover:bg-slate-200 text-slate-700 border border-slate-300'
                                    : isAtBenchmark
                                    ? 'bg-emerald-50 hover:bg-emerald-100 text-emerald-800 border border-emerald-200'
                                    : 'bg-indigo-600 hover:bg-indigo-700 text-white'
                                }`}
                              >
                                <BookOpen className="w-3.5 h-3.5" />
                                <span>
                                  {isUnassessed 
                                    ? 'Learn About This Skill' 
                                    : isAtBenchmark 
                                    ? 'Reference & Deep-Dive Resources' 
                                    : 'Recommended Learning Resources'}
                                </span>
                              </button>
                              <span className="text-[11px] text-slate-500 italic">
                                {isUnassessed 
                                  ? 'Study foundational material before self-assessment'
                                  : isAtBenchmark
                                  ? 'Targeted documentation & architecture references'
                                  : 'Curated materials to close this capability gap'}
                              </span>
                            </div>
                          </div>

                        </div>
                      )}

                    </div>
                  );
                })}
              </div>

            </div>
          ))}
        </div>
      </div>

      {/* ----------------------------------------------------------------- */}
      {/* NEXT STEP CTA BANNER                                              */}
      {/* ----------------------------------------------------------------- */}
      <div className="p-6 sm:p-8 bg-slate-900 text-white rounded-3xl shadow-xl flex flex-col sm:flex-row sm:items-center justify-between gap-6">
        <div className="space-y-1.5 max-w-xl">
          <span className="text-[10px] font-extrabold uppercase tracking-widest text-blue-400 block">
            Next Transition Step
          </span>
          <h3 className="text-xl sm:text-2xl font-black tracking-tight">
            Ready to turn these gaps into a plan?
          </h3>
          <p className="text-xs sm:text-sm text-slate-300 font-normal leading-relaxed">
            Generate a personalized, phased learning roadmap designed to systematically bridge each priority requirement.
          </p>
        </div>

        <button
          onClick={() => navigateTo('roadmap')}
          className="px-6 py-3.5 bg-blue-600 hover:bg-blue-500 text-white font-bold text-xs rounded-xl shadow-md transition-all flex items-center justify-center gap-2 shrink-0 cursor-pointer"
        >
          <Map className="w-4 h-4" />
          <span>Build My Learning Plan</span>
          <ArrowRight className="w-4 h-4" />
        </button>
      </div>

      {/* LEARNING RESOURCES MODAL */}
      {activeSkillResourceModal && (
        <LearningResourcesModal
          isOpen={!!activeSkillResourceModal}
          onClose={() => setActiveSkillResourceModal(null)}
          title={activeSkillResourceModal.skillName}
          subtitle="Curated, verified learning materials for this skill capability"
          type="skill"
          targetId={activeSkillResourceModal.skillId}
          statusContext={activeSkillResourceModal.status}
        />
      )}

      {/* AI GROUNDED SKILL GAP EXPLANATION MODAL */}
      <AiExplanationModal
        isOpen={aiModalOpen}
        onClose={() => setAiModalOpen(false)}
        isLoading={aiLoading}
        data={aiData}
        error={aiError}
        onRetry={() => triggerSkillGapAiExplanation(aiTargetSkill?.skillId, aiTargetSkill?.skillName)}
        contextTitle={aiTargetSkill?.skillName ? `Skill Gap: ${aiTargetSkill.skillName}` : `Skill Gap: ${careerTitle}`}
        contextSubtitle="Deterministic DAG skill dependency analysis contextualized by Gemini"
      />

    </div>
  );
};

// -----------------------------------------------------------------------------
// HELPER FORMATTERS & STYLING CLASSES
// -----------------------------------------------------------------------------

function formatStatusLabel(status: GapStatus | string): string {
  switch (status) {
    case 'AT_BENCHMARK':
      return 'At Benchmark';
    case 'DEVELOPING':
      return 'Developing';
    case 'SIGNIFICANT_GAP':
      return 'Significant Gap';
    case 'UNASSESSED':
      return 'Unassessed';
    default:
      return status;
  }
}

function getStatusBadgeClass(status: GapStatus | string): string {
  switch (status) {
    case 'AT_BENCHMARK':
      return 'bg-emerald-50 text-emerald-800 border-emerald-200';
    case 'DEVELOPING':
      return 'bg-blue-50 text-blue-800 border-blue-200';
    case 'SIGNIFICANT_GAP':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    case 'UNASSESSED':
      return 'bg-slate-100 text-slate-700 border-slate-200';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

function getPriorityBadgeClass(priority: GapPriority | string): string {
  switch (priority.toUpperCase()) {
    case 'CRITICAL':
      return 'bg-rose-50 text-rose-800 border-rose-200 font-extrabold';
    case 'HIGH':
      return 'bg-amber-50 text-amber-800 border-amber-200 font-extrabold';
    case 'MEDIUM':
      return 'bg-blue-50 text-blue-800 border-blue-200 font-medium';
    case 'LOW':
      return 'bg-slate-100 text-slate-700 border-slate-200 font-medium';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200 font-medium';
  }
}
