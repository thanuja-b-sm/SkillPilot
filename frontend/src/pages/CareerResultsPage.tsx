import React, { useState, useMemo } from 'react';
import { useApp } from '../context/AppContext';
import { CareerMatchResult } from '../types';
import { 
  Target, 
  Search, 
  CheckCircle2, 
  AlertCircle, 
  ArrowRight, 
  Sparkles, 
  ShieldCheck, 
  Briefcase, 
  RefreshCw, 
  Loader2, 
  Bookmark, 
  ChevronDown, 
  ChevronUp, 
  X,
  Compass,
  Layers,
  GraduationCap,
  History
} from 'lucide-react';

import { useCareerMatches } from '../features/matches/useCareerMatches';
import { useTargetCareer } from '../features/target/useTargetCareer';
import { useSavedCareers } from '../features/saved-careers/useSavedCareers';
import { RecommendationHistoryModal } from '../features/matches/RecommendationHistoryModal';
import { MarketSnapshot } from '../features/market/components/MarketSnapshot';
import { aiApi, AiStructuredResponse } from '../api/ai.api';
import { AiExplanationModal } from '../components/AiExplanationModal';
import { analytics } from '../services/analytics.service';

export const CareerResultsPage: React.FC = () => {
  const { userRole, navigateTo } = useApp();
  const { 
    matches: careerMatches,
    recommendedList, 
    excludedList, 
    isLoading: isLoadingMatches, 
    error: matchesError, 
    recalculate: recalculateCareerMatches 
  } = useCareerMatches();
  const { selectedTargetCareer, selectTarget: selectTargetCareer } = useTargetCareer();
  const { savedCareerIds, toggleSaveCareer } = useSavedCareers();

  const [activeTab, setActiveTab] = useState<'all' | 'strong' | 'saved'>('all');
  const [searchTerm, setSearchTerm] = useState('');
  const [expandedWhyIds, setExpandedWhyIds] = useState<Set<string>>(new Set());
  const [exploredMatch, setExploredMatch] = useState<CareerMatchResult | null>(null);
  const [isSavingTarget, setIsSavingTarget] = useState(false);
  const [showExcludedSection, setShowExcludedSection] = useState(false);
  const [showHistoryModal, setShowHistoryModal] = useState(false);

  // AI Grounded Explanation Modal State
  const [aiModalOpen, setAiModalOpen] = useState(false);
  const [aiLoading, setAiLoading] = useState(false);
  const [aiData, setAiData] = useState<AiStructuredResponse | null>(null);
  const [aiError, setAiError] = useState<string | null>(null);
  const [aiCareerTarget, setAiCareerTarget] = useState<{ id?: string; title: string } | null>(null);

  const triggerCareerAiExplanation = async (careerId?: string, careerTitle?: string) => {
    setAiModalOpen(true);
    setAiLoading(true);
    setAiError(null);
    setAiData(null);
    setAiCareerTarget({ id: careerId, title: careerTitle || 'Career Match' });
    try {
      const res = await aiApi.explainCareer(careerId);
      setAiData(res);
    } catch (err: any) {
      setAiError(err?.message || 'Failed to generate grounded AI explanation');
    } finally {
      setAiLoading(false);
    }
  };

  const isGuest = userRole === 'guest';

  React.useEffect(() => {
    analytics.pageView('career_results');
    if (careerMatches && careerMatches.length > 0) {
      analytics.matchesView(careerMatches.length);
    }
  }, [careerMatches]);

  // Toggle expandable "Why this fits" dimension breakdown
  const toggleExpandedWhy = (careerId: string) => {
    setExpandedWhyIds(prev => {
      const next = new Set(prev);
      if (next.has(careerId)) {
        next.delete(careerId);
      } else {
        next.add(careerId);
        analytics.careerView(careerId, 'career_match_inspection');
      }
      return next;
    });
  };


  // Filter recommended careers by tab and search
  const filteredMatches = useMemo(() => {
    return recommendedList.filter(match => {
      const score = match.fitScore ?? match.matchScore ?? 0;
      if (activeTab === 'strong' && score < 75) {
        return false;
      }
      if (activeTab === 'saved' && !savedCareerIds.has(match.career.id)) {
        return false;
      }

      if (searchTerm.trim()) {
        const query = searchTerm.toLowerCase();
        const titleMatch = match.career.title.toLowerCase().includes(query);
        const catMatch = (match.career.category || '').toLowerCase().includes(query);
        const descMatch = (match.career.description || '').toLowerCase().includes(query);
        return titleMatch || catMatch || descMatch;
      }

      return true;
    });
  }, [recommendedList, activeTab, savedCareerIds, searchTerm]);

  // Hierarchical partitioning to emphasize Top 5 while keeping all 12 accessible
  const topMatch = filteredMatches.length > 0 ? filteredMatches[0] : null;
  const featuredMatches = filteredMatches.length > 1 ? filteredMatches.slice(1, 5) : [];
  const additionalMatches = filteredMatches.length > 5 ? filteredMatches.slice(5) : [];

  const handleSelectAsTarget = async (careerId: string) => {
    setIsSavingTarget(true);
    try {
      const success = await selectTargetCareer(careerId);
      if (success) {
        navigateTo('target-selection');
      }
    } finally {
      setIsSavingTarget(false);
    }
  };

  if (isGuest) {
    return (
      <div className="max-w-xl mx-auto my-14 p-8 bg-white rounded-3xl border border-slate-200/90 text-center space-y-5 shadow-lg">
        <div className="w-16 h-16 rounded-2xl bg-blue-50 text-blue-600 mx-auto flex items-center justify-center">
          <Compass className="w-8 h-8" />
        </div>
        <div className="space-y-2">
          <h2 className="text-2xl font-black text-slate-900 tracking-tight">Sign in to view Career Matches</h2>
          <p className="text-sm text-slate-600 leading-relaxed">
            Career intelligence is generated strictly from your saved profile, interests, skill ratings, and career assessment answers.
          </p>
        </div>
        <button 
          onClick={() => navigateTo('login')} 
          className="px-6 py-3 bg-blue-600 hover:bg-blue-700 text-white font-bold text-sm rounded-xl shadow-md transition-all cursor-pointer"
        >
          Sign In to Your Account
        </button>
      </div>
    );
  }

  // Calculate highest evidence confidence across results
  const overallConfidence = topMatch?.confidence || topMatch?.confidenceLevel || 'MEDIUM';

  return (
    <div className="relative max-w-6xl mx-auto pb-24 text-left">
      <div className="space-y-8">

        {/* ------------------------------------------------------------- */}
        {/* HEADER SECTION                                                */}
        {/* ------------------------------------------------------------- */}
        <div className="bg-white rounded-3xl p-6 sm:p-8 border border-slate-200/90 shadow-xs space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-100">
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-blue-50 border border-blue-200 text-blue-700 text-xs font-semibold">
                  <Sparkles className="w-3.5 h-3.5" /> Career Intelligence v5.0
                </span>
                <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-emerald-50 text-emerald-800 border border-emerald-200 text-xs font-semibold">
                  <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" /> Evidence-Backed
                </span>
                <span className="text-xs font-bold text-slate-500 bg-slate-100 px-2.5 py-1 rounded-full">
                  Confidence: <span className="text-slate-900">{overallConfidence}</span>
                </span>
              </div>
              <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-950 mt-2 tracking-tight">
                Your Career Matches
              </h1>
              <p className="text-xs sm:text-sm text-slate-600 font-normal mt-0.5">
                Deterministic matching based on your interests, assessed skills, and career assessment.
              </p>
            </div>

            <div className="flex items-center gap-3 shrink-0">
              <button
                onClick={() => setShowHistoryModal(true)}
                className="px-4 py-2.5 bg-white hover:bg-slate-50 text-slate-700 text-xs font-bold rounded-xl flex items-center gap-2 transition-colors border border-slate-200 cursor-pointer shadow-xs"
                title="View recommendation run history and version comparison"
              >
                <History className="w-4 h-4 text-slate-600" />
                <span>History</span>
              </button>

              <button
                onClick={recalculateCareerMatches}
                disabled={isLoadingMatches}
                className="px-4 py-2.5 bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold rounded-xl flex items-center gap-2 transition-colors border border-slate-200 disabled:opacity-50 cursor-pointer shadow-xs"
                title="Recalculate matches from current evidence"
              >
                {isLoadingMatches ? (
                  <Loader2 className="w-4 h-4 animate-spin text-blue-600" />
                ) : (
                  <RefreshCw className="w-4 h-4 text-slate-600" />
                )}
                <span>{isLoadingMatches ? 'Recalculating…' : 'Refresh Analysis'}</span>
              </button>

              {selectedTargetCareer && (
                <div 
                  onClick={() => navigateTo('target-selection')}
                  className="hidden md:flex items-center gap-2 px-3 py-2 bg-slate-900 text-white rounded-xl text-xs cursor-pointer hover:bg-slate-800 transition-colors"
                  title="Current Target Career"
                >
                  <Target className="w-3.5 h-3.5 text-blue-400" />
                  <div>
                    <span className="text-[10px] text-slate-400 block uppercase font-bold">Target</span>
                    <span className="font-bold text-blue-300 truncate max-w-[130px] block">{selectedTargetCareer.title}</span>
                  </div>
                </div>
              )}
            </div>
          </div>

          {/* Filter Bar */}
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-1">
            <div className="flex items-center gap-1.5 bg-slate-100/90 p-1 rounded-xl border border-slate-200/80 text-xs font-semibold">
              <button
                onClick={() => setActiveTab('all')}
                className={`px-3.5 py-1.5 rounded-lg transition-all cursor-pointer ${
                  activeTab === 'all' 
                    ? 'bg-white text-blue-700 shadow-xs font-bold' 
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                All Recommendations ({recommendedList.length})
              </button>
              <button
                onClick={() => setActiveTab('strong')}
                className={`px-3.5 py-1.5 rounded-lg transition-all cursor-pointer ${
                  activeTab === 'strong' 
                    ? 'bg-white text-blue-700 shadow-xs font-bold' 
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                ⭐ Strong Fits
              </button>
              <button
                onClick={() => setActiveTab('saved')}
                className={`px-3.5 py-1.5 rounded-lg transition-all cursor-pointer flex items-center gap-1 ${
                  activeTab === 'saved' 
                    ? 'bg-white text-blue-700 shadow-xs font-bold' 
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                <Bookmark className="w-3 h-3 text-rose-500" />
                <span>Saved ({savedCareerIds.size})</span>
              </button>
            </div>

            {/* Compact Search */}
            <div className="relative max-w-xs w-full">
              <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-2.5" />
              <input
                type="text"
                value={searchTerm}
                onChange={e => setSearchTerm(e.target.value)}
                placeholder="Search matching careers..."
                className="w-full pl-8 pr-3 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 placeholder-slate-400"
              />
              {searchTerm && (
                <button 
                  onClick={() => setSearchTerm('')}
                  className="absolute right-2.5 top-2 text-slate-400 hover:text-slate-600"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              )}
            </div>
          </div>
        </div>

        {/* ------------------------------------------------------------- */}
        {/* ERROR STATE                                                   */}
        {/* ------------------------------------------------------------- */}
        {matchesError && (
          <div className="bg-rose-50/90 rounded-3xl p-8 border border-rose-200 text-center space-y-4 shadow-xs">
            <div className="w-12 h-12 rounded-2xl bg-rose-100 text-rose-600 mx-auto flex items-center justify-center">
              <AlertCircle className="w-6 h-6" />
            </div>
            <div className="space-y-1">
              <h3 className="text-lg font-bold text-rose-950">Career analysis unavailable</h3>
              <p className="text-xs text-rose-700 max-w-md mx-auto">
                {matchesError}
              </p>
            </div>
            <button
              onClick={recalculateCareerMatches}
              disabled={isLoadingMatches}
              className="px-5 py-2.5 bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold rounded-xl transition-colors cursor-pointer shadow-xs disabled:opacity-50"
            >
              {isLoadingMatches ? 'Retrying…' : 'Retry Analysis'}
            </button>
          </div>
        )}

        {/* ------------------------------------------------------------- */}
        {/* EMPTY STATE                                                   */}
        {/* ------------------------------------------------------------- */}
        {!isLoadingMatches && !matchesError && filteredMatches.length === 0 && (
          <div className="bg-white rounded-3xl p-10 border border-slate-200 text-center space-y-4 shadow-xs">
            <AlertCircle className="w-10 h-10 text-amber-500 mx-auto" />
            <div className="space-y-1">
              <h3 className="text-lg font-bold text-slate-900">No career matches found</h3>
              <p className="text-xs text-slate-500 max-w-md mx-auto">
                {activeTab !== 'all' || searchTerm 
                  ? 'No careers match your current filter or search criteria. Try selecting "All Recommendations" or resetting search.'
                  : 'Complete the Career Discovery process (interests, skills, and questionnaire) to generate personalized matches.'}
              </p>
            </div>
            {activeTab !== 'all' || searchTerm ? (
              <button
                onClick={() => { setActiveTab('all'); setSearchTerm(''); }}
                className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold rounded-xl transition-colors cursor-pointer"
              >
                Reset Filters
              </button>
            ) : (
              <button
                onClick={() => navigateTo('discovery')}
                className="px-5 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl transition-colors cursor-pointer shadow-xs"
              >
                Start Career Discovery
              </button>
            )}
          </div>
        )}

        {/* ------------------------------------------------------------- */}
        {/* TOP MATCH HERO CARD (Rank #1)                                 */}
        {/* ------------------------------------------------------------- */}
        {topMatch && (
          <div className="relative">
            <div className="bg-gradient-to-b from-white to-slate-50/50 rounded-3xl p-6 sm:p-8 border-2 border-blue-500/80 shadow-md space-y-6">
              
              {/* Top Banner Row */}
              <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-4">
                <div className="space-y-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="inline-flex items-center gap-1 px-3 py-1 rounded-full bg-blue-600 text-white text-xs font-extrabold uppercase tracking-wider shadow-xs">
                      <Sparkles className="w-3.5 h-3.5" /> Top Recommendation
                    </span>
                    <span className="text-xs font-bold text-slate-600 bg-slate-100 px-2.5 py-1 rounded-full border border-slate-200">
                      {topMatch.career.category}
                    </span>
                    <span className={`text-xs font-bold px-2.5 py-1 rounded-full border ${getFitLabelBadgeClass(topMatch.fitLabel || 'STRONG FIT')}`}>
                      {topMatch.fitLabel || 'STRONG FIT'}
                    </span>
                  </div>

                  <h2 className="text-2xl sm:text-3xl font-black text-slate-950 tracking-tight">
                    {topMatch.career.title}
                  </h2>
                  <p className="text-xs sm:text-sm text-slate-600 leading-relaxed max-w-3xl">
                    {topMatch.career.description}
                  </p>
                </div>

                {/* Bookmark Toggle */}
                <button
                  onClick={() => toggleSaveCareer(topMatch.career.id)}
                  className={`p-2.5 rounded-xl border transition-all cursor-pointer self-start ${
                    savedCareerIds.has(topMatch.career.id)
                      ? 'bg-rose-50 text-rose-600 border-rose-200 shadow-xs'
                      : 'bg-white text-slate-400 hover:text-slate-600 border-slate-200 hover:bg-slate-50'
                  }`}
                  title={savedCareerIds.has(topMatch.career.id) ? 'Remove from Saved' : 'Save Career'}
                >
                  <Bookmark className={`w-5 h-5 ${savedCareerIds.has(topMatch.career.id) ? 'fill-rose-500' : ''}`} />
                </button>
              </div>

              {/* Distinct Metrics Row: Career Fit, Skill Evidence, Confidence */}
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 p-4 bg-white rounded-2xl border border-slate-200/90 shadow-xs">
                {/* Metric 1: Career Fit */}
                <div className="flex items-center gap-3.5 p-3 rounded-xl bg-slate-50/70 border border-slate-100">
                  <div className="w-12 h-12 rounded-xl bg-slate-900 text-blue-400 flex flex-col items-center justify-center shrink-0 shadow-xs">
                    <span className="text-base font-black leading-none">{topMatch.fitScore ?? topMatch.matchScore}</span>
                    <span className="text-[9px] text-slate-400 font-semibold">/100</span>
                  </div>
                  <div>
                    <span className="text-[10px] font-bold text-slate-400 uppercase block tracking-wider">Career Fit</span>
                    <span className="text-sm font-extrabold text-slate-900">{topMatch.fitLabel || 'Fit Score'}</span>
                    <span className="text-[10px] text-slate-500 block">Overall Alignment</span>
                  </div>
                </div>

                {/* Metric 2: Skill Evidence (Requirements Assessed) */}
                <div className="flex items-center gap-3.5 p-3 rounded-xl bg-slate-50/70 border border-slate-100">
                  <div className="w-12 h-12 rounded-xl bg-blue-50 text-blue-700 flex flex-col items-center justify-center shrink-0 border border-blue-100">
                    <span className="text-sm font-black leading-none">
                      {topMatch.assessedSkillsCount !== undefined && topMatch.totalRequiredSkillsCount !== undefined
                        ? `${topMatch.assessedSkillsCount}/${topMatch.totalRequiredSkillsCount}`
                        : `${Math.round(topMatch.skillCoverage ?? 0)}%`}
                    </span>
                    <span className="text-[8px] text-blue-600 font-semibold uppercase mt-0.5">Assessed</span>
                  </div>
                  <div>
                    <span className="text-[10px] font-bold text-slate-400 uppercase block tracking-wider">Skill Evidence</span>
                    <span className="text-sm font-extrabold text-slate-900">
                      Requirements Assessed {topMatch.assessedSkillsCount !== undefined && topMatch.totalRequiredSkillsCount !== undefined ? `${topMatch.assessedSkillsCount}/${topMatch.totalRequiredSkillsCount}` : ''}
                    </span>
                    <span className="text-[10px] text-slate-500 block">
                      {Math.round(topMatch.skillCoverage ?? 0)}% of requirements evaluated
                    </span>
                  </div>
                </div>

                {/* Metric 3: Confidence */}
                <div className="flex items-center gap-3.5 p-3 rounded-xl bg-slate-50/70 border border-slate-100">
                  <div className="w-12 h-12 rounded-xl bg-emerald-50 text-emerald-700 flex flex-col items-center justify-center shrink-0 border border-emerald-100">
                    <span className="text-sm font-black leading-none">{topMatch.confidence || topMatch.confidenceLevel || 'MEDIUM'}</span>
                  </div>
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center gap-1.5">
                      <span className="text-[10px] font-bold text-slate-400 uppercase block tracking-wider">Confidence</span>
                      <span className="text-xs font-extrabold text-slate-900">{topMatch.confidence || 'Evidence'}</span>
                    </div>
                    {topMatch.confidenceReasons && topMatch.confidenceReasons.length > 0 ? (
                      <div className="space-y-0.5 mt-0.5">
                        {topMatch.confidenceReasons.map((reason, rIdx) => (
                          <span key={rIdx} className="text-[10px] text-slate-600 block truncate">
                            ✓ {reason}
                          </span>
                        ))}
                      </div>
                    ) : (
                      <span className="text-[10px] text-slate-500 block">
                        {topMatch.evidenceCoverage ? `${Math.round(topMatch.evidenceCoverage)}% evidence coverage` : 'Evidence-backed rating'}
                      </span>
                    )}
                  </div>
                </div>
              </div>

              {/* Evidence-Backed "Why This Fits" Narrative */}
              <div className="p-4 bg-blue-50/60 rounded-2xl border border-blue-200/80 space-y-1">
                <span className="text-[10px] font-extrabold text-blue-700 uppercase tracking-wider block">
                  Why this fits
                </span>
                <p className="text-xs sm:text-sm text-slate-800 font-medium leading-relaxed">
                  {topMatch.fitReason}
                </p>
              </div>

              {/* Evidence-Backed Strengths & Important Gaps */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                {/* Strengths */}
                <div className="p-4 bg-emerald-50/40 rounded-2xl border border-emerald-200/80 space-y-2">
                  <div className="flex items-center justify-between text-xs font-bold text-emerald-800">
                    <div className="flex items-center gap-1.5">
                      <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                      <span>
                        {(topMatch.strengths || []).length > 0
                          ? `Your Strengths (${topMatch.strengths.length})`
                          : (topMatch.assessedSkillsCount ?? 0) > 0
                            ? 'No strong skill matches yet'
                            : 'No skills assessed yet'}
                      </span>
                    </div>
                  </div>
                  <ul className="space-y-1.5">
                    {(topMatch.strengths || []).length > 0 ? (
                      topMatch.strengths.map((s, idx) => (
                        <li key={idx} className="text-xs text-slate-700 flex items-start gap-2">
                          <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 mt-1.5 shrink-0" />
                          <span>{s}</span>
                        </li>
                      ))
                    ) : (topMatch.assessedSkillsCount ?? 0) > 0 ? (
                      <li className="text-xs text-slate-600 leading-relaxed">
                        None of your assessed skills currently meet the target proficiency level for this role. Review the growth gaps below to plan your upskilling.
                      </li>
                    ) : (
                      <li className="text-xs text-slate-500 italic leading-relaxed">
                        Complete skill self-assessments in Discovery to evaluate your strengths against this role.
                      </li>
                    )}
                  </ul>
                </div>

                {/* Important Gaps */}
                <div className="p-4 bg-amber-50/40 rounded-2xl border border-amber-200/80 space-y-2">
                  <div className="flex items-center gap-1.5 text-xs font-bold text-amber-800">
                    <AlertCircle className="w-4 h-4 text-amber-600" />
                    <span>Key Growth Gaps ({(topMatch.gaps || []).length})</span>
                  </div>
                  <ul className="space-y-1.5">
                    {(topMatch.gaps || []).length > 0 ? (
                      topMatch.gaps.map((g, idx) => (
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

              {/* Expandable Dimension Breakdown ("Why this career") */}
              <div>
                <button
                  onClick={() => toggleExpandedWhy(topMatch.career.id)}
                  className="text-xs font-bold text-blue-600 hover:text-blue-800 flex items-center gap-1 cursor-pointer transition-colors"
                >
                  <span>{expandedWhyIds.has(topMatch.career.id) ? 'Hide Dimension Breakdown' : 'View Full Dimension Breakdown'}</span>
                  {expandedWhyIds.has(topMatch.career.id) ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
                </button>

                {expandedWhyIds.has(topMatch.career.id) && topMatch.dimensionScores && (
                  <div className="mt-3 p-4 bg-slate-50 rounded-2xl border border-slate-200 space-y-3 text-xs">
                    <div className="flex items-center justify-between pb-2 border-b border-slate-200">
                      <span className="text-[11px] font-bold text-slate-600 uppercase tracking-wider">
                        Evidence Dimension Breakdown
                      </span>
                      <span className="text-[10px] text-slate-500 font-medium">
                        Career Intelligence {topMatch.algorithmVersion || 'v4.0'}
                      </span>
                    </div>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      {Object.entries(topMatch.dimensionScores).map(([dim, score]) => {
                        const explanation = topMatch.dimensionExplanations?.[dim];
                        return (
                          <div key={dim} className="p-3 bg-white rounded-xl border border-slate-200/80 space-y-1.5 shadow-2xs">
                            <div className="flex items-center justify-between">
                              <span className="font-bold text-slate-800">{dim}</span>
                              <span className="font-extrabold text-blue-700 bg-blue-50 px-2 py-0.5 rounded-md border border-blue-200">
                                {Math.round(Number(score))} / 100
                              </span>
                            </div>
                            <div className="w-full bg-slate-100 rounded-full h-1.5 overflow-hidden">
                              <div 
                                className="bg-blue-600 h-1.5 rounded-full transition-all"
                                style={{ width: `${Math.min(100, Math.max(0, Math.round(Number(score))))}%` }}
                              />
                            </div>
                            {explanation && (
                              <p className="text-[11px] text-slate-600 leading-snug pt-0.5">
                                {explanation}
                              </p>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  </div>
                )}
              </div>

              {/* Actions Row */}
              <div className="pt-2 flex flex-col sm:flex-row items-center gap-3 border-t border-slate-100">
                <button
                  onClick={() => triggerCareerAiExplanation(topMatch.career.id, topMatch.career.title)}
                  className="w-full sm:w-auto px-5 py-3 bg-gradient-to-r from-indigo-600 to-cyan-600 hover:from-indigo-500 hover:to-cyan-500 text-white font-bold text-xs rounded-xl shadow-md transition-all cursor-pointer flex items-center justify-center gap-2"
                >
                  <Sparkles className="w-4 h-4 text-cyan-200" />
                  <span>Explain Match with AI</span>
                </button>

                <button
                  onClick={() => setExploredMatch(topMatch)}
                  className="w-full sm:w-auto px-6 py-3 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-md transition-all cursor-pointer flex items-center justify-center gap-2"
                >
                  <Briefcase className="w-4 h-4" />
                  <span>Explore Career</span>
                </button>

                <button
                  onClick={() => handleSelectAsTarget(topMatch.career.id)}
                  disabled={isSavingTarget}
                  className="w-full sm:w-auto px-6 py-3 bg-slate-900 hover:bg-slate-800 text-white font-bold text-xs rounded-xl transition-all cursor-pointer flex items-center justify-center gap-2 disabled:opacity-50"
                >
                  <Target className="w-4 h-4 text-blue-400" />
                  <span>Choose as Target</span>
                  <ArrowRight className="w-3.5 h-3.5 text-slate-400" />
                </button>
              </div>

            </div>
          </div>
        )}

        {/* ------------------------------------------------------------- */}
        {/* FEATURED ALTERNATIVE PATHWAYS (Ranks #2 - #5)                  */}
        {/* ------------------------------------------------------------- */}
        {featuredMatches.length > 0 && (
          <div className="space-y-4 pt-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-lg font-extrabold text-slate-900 tracking-tight">
                  Strong Alternative Pathways
                </h3>
                <p className="text-xs text-slate-500">
                  Top alternative roles aligned with your skill evidence and career direction.
                </p>
              </div>
              <span className="text-xs font-bold text-blue-700 bg-blue-50 px-2.5 py-1 rounded-full border border-blue-200">
                Top 5 Highlighted
              </span>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {featuredMatches.map((match, idx) => {
                const rankNum = idx + 2;
                const score = match.fitScore ?? match.matchScore ?? 0;
                const isExpanded = expandedWhyIds.has(match.career.id);

                return (
                  <div
                    key={match.career.id}
                    className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs hover:border-slate-300 hover:shadow-sm transition-all space-y-4 flex flex-col justify-between"
                  >
                    <div className="space-y-3">
                      {/* Top Header */}
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <div className="flex items-center gap-1.5">
                            <span className="text-[10px] font-extrabold text-slate-700 bg-slate-100 px-2 py-0.5 rounded-md">
                              Rank #{rankNum}
                            </span>
                            <span className="text-[10px] font-bold text-slate-600 bg-slate-50 px-2 py-0.5 rounded-md border border-slate-200">
                              {match.career.category}
                            </span>
                            <span className={`text-[10px] font-bold px-2 py-0.5 rounded-md border ${getFitLabelBadgeClass(match.fitLabel || 'GOOD FIT')}`}>
                              {match.fitLabel || 'FIT'}
                            </span>
                          </div>
                          <h4 className="text-base font-extrabold text-slate-950 mt-1.5">
                            {match.career.title}
                          </h4>
                        </div>

                        {/* Score & Bookmark */}
                        <div className="flex items-center gap-2">
                          <div className="px-2.5 py-1 bg-slate-900 text-white rounded-lg text-center">
                            <span className="text-xs font-black text-blue-400">{score}</span>
                            <span className="text-[9px] text-slate-400 block font-semibold leading-none">Fit</span>
                          </div>
                          <button
                            onClick={() => toggleSaveCareer(match.career.id)}
                            className="p-1.5 text-slate-400 hover:text-slate-600 cursor-pointer"
                            title={savedCareerIds.has(match.career.id) ? 'Remove from Saved' : 'Save Career'}
                          >
                            <Bookmark className={`w-4 h-4 ${savedCareerIds.has(match.career.id) ? 'fill-rose-500 text-rose-500' : ''}`} />
                          </button>
                        </div>
                      </div>

                      {/* Evidence-backed Reason */}
                      <p className="text-xs text-slate-600 leading-snug">
                        {match.fitReason}
                      </p>

                      {/* Evidence & Confidence summary */}
                      <div className="grid grid-cols-2 gap-2 text-xs p-2.5 bg-slate-50 rounded-xl border border-slate-200/80">
                        <div>
                          <span className="text-[10px] text-slate-400 uppercase font-bold block">Requirements Assessed</span>
                          <span className="font-extrabold text-slate-800">
                            {match.assessedSkillsCount !== undefined && match.totalRequiredSkillsCount !== undefined
                              ? `${match.assessedSkillsCount}/${match.totalRequiredSkillsCount}`
                              : `${Math.round(match.skillCoverage ?? 0)}%`}
                          </span>
                        </div>
                        <div>
                          <span className="text-[10px] text-slate-400 uppercase font-bold block">Confidence</span>
                          <span className="font-extrabold text-slate-800">
                            {match.confidence || match.confidenceLevel || 'MEDIUM'}
                          </span>
                        </div>
                      </div>

                      {/* Strengths & Gaps */}
                      <div className="space-y-1 pt-1 text-xs">
                        {(match.strengths || []).length > 0 ? (
                          <div className="flex items-center gap-1.5 text-slate-700">
                            <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
                            <span className="truncate"><strong className="text-emerald-800 font-semibold">Strengths ({match.strengths.length}):</strong> {match.strengths.slice(0, 2).join(', ')}{match.strengths.length > 2 ? '…' : ''}</span>
                          </div>
                        ) : (match.assessedSkillsCount ?? 0) > 0 ? (
                          <div className="text-slate-500 text-[11px] italic">
                            No strong skill matches yet (assessed skills below target level).
                          </div>
                        ) : (
                          <div className="text-slate-400 text-[11px] italic">
                            No skills assessed yet for this role.
                          </div>
                        )}

                        {(match.gaps || []).length > 0 && (
                          <div className="flex items-center gap-1.5 text-slate-700">
                            <AlertCircle className="w-3.5 h-3.5 text-amber-600 shrink-0" />
                            <span className="truncate"><strong className="text-amber-800 font-semibold">Key Gap:</strong> {match.gaps[0]}</span>
                          </div>
                        )}
                      </div>

                      {/* Expandable Dimension Breakdown */}
                      {match.dimensionScores && (
                        <div>
                          <button
                            onClick={() => toggleExpandedWhy(match.career.id)}
                            className="text-[11px] font-bold text-blue-600 hover:text-blue-800 flex items-center gap-1 cursor-pointer pt-1"
                          >
                            <span>{isExpanded ? 'Hide Dimension Breakdown' : 'View Dimension Breakdown'}</span>
                            {isExpanded ? <ChevronUp className="w-3 h-3" /> : <ChevronDown className="w-3 h-3" />}
                          </button>

                          {isExpanded && (
                            <div className="mt-2 p-3 bg-slate-50 rounded-xl border border-slate-200 space-y-2 text-[11px]">
                              {Object.entries(match.dimensionScores).map(([dim, val]) => (
                                <div key={dim} className="space-y-0.5">
                                  <div className="flex justify-between text-slate-800">
                                    <span className="font-semibold">{dim}</span>
                                    <span className="font-bold text-blue-700">{Math.round(Number(val))}/100</span>
                                  </div>
                                  {match.dimensionExplanations?.[dim] && (
                                    <p className="text-[10px] text-slate-500 leading-tight">
                                      {match.dimensionExplanations[dim]}
                                    </p>
                                  )}
                                </div>
                              ))}
                            </div>
                          )}
                        </div>
                      )}
                    </div>

                    {/* Actions */}
                    <div className="pt-3 flex items-center gap-2 border-t border-slate-100">
                      <button
                        onClick={() => triggerCareerAiExplanation(match.career.id, match.career.title)}
                        className="px-2.5 py-2 bg-indigo-50 hover:bg-indigo-100 text-indigo-700 rounded-xl transition cursor-pointer flex items-center justify-center gap-1 text-xs font-bold"
                        title="Explain match fit with AI"
                      >
                        <Sparkles className="w-3.5 h-3.5" />
                        <span className="hidden sm:inline">AI Explain</span>
                      </button>
                      <button
                        onClick={() => setExploredMatch(match)}
                        className="flex-1 px-3 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl transition-colors cursor-pointer text-center"
                      >
                        Explore
                      </button>
                      <button
                        onClick={() => handleSelectAsTarget(match.career.id)}
                        className="flex-1 px-3 py-2 bg-slate-900 hover:bg-slate-800 text-white font-bold text-xs rounded-xl transition-colors cursor-pointer text-center"
                      >
                        Choose Target
                      </button>
                    </div>

                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* ------------------------------------------------------------- */}
        {/* ADDITIONAL EXPLORATORY PATHWAYS (Ranks #6 - #12)              */}
        {/* ------------------------------------------------------------- */}
        {additionalMatches.length > 0 && (
          <div className="space-y-4 pt-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-base font-extrabold text-slate-900 tracking-tight">
                  Additional Exploratory Pathways
                </h3>
                <p className="text-xs text-slate-500">
                  {additionalMatches.length} further roles evaluated across the active career catalogue.
                </p>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3.5">
              {additionalMatches.map((match, idx) => {
                const rankNum = idx + 6;
                const score = match.fitScore ?? match.matchScore ?? 0;
                const isExpanded = expandedWhyIds.has(match.career.id);

                return (
                  <div
                    key={match.career.id}
                    className="bg-white rounded-xl p-4 border border-slate-200 shadow-2xs hover:border-slate-300 transition-all flex flex-col justify-between space-y-3"
                  >
                    <div className="space-y-2">
                      <div className="flex items-start justify-between gap-1">
                        <div>
                          <div className="flex items-center gap-1">
                            <span className="text-[9px] font-extrabold text-slate-500 bg-slate-100 px-1.5 py-0.5 rounded">
                              #{rankNum}
                            </span>
                            <span className={`text-[9px] font-bold px-1.5 py-0.5 rounded border ${getFitLabelBadgeClass(match.fitLabel || 'FIT')}`}>
                              {match.fitLabel || 'FIT'}
                            </span>
                          </div>
                          <h4 className="text-sm font-bold text-slate-900 mt-1">
                            {match.career.title}
                          </h4>
                          <span className="text-[10px] text-slate-500 block">
                            {match.career.category}
                          </span>
                        </div>

                        <div className="px-2 py-0.5 bg-slate-900 text-white rounded text-center shrink-0">
                          <span className="text-xs font-black text-blue-400">{score}</span>
                        </div>
                      </div>

                      <p className="text-[11px] text-slate-600 line-clamp-2 leading-relaxed">
                        {match.fitReason}
                      </p>

                      <div className="text-[10px] text-slate-500 flex items-center justify-between pt-1 border-t border-slate-100">
                        <span>Evidence: {match.assessedSkillsCount !== undefined && match.totalRequiredSkillsCount !== undefined ? `${match.assessedSkillsCount}/${match.totalRequiredSkillsCount} assessed` : `${Math.round(match.skillCoverage ?? 0)}%`}</span>
                        <span>Confidence: {match.confidence || 'MEDIUM'}</span>
                      </div>

                      {/* Expandable Dimensions */}
                      {match.dimensionScores && (
                        <div>
                          <button
                            onClick={() => toggleExpandedWhy(match.career.id)}
                            className="text-[10px] font-bold text-blue-600 hover:text-blue-800 flex items-center gap-0.5 cursor-pointer"
                          >
                            <span>{isExpanded ? 'Hide' : 'Why this fits'}</span>
                            {isExpanded ? <ChevronUp className="w-3 h-3" /> : <ChevronDown className="w-3 h-3" />}
                          </button>

                          {isExpanded && (
                            <div className="mt-1.5 p-2 bg-slate-50 rounded-lg border border-slate-200 space-y-1 text-[10px]">
                              {Object.entries(match.dimensionScores).map(([dim, val]) => (
                                <div key={dim} className="flex justify-between text-slate-700">
                                  <span>{dim}</span>
                                  <span className="font-bold text-blue-700">{Math.round(Number(val))}/100</span>
                                </div>
                              ))}
                            </div>
                          )}
                        </div>
                      )}
                    </div>

                    <div className="pt-2 flex items-center gap-1.5 border-t border-slate-100">
                      <button
                        onClick={() => setExploredMatch(match)}
                        className="flex-1 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-[11px] rounded-lg transition-colors cursor-pointer text-center"
                      >
                        Explore
                      </button>
                      <button
                        onClick={() => handleSelectAsTarget(match.career.id)}
                        className="flex-1 py-1.5 bg-slate-900 hover:bg-slate-800 text-white font-bold text-[11px] rounded-lg transition-colors cursor-pointer text-center"
                      >
                        Select
                      </button>
                    </div>

                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* ------------------------------------------------------------- */}
        {/* EXCLUDED CAREERS (Collapsible Accordion)                       */}
        {/* ------------------------------------------------------------- */}
        {excludedList.length > 0 && (
          <div className="pt-4">
            <div className="bg-slate-100/80 rounded-2xl border border-slate-200 p-4">
              <button
                onClick={() => setShowExcludedSection(prev => !prev)}
                className="w-full flex items-center justify-between text-left cursor-pointer"
              >
                <div className="flex items-center gap-2">
                  <span className="text-xs font-bold text-slate-700">
                    Excluded from your recommendations ({excludedList.length})
                  </span>
                  <span className="text-[10px] font-semibold text-slate-500 bg-white px-2 py-0.5 rounded-md border border-slate-200">
                    Direction: Not For Me
                  </span>
                </div>
                {showExcludedSection ? <ChevronUp className="w-4 h-4 text-slate-500" /> : <ChevronDown className="w-4 h-4 text-slate-500" />}
              </button>

              {showExcludedSection && (
                <div className="mt-4 space-y-2 pt-3 border-t border-slate-200">
                  <p className="text-[11px] text-slate-500 mb-2">
                    These careers were excluded from your active recommendations because you marked them as &quot;Not For Me&quot; during Career Direction Discovery. You can explore them at any time:
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    {excludedList.map(item => (
                      <div key={item.career.id} className="p-3 bg-white rounded-xl border border-slate-200 flex items-center justify-between gap-2">
                        <div>
                          <span className="text-xs font-bold text-slate-800 block">{item.career.title}</span>
                          <span className="text-[10px] text-slate-500">{item.career.category}</span>
                        </div>
                        <button
                          onClick={() => setExploredMatch(item)}
                          className="px-2.5 py-1 text-[11px] font-bold text-blue-600 hover:bg-blue-50 rounded-lg cursor-pointer transition-colors"
                        >
                          Explore
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </div>
        )}

      </div>

      {/* --------------------------------------------------------------- */}
      {/* EXPLORE CAREER MODAL DIALOG                                     */}
      {/* --------------------------------------------------------------- */}
      {exploredMatch && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-2xl w-full max-h-[90vh] overflow-y-auto p-6 sm:p-8 space-y-6 shadow-2xl border border-slate-200 text-left">
            
            {/* Modal Header */}
            <div className="flex items-start justify-between gap-4 pb-4 border-b border-slate-100">
              <div>
                <div className="flex items-center gap-2">
                  <span className="text-xs font-bold text-slate-600 bg-slate-100 px-2.5 py-0.5 rounded-lg">
                    {exploredMatch.career.category}
                  </span>
                  <span className={`text-xs font-bold px-2.5 py-0.5 rounded-lg border ${getFitLabelBadgeClass(exploredMatch.fitLabel || 'GOOD FIT')}`}>
                    {exploredMatch.fitLabel || 'FIT'} ({exploredMatch.fitScore ?? exploredMatch.matchScore} / 100)
                  </span>
                </div>
                <h3 className="text-2xl font-black text-slate-950 mt-1">
                  {exploredMatch.career.title}
                </h3>
              </div>

              <div className="flex items-center gap-2">
                <button
                  onClick={() => triggerCareerAiExplanation(exploredMatch.career.id, exploredMatch.career.title)}
                  className="px-3 py-1.5 bg-gradient-to-r from-indigo-600 to-cyan-600 hover:from-indigo-500 hover:to-cyan-500 text-white font-bold text-xs rounded-xl shadow-xs transition cursor-pointer flex items-center gap-1.5"
                  title="Explain match fit with AI"
                >
                  <Sparkles className="w-3.5 h-3.5 text-cyan-200" />
                  <span>AI Explain</span>
                </button>
                <button
                  onClick={() => setExploredMatch(null)}
                  className="p-2 text-slate-400 hover:text-slate-700 rounded-xl hover:bg-slate-100 transition-colors cursor-pointer"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>

            {/* Description */}
            <div className="space-y-1">
              <h4 className="text-xs font-bold text-slate-400 uppercase tracking-wider">Role Overview</h4>
              <p className="text-xs sm:text-sm text-slate-700 leading-relaxed">
                {exploredMatch.career.description}
              </p>
            </div>

            {/* Typical Roles */}
            {exploredMatch.career.typicalRoles && exploredMatch.career.typicalRoles.length > 0 && (
              <div className="space-y-2">
                <h4 className="text-xs font-bold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
                  <Briefcase className="w-3.5 h-3.5 text-blue-600" />
                  <span>Typical Job Titles in Industry</span>
                </h4>
                <div className="flex flex-wrap gap-2">
                  {exploredMatch.career.typicalRoles.map((role, rIdx) => (
                    <span key={rIdx} className="text-xs font-semibold bg-slate-100 text-slate-800 px-3 py-1 rounded-xl">
                      {role}
                    </span>
                  ))}
                </div>
              </div>
            )}

            {/* Labor Market Snapshot (Phase 10 Career Market Intelligence) */}
            <MarketSnapshot
              careerId={exploredMatch.career.id}
              careerTitle={exploredMatch.career.title}
            />

            {/* Required Skills Table (Fix 3: Real skill names, levels, essential/recommended badges) */}
            {exploredMatch.career.requiredSkills && exploredMatch.career.requiredSkills.length > 0 ? (

              <div className="space-y-2">
                <h4 className="text-xs font-bold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
                  <Layers className="w-3.5 h-3.5 text-blue-600" />
                  <span>Required Skills & Levels</span>
                </h4>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-xs">
                  {exploredMatch.career.requiredSkills.map((req, reqIdx) => {
                    const skillName = req.skillName || req.skill?.name;
                    return (
                      <div key={reqIdx} className="p-3 bg-slate-50 rounded-xl border border-slate-200/80 flex items-center justify-between gap-2">
                        <div>
                          {skillName ? (
                            <span className="font-semibold text-slate-900 block">{skillName}</span>
                          ) : (
                            <span className="font-medium text-slate-400 italic block">Skill requirement unavailable</span>
                          )}
                          {req.category && (
                            <span className="text-[10px] text-slate-500">{req.category}</span>
                          )}
                        </div>
                        <div className="flex items-center gap-1.5 shrink-0">
                          <span className={`text-[10px] font-bold px-1.5 py-0.5 rounded-md border ${
                            req.isEssential 
                              ? 'text-amber-800 bg-amber-50 border-amber-200' 
                              : 'text-slate-600 bg-slate-100 border-slate-200'
                          }`}>
                            {req.isEssential ? 'Essential' : 'Recommended'}
                          </span>
                          <span className="font-extrabold text-blue-700 bg-blue-50 px-2 py-0.5 rounded-md border border-blue-200">
                            Level {req.requiredLevel}/5
                          </span>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            ) : (
              <div className="p-3 bg-slate-50 rounded-xl border border-slate-200 text-xs text-slate-500 italic">
                No specific skill requirements listed for this role.
              </div>
            )}

            {/* Recommended Foundations (Fix 4: Authentically derived from career prerequisites) */}
            <div className="space-y-2">
              <h4 className="text-xs font-bold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
                <GraduationCap className="w-3.5 h-3.5 text-blue-600" />
                <span>Recommended Foundations</span>
              </h4>
              {exploredMatch.career.recommendedPrerequisites && exploredMatch.career.recommendedPrerequisites.length > 0 ? (
                <ul className="space-y-1.5 text-xs text-slate-700 bg-slate-50/70 p-3.5 rounded-xl border border-slate-200/80">
                  {exploredMatch.career.recommendedPrerequisites.map((p, pIdx) => (
                    <li key={pIdx} className="flex items-start gap-2">
                      <span className="w-1.5 h-1.5 rounded-full bg-blue-600 mt-1.5 shrink-0" />
                      <span className="font-medium text-slate-800">{p}</span>
                    </li>
                  ))}
                </ul>
              ) : (
                <div className="p-3 bg-slate-50 rounded-xl border border-slate-200 text-xs text-slate-500 italic">
                  No specific foundational prerequisites defined for this role.
                </div>
              )}
            </div>

            {/* Modal Actions */}
            <div className="pt-4 flex flex-col sm:flex-row items-center justify-end gap-3 border-t border-slate-100">
              <button
                onClick={() => setExploredMatch(null)}
                className="w-full sm:w-auto px-5 py-2.5 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl transition-colors cursor-pointer"
              >
                Close
              </button>
              <button
                onClick={() => {
                  const cId = exploredMatch.career.id;
                  setExploredMatch(null);
                  handleSelectAsTarget(cId);
                }}
                className="w-full sm:w-auto px-6 py-2.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-md transition-all cursor-pointer flex items-center justify-center gap-2"
              >
                <Target className="w-4 h-4" />
                <span>Choose as Target Career</span>
              </button>
            </div>

          </div>
        </div>
      )}

      {/* Recommendation History Modal */}
      <RecommendationHistoryModal 
        isOpen={showHistoryModal} 
        onClose={() => setShowHistoryModal(false)} 
      />

      {/* AI Grounded Career Explanation Modal */}
      <AiExplanationModal
        isOpen={aiModalOpen}
        onClose={() => setAiModalOpen(false)}
        isLoading={aiLoading}
        data={aiData}
        error={aiError}
        onRetry={() => triggerCareerAiExplanation(aiCareerTarget?.id, aiCareerTarget?.title)}
        contextTitle={aiCareerTarget?.title ? `AI Analysis: ${aiCareerTarget.title}` : 'Career Match Explanation'}
        contextSubtitle="Deterministic match weights explained using Gemini intelligence"
      />

    </div>
  );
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
