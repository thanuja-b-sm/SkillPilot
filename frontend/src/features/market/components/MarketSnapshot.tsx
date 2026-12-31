import React, { useState, useEffect } from 'react';
import {
  TrendingUp,
  DollarSign,
  Briefcase,
  Users,
  Compass,
  AlertCircle,
  Clock,
  ShieldCheck,
  Globe,
  Loader2,
  ExternalLink,
  Sparkles
} from 'lucide-react';
import { marketApi } from '../../../api/market.api';
import { CareerMarketProfile } from '../../../types';
import { aiApi, AiStructuredResponse } from '../../../api/ai.api';
import { AiExplanationModal } from '../../../components/AiExplanationModal';

interface MarketSnapshotProps {
  careerId: string;
  careerTitle: string;
}

export const MarketSnapshot: React.FC<MarketSnapshotProps> = ({ careerId, careerTitle }) => {
  const [selectedGeography, setSelectedGeography] = useState<'LK' | 'US'>('US');
  const [marketProfile, setMarketProfile] = useState<CareerMarketProfile | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // AI Grounded Market Explanation State
  const [aiModalOpen, setAiModalOpen] = useState(false);
  const [aiLoading, setAiLoading] = useState(false);
  const [aiData, setAiData] = useState<AiStructuredResponse | null>(null);
  const [aiError, setAiError] = useState<string | null>(null);

  const triggerMarketAiExplanation = async () => {
    setAiModalOpen(true);
    setAiLoading(true);
    setAiError(null);
    setAiData(null);
    try {
      const res = await aiApi.explainMarket(careerId, selectedGeography);
      setAiData(res);
    } catch (err: any) {
      setAiError(err?.message || 'Failed to generate market explanation');
    } finally {
      setAiLoading(false);
    }
  };

  useEffect(() => {
    let isMounted = true;
    const fetchProfile = async () => {
      try {
        setIsLoading(true);
        setError(null);
        const data = await marketApi.getCareerMarketProfile(careerId, selectedGeography);
        if (isMounted) {
          setMarketProfile(data);
        }
      } catch (err: any) {
        if (isMounted) {
          setError(err?.message || 'Failed to load market intelligence');
        }
      } finally {
        if (isMounted) {
          setIsLoading(false);
        }
      }
    };

    fetchProfile();
    return () => {
      isMounted = false;
    };
  }, [careerId, selectedGeography]);

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 space-y-4 text-left font-sans shadow-lg">
      {/* Header & Geography Switcher */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-800/80">
        <div>
          <div className="flex items-center gap-2">
            <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
            <h4 className="text-xs font-black uppercase tracking-wider text-white flex items-center gap-1.5">
              <TrendingUp className="w-4 h-4 text-emerald-400" />
              Labor Market Snapshot
            </h4>
          </div>
          <p className="text-[11px] text-slate-400 mt-0.5">
            Real observable labor market metrics from verified governmental and statistical sources.
          </p>
        </div>

        {/* Actions & Geography Toggle */}
        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <button
            onClick={triggerMarketAiExplanation}
            className="px-3 py-1.5 bg-gradient-to-r from-indigo-600 to-cyan-600 hover:from-indigo-500 hover:to-cyan-500 text-white text-xs font-bold rounded-xl flex items-center gap-1.5 transition shadow-xs cursor-pointer"
            title="Analyze market trends with AI"
          >
            <Sparkles className="w-3.5 h-3.5 text-cyan-200" />
            <span>AI Market Analysis</span>
          </button>

          <div className="flex items-center gap-1 bg-slate-950 p-1 rounded-xl border border-slate-800">
            <button
              onClick={() => setSelectedGeography('LK')}
              className={`px-3 py-1 rounded-lg text-xs font-bold transition cursor-pointer ${
                selectedGeography === 'LK'
                  ? 'bg-indigo-600 text-white shadow-xs'
                  : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              🇱🇰 Sri Lanka (LK)
            </button>
            <button
              onClick={() => setSelectedGeography('US')}
              className={`px-3 py-1 rounded-lg text-xs font-bold transition cursor-pointer ${
                selectedGeography === 'US'
                  ? 'bg-indigo-600 text-white shadow-xs'
                  : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              🇺🇸 United States (US)
            </button>
          </div>
        </div>
      </div>

      {isLoading ? (
        <div className="py-8 flex items-center justify-center gap-2 text-xs text-slate-400">
          <Loader2 className="w-4 h-4 animate-spin text-indigo-400" />
          <span>Loading market observations for {selectedGeography}...</span>
        </div>
      ) : error ? (
        <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 text-xs text-slate-400 flex items-center gap-2">
          <AlertCircle className="w-4 h-4 text-amber-400 shrink-0" />
          <span>Market data is currently unavailable for this role in {selectedGeography}.</span>
        </div>
      ) : marketProfile ? (
        <div className="space-y-4">
          {(() => {
            const postings = marketProfile.currentJobPostings ?? marketProfile.activeJobPostings;
            const trend = marketProfile.demandLevel ?? marketProfile.demandTrend ?? 'INSUFFICIENT_DATA';
            const projGrowth = marketProfile.projectedGrowthRate ?? marketProfile.projectedEmploymentGrowth;
            const obsGrowth = marketProfile.observedGrowthRate ?? marketProfile.observedEmploymentGrowth;
            const openings = marketProfile.projectedAnnualOpenings;
            const isFixtureOnly = marketProfile.dataClassification === 'DEVELOPMENT_FIXTURE';
            const isUnavailable = marketProfile.availability === false || isFixtureOnly;
            const salaryDisplay = marketProfile.medianSalary != null
              ? (marketProfile.currency === 'LKR'
                  ? `LKR ${marketProfile.medianSalary.toLocaleString()}/mo`
                  : marketProfile.currency === 'USD'
                  ? `$${marketProfile.medianSalary.toLocaleString()}/yr`
                  : `${marketProfile.currency || ''} ${marketProfile.medianSalary.toLocaleString()}`.trim())
              : (marketProfile.salaryFormatted || 'Unavailable');

            const skillsList = marketProfile.topSkills && marketProfile.topSkills.length > 0
              ? marketProfile.topSkills.map((s: any) => typeof s === 'string' ? s : s.skillName)
              : (marketProfile.topMarketSkills || []);

            const sourcesList = marketProfile.sources && marketProfile.sources.length > 0
              ? marketProfile.sources.map((s: any) => typeof s === 'string' ? s : (s.displayName || s.source || 'Unverified source')).join(', ')
              : (marketProfile.primarySource || 'Unavailable');

            const coverageText = marketProfile.coverage || marketProfile.coverageLevel || 'UNAVAILABLE';

            return (
              <>
                {isUnavailable && (
                  <div className="p-3 rounded-xl bg-amber-950/30 border border-amber-800/60 text-xs text-amber-200 flex items-start gap-2">
                    <AlertCircle className="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
                    <div>
                      <span className="font-bold">
                        {isFixtureOnly
                          ? 'Official market data not yet imported (development fixture quarantined).'
                          : selectedGeography === 'LK'
                          ? 'Sri Lanka (DCS) market data is deferred for this phase.'
                          : 'No verified market observations are currently available for this role.'}
                      </span>
                      <p className="text-[11px] text-amber-200/80 mt-0.5">
                        {selectedGeography === 'LK'
                          ? 'U.S. reference data is never substituted for Sri Lankan market statistics.'
                          : 'SkillPilot does not fabricate salaries, openings, demand, or employer lists.'}
                      </p>
                    </div>
                  </div>
                )}

                {!isUnavailable && selectedGeography === 'US' && (
                  <div className="px-3 py-2 rounded-xl bg-blue-950/30 border border-blue-800/50 text-[11px] text-blue-200 flex items-center gap-2">
                    <Globe className="w-3.5 h-3.5 text-blue-400 shrink-0" />
                    <span>U.S. reference market context only — do not extrapolate as Sri Lankan or global figures.</span>
                  </div>
                )}

                {/* Key Metrics Grid */}
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                  {/* 1. Demand Trend / Vacancies */}
                  <div className="bg-slate-950 p-3 rounded-xl border border-slate-800/80 space-y-1">
                    <div className="flex items-center justify-between">
                      <span className="text-[10px] uppercase font-mono font-bold text-slate-400 flex items-center gap-1">
                        <Briefcase className="w-3 h-3 text-indigo-400" /> Vacancies
                      </span>
                      <span className={`text-[9px] font-mono font-semibold px-1 py-0.5 rounded border ${
                        (marketProfile.vacancyProvenance === 'LIVE' || postings != null)
                          ? 'bg-emerald-950/80 text-emerald-300 border-emerald-800/80'
                          : 'bg-slate-900 text-slate-500 border-slate-800'
                      }`}>
                        {marketProfile.vacancyProvenance || (postings != null ? 'LIVE' : 'UNAVAILABLE')}
                      </span>
                    </div>
                    <div className="text-sm font-black text-white">
                      {postings != null ? postings.toLocaleString() : 'Unavailable'}
                    </div>
                    <p className="text-[10px] text-slate-400">
                      {postings != null
                        ? `Trend: ${trend}`
                        : 'No online vacancy index for LK'}
                    </p>
                  </div>

                  {/* 2. Compensation */}
                  <div className="bg-slate-950 p-3 rounded-xl border border-slate-800/80 space-y-1">
                    <div className="flex items-center justify-between">
                      <span className="text-[10px] uppercase font-mono font-bold text-slate-400 flex items-center gap-1">
                        <DollarSign className="w-3 h-3 text-emerald-400" /> Median Salary
                      </span>
                      <span className="text-[9px] font-mono font-semibold px-1 py-0.5 rounded border bg-blue-950/80 text-blue-300 border-blue-800/80">
                        {marketProfile.medianSalaryProvenance || (marketProfile.medianSalary != null ? 'OBSERVED' : 'UNAVAILABLE')}
                      </span>
                    </div>
                    <div className="text-sm font-black text-white font-mono">
                      {salaryDisplay}
                    </div>
                    <p className="text-[10px] text-slate-400">
                      {marketProfile.salaryRangeLow != null && marketProfile.salaryRangeHigh != null
                        ? `P25–P75: ${marketProfile.currency === 'USD' ? '$' : `${marketProfile.currency || ''} `}${marketProfile.salaryRangeLow.toLocaleString()}–${marketProfile.currency === 'USD' ? '$' : ''}${marketProfile.salaryRangeHigh.toLocaleString()}`
                        : marketProfile.currency
                        ? `Observed (${marketProfile.currency})`
                        : 'Salary unobserved'}
                    </p>
                  </div>

                  {/* 3. Employment / Growth */}
                  <div className="bg-slate-950 p-3 rounded-xl border border-slate-800/80 space-y-1">
                    <div className="flex items-center justify-between">
                      <span className="text-[10px] uppercase font-mono font-bold text-slate-400 flex items-center gap-1">
                        <TrendingUp className="w-3 h-3 text-amber-400" /> Projected Growth
                      </span>
                      <span className="text-[9px] font-mono font-semibold px-1 py-0.5 rounded border bg-amber-950/80 text-amber-300 border-amber-800/80">
                        {projGrowth != null ? (marketProfile.projectedGrowthProvenance || 'PROJECTED') : (obsGrowth != null ? 'OBSERVED' : 'UNAVAILABLE')}
                      </span>
                    </div>
                    <div className="text-sm font-black text-white font-mono">
                      {projGrowth != null
                        ? `${projGrowth > 0 ? '+' : ''}${projGrowth}%`
                        : obsGrowth != null
                        ? `${obsGrowth > 0 ? '+' : ''}${obsGrowth}% (obs)`
                        : 'Unavailable'}
                    </div>
                    <p className="text-[10px] text-slate-400">
                      {projGrowth != null || obsGrowth != null
                        ? `${selectedGeography} · ${sourcesList}`
                        : 'No projection data imported'}
                    </p>
                  </div>

                  {/* 4. Annual Openings */}
                  <div className="bg-slate-950 p-3 rounded-xl border border-slate-800/80 space-y-1">
                    <div className="flex items-center justify-between">
                      <span className="text-[10px] uppercase font-mono font-bold text-slate-400 flex items-center gap-1">
                        <Users className="w-3 h-3 text-purple-400" /> Annual Openings
                      </span>
                      <span className={`text-[9px] font-mono font-semibold px-1 py-0.5 rounded border ${
                        openings != null ? 'bg-purple-950/80 text-purple-300 border-purple-800/80' : 'bg-slate-900 text-slate-500 border-slate-800'
                      }`}>
                        {openings != null ? (marketProfile.projectedOpeningsProvenance || 'PROJECTED') : 'UNAVAILABLE'}
                      </span>
                    </div>
                    <div className="text-sm font-black text-white font-mono">
                      {openings != null
                        ? openings.toLocaleString()
                        : 'Unavailable'}
                    </div>
                    <p className="text-[10px] text-slate-400">
                      {openings != null ? 'Avg annual openings (incl. replacements)' : 'No openings data imported'}
                    </p>
                  </div>
                </div>

                {/* Top In-Demand Market Skills */}
                {skillsList.length > 0 && (
                  <div className="space-y-1.5 bg-slate-950 p-3 rounded-xl border border-slate-800/80">
                    <span className="text-[10px] uppercase font-mono font-bold text-slate-400">
                      Frequently Requested Market Skills ({selectedGeography}):
                    </span>
                    <div className="flex flex-wrap gap-1.5">
                      {skillsList.map((sk: string, idx: number) => (
                        <span
                          key={idx}
                          className="text-[11px] font-semibold bg-indigo-950/60 text-indigo-300 border border-indigo-800/60 px-2 py-0.5 rounded-lg"
                        >
                          {sk}
                        </span>
                      ))}
                    </div>
                  </div>
                )}

                {/* Provenance & Attribution Bar */}
                <div className="pt-2 border-t border-slate-800/80 flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-[10px] text-slate-400">
                  <div className="flex items-center gap-2">
                    <ShieldCheck className="w-3.5 h-3.5 text-indigo-400 shrink-0" />
                    <span>
                      Source: <span className="text-slate-300 font-medium">{sourcesList}</span>
                      {' · '}
                      <span className="text-slate-400">{selectedGeography === 'LK' ? 'Sri Lanka context (no live vacancy feed)' : 'Historical US reference observation'}</span>
                    </span>
                  </div>

                  <div className="flex flex-wrap items-center gap-3">
                    <span className="text-slate-400">
                      Classification: <span className="text-indigo-300 font-mono font-medium">{marketProfile.dataClassification || 'HISTORICAL_RECORD'}</span>
                    </span>
                    <span className="text-slate-400">
                      Coverage: <span className="text-slate-200 font-mono">{coverageText}</span>
                    </span>
                    {(marketProfile.lastUpdated || marketProfile.lastRetrievedAt) && (
                      <span className="text-slate-400">
                        Observed: {new Date(marketProfile.lastUpdated || marketProfile.lastRetrievedAt!).toLocaleDateString()}
                      </span>
                    )}
                  </div>
                </div>
              </>
            );
          })()}

          {/* Personal Fit Independence Callout */}
          <div className="p-2.5 bg-slate-950/80 border border-slate-800 rounded-xl text-[10px] text-slate-400 flex items-start gap-2">
            <span className="font-bold text-indigo-400 uppercase tracking-wider shrink-0">Architectural Note:</span>
            <span>
              Market conditions and compensation are observable economic indicators. They operate strictly independently from your Personal Career Fit (Deterministic Algorithm v5.0).
            </span>
          </div>
        </div>
      ) : null}

      {/* AI GROUNDED MARKET EXPLANATION MODAL */}
      <AiExplanationModal
        isOpen={aiModalOpen}
        onClose={() => setAiModalOpen(false)}
        isLoading={aiLoading}
        data={aiData}
        error={aiError}
        onRetry={triggerMarketAiExplanation}
        contextTitle={`Market Trends: ${careerTitle} (${selectedGeography})`}
        contextSubtitle="Verified economic data and employment trends explained by SkillPilot AI"
      />
    </div>
  );
};
