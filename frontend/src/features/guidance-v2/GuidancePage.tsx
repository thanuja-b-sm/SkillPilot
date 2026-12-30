import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useApp } from '../../context/AppContext';
import { guidanceV2Api } from './api';
import type { GuidanceEvaluationDto, GuidanceSortBy } from './types';
import { formatScore, partitionScatterPoints, READINESS_BAND_META, sortGuidanceResults } from './helpers';
import {
  AlertCircle,
  CheckCircle2,
  History,
  Info,
  Loader2,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  X,
} from 'lucide-react';

export const GuidancePage: React.FC = () => {
  const { userRole, navigateTo, showToast } = useApp();

  const [items, setItems] = useState<GuidanceEvaluationDto[]>([]);
  const [sortBy, setSortBy] = useState<GuidanceSortBy>('suitability');
  const [loading, setLoading] = useState(true);
  const [evaluating, setEvaluating] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [selectedCareerId, setSelectedCareerId] = useState<string | null>(null);
  const [history, setHistory] = useState<GuidanceEvaluationDto[]>([]);
  const [loadingHistory, setLoadingHistory] = useState(false);

  const loadCurrent = useCallback(async () => {
    if (userRole === 'guest') {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const list = await guidanceV2Api.listCareers(sortBy);
      setItems(list);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load career guidance.');
    } finally {
      setLoading(false);
    }
  }, [userRole, sortBy]);

  useEffect(() => {
    loadCurrent();
  }, [loadCurrent]);

  const handleEvaluate = async () => {
    setEvaluating(true);
    setError(null);
    try {
      const list = await guidanceV2Api.evaluate(sortBy);
      setItems(list);
      showToast('Updated independent Suitability & Readiness evaluations.', 'success');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to run guidance evaluation.');
    } finally {
      setEvaluating(false);
    }
  };

  const openDetail = async (careerId: string) => {
    setSelectedCareerId(careerId);
    setLoadingHistory(true);
    try {
      const h = await guidanceV2Api.getHistory(careerId);
      setHistory(h);
    } catch {
      setHistory([]);
    } finally {
      setLoadingHistory(false);
    }
  };

  const sortedItems = useMemo(() => sortGuidanceResults(items, sortBy), [items, sortBy]);
  const { plottable, excluded } = useMemo(() => partitionScatterPoints(sortedItems), [sortedItems]);
  const selected = useMemo(
    () => sortedItems.find(i => i.careerId === selectedCareerId) ?? null,
    [sortedItems, selectedCareerId]
  );

  if (userRole === 'guest') {
    return (
      <div className="max-w-2xl mx-auto py-14 px-4 text-center space-y-4">
        <Sparkles className="w-10 h-10 text-blue-600 mx-auto" />
        <h1 className="text-2xl font-bold text-slate-900">Career Suitability &amp; Readiness</h1>
        <p className="text-sm text-slate-600">
          Sign in to compare careers across two independent dimensions: exploratory suitability and demonstrated skill readiness.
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

  return (
    <div className="max-w-6xl mx-auto space-y-6 pb-12" data-testid="guidance-v2-page">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Career Suitability &amp; Readiness</h1>
          <p className="text-xs text-slate-600 mt-1">
            Suitability and Readiness answer different questions and are <strong>never combined</strong> into one score.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => navigateTo('assessment-v2')}
            className="px-3 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer"
          >
            Discovery Check
          </button>
          <button
            type="button"
            onClick={() => navigateTo('evidence')}
            className="px-3 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer"
          >
            Skill Evidence
          </button>
          <button
            type="button"
            disabled={evaluating}
            onClick={handleEvaluate}
            data-testid="evaluate-guidance-btn"
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:bg-slate-300 text-white text-xs font-semibold cursor-pointer"
          >
            {evaluating ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <RefreshCw className="w-3.5 h-3.5" />}
            Run Evaluation
          </button>
        </div>
      </div>

      {/* Exploratory Disclaimer */}
      <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-amber-900 text-xs flex items-start gap-2.5">
        <Info className="w-4 h-4 mt-0.5 shrink-0 text-amber-600" />
        <p>
          <strong>Independent Exploratory Guidance:</strong> Suitability reflects exploratory interest, work-value, and field-of-study alignment (not ability or a guarantee of success). Readiness measures demonstrated skill fulfillment against career requirements. Missing evidence is never treated as zero.
        </p>
      </div>

      {error && (
        <div role="alert" className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm flex items-start gap-2">
          <AlertCircle className="w-4 h-4 mt-0.5 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {loading ? (
        <div className="py-20 flex justify-center">
          <Loader2 className="w-6 h-6 animate-spin text-blue-600" />
        </div>
      ) : sortedItems.length === 0 ? (
        <div className="bg-white border border-slate-200 rounded-2xl p-10 text-center space-y-3">
          <ShieldCheck className="w-10 h-10 text-slate-300 mx-auto" />
          <p className="text-sm font-semibold text-slate-800">No guidance evaluations yet</p>
          <p className="text-xs text-slate-500">
            Click <strong>Run Evaluation</strong> to evaluate active careers using your Phase 3 discovery profile and skill evidence.
          </p>
        </div>
      ) : (
        <>
          {/* 2x2 Quadrant Scatter Plot (NULL scores excluded, NEVER plotted as 0) */}
          <div className="bg-white border border-slate-200 rounded-2xl p-5 shadow-xs space-y-3" data-testid="guidance-scatter-plot">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="text-sm font-bold text-slate-900">Suitability vs. Overall Requirement Fulfillment (2×2 View)</h2>
                <p className="text-[11px] text-slate-500">
                  X-axis: Exploratory Suitability · Y-axis: Overall Requirement Fulfillment.
                  {excluded.length > 0 && ` ${excluded.length} career(s) omitted from plot because one or both scores are unavailable.`}
                </p>
              </div>
            </div>

            {plottable.length === 0 ? (
              <div className="p-6 rounded-xl bg-slate-50 border border-slate-100 text-center text-xs text-slate-500">
                No careers currently have both a Suitability score and an Overall Requirement Fulfillment score to plot. Add your major or complete Level 1 discovery, then re-evaluate.
              </div>
            ) : (
              <div className="w-full overflow-x-auto">
                <svg viewBox="0 0 600 320" className="w-full max-w-3xl mx-auto h-auto" role="img" aria-label="2x2 Suitability versus Overall Requirement Fulfillment scatter plot">
                  {/* Plot area */}
                  <rect x="60" y="20" width="510" height="250" fill="#f8fafc" stroke="#cbd5e1" strokeWidth="1" />
                  {/* Quadrant dividers at 50/50 */}
                  <line x1="315" y1="20" x2="315" y2="270" stroke="#94a3b8" strokeDasharray="4 4" />
                  <line x1="60" y1="145" x2="570" y2="145" stroke="#94a3b8" strokeDasharray="4 4" />
                  {/* Quadrant labels */}
                  <text x="72" y="38" fontSize="10" fill="#64748b">Lower Suitability / Higher Fulfillment</text>
                  <text x="325" y="38" fontSize="10" fill="#0f766e" fontWeight="600">Higher Suitability / Higher Fulfillment</text>
                  <text x="72" y="260" fontSize="10" fill="#64748b">Lower Suitability / Developing</text>
                  <text x="325" y="260" fontSize="10" fill="#1d4ed8">Higher Suitability / Developing</text>
                  {/* Axis titles */}
                  <text x="315" y="302" textAnchor="middle" fontSize="11" fontWeight="600" fill="#334155">
                    Exploratory Suitability (0–100)
                  </text>
                  <text x="18" y="145" textAnchor="middle" fontSize="11" fontWeight="600" fill="#334155" transform="rotate(-90 18 145)">
                    Overall Requirement Fulfillment (0–100)
                  </text>
                  {/* Points */}
                  {plottable.map(item => {
                    const sx = 60 + ((item.suitability.score ?? 0) / 100) * 510;
                    const sy = 270 - ((item.readiness.conservativeFulfillmentScore ?? 0) / 100) * 250;
                    return (
                      <g key={item.careerId} className="cursor-pointer" onClick={() => openDetail(item.careerId)}>
                        <circle cx={sx} cy={sy} r="7" fill="#2563eb" fillOpacity="0.85" stroke="#ffffff" strokeWidth="1.5" />
                        <title>{`${item.careerTitle}: Suitability ${item.suitability.score}, Fulfillment ${item.readiness.conservativeFulfillmentScore}`}</title>
                      </g>
                    );
                  })}
                </svg>
              </div>
            )}
          </div>

          {/* Sort Controls & Comparison Table */}
          <div className="bg-white border border-slate-200 rounded-2xl shadow-xs overflow-hidden">
            <div className="p-4 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-sm font-bold text-slate-900">Career Comparison ({sortedItems.length})</h2>
              <label className="inline-flex items-center gap-2 text-xs text-slate-600">
                <span className="font-semibold">Sort by:</span>
                <select
                  value={sortBy}
                  onChange={e => setSortBy(e.target.value as GuidanceSortBy)}
                  data-testid="guidance-sort-select"
                  className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-800"
                >
                  <option value="suitability">Suitability (NULL last)</option>
                  <option value="readiness">Readiness on Assessed Skills (NULL last)</option>
                  <option value="fulfillment">Overall Requirement Fulfillment (NULL last)</option>
                  <option value="title">Career Title (A–Z)</option>
                </select>
              </label>
            </div>

            <div className="overflow-x-auto">
              <table className="w-full text-xs text-left" data-testid="guidance-comparison-table">
                <thead className="bg-slate-50 text-slate-600 uppercase text-[10px] tracking-wider">
                  <tr>
                    <th className="px-4 py-3 font-bold">Career</th>
                    <th className="px-4 py-3 font-bold text-blue-700">Suitability</th>
                    <th className="px-4 py-3 font-bold text-blue-700">Confidence</th>
                    <th className="px-4 py-3 font-bold text-emerald-700">Readiness on Assessed Skills</th>
                    <th className="px-4 py-3 font-bold text-emerald-700">Overall Requirement Fulfillment</th>
                    <th className="px-4 py-3 font-bold">Band</th>
                    <th className="px-4 py-3 font-bold">Coverage</th>
                    <th className="px-4 py-3 font-bold text-right">Details</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {sortedItems.map(item => {
                    const bandMeta = READINESS_BAND_META[item.readiness.band];
                    return (
                      <tr key={item.careerId} className="hover:bg-slate-50/70" data-testid={`guidance-row-${item.careerId}`}>
                        <td className="px-4 py-3">
                          <p className="font-semibold text-slate-900">{item.careerTitle}</p>
                          <p className="text-[11px] text-slate-500">{item.category}</p>
                        </td>
                        <td className="px-4 py-3 font-bold text-slate-900">
                          {formatScore(item.suitability.score, 'Unavailable')}
                        </td>
                        <td className="px-4 py-3 text-slate-600">{item.suitability.confidence}</td>
                        <td className="px-4 py-3 font-bold text-slate-900">
                          {formatScore(item.readiness.readinessScore, 'Unassessed')}
                        </td>
                        <td className="px-4 py-3 font-semibold text-slate-800">
                          {formatScore(item.readiness.conservativeFulfillmentScore, 'Unavailable')}
                        </td>
                        <td className="px-4 py-3">
                          <span className={`px-2 py-0.5 rounded-full border text-[10px] font-semibold ${bandMeta.badgeClass}`}>
                            {bandMeta.label}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-slate-600">
                          {item.readiness.skillCoveragePct === null ? 'N/A' : `${Math.round(item.readiness.skillCoveragePct)}%`}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <button
                            type="button"
                            onClick={() => openDetail(item.careerId)}
                            className="px-3 py-1 rounded-lg border border-slate-200 hover:bg-slate-100 text-[11px] font-semibold text-slate-700 cursor-pointer"
                          >
                            Inspect
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}

      {/* Detail Modal */}
      {selected && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4" role="dialog" aria-modal="true" data-testid="guidance-detail-modal">
          <div className="bg-white rounded-2xl shadow-xl border border-slate-200 max-w-3xl w-full max-h-[88vh] overflow-y-auto p-6 space-y-5">
            <div className="flex items-start justify-between gap-3">
              <div>
                <h2 className="text-lg font-bold text-slate-900">{selected.careerTitle}</h2>
                <p className="text-xs text-slate-500">
                  Config {selected.configVersion} · Alias Dict {selected.careerReferenceVersions.academicAliasVersion}
                </p>
              </div>
              <button type="button" onClick={() => setSelectedCareerId(null)} className="text-slate-400 hover:text-slate-600 cursor-pointer" aria-label="Close">
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="grid sm:grid-cols-2 gap-4">
              {/* Suitability Card */}
              <div className="p-4 rounded-xl bg-blue-50/50 border border-blue-100 space-y-2 text-xs">
                <p className="font-bold text-blue-900">Exploratory Suitability</p>
                <p className="text-2xl font-bold text-slate-900">{formatScore(selected.suitability.score, 'Unavailable')}</p>
                <p className="text-slate-600">
                  Confidence: <strong>{selected.suitability.confidence}</strong> · Coverage: <strong>{Math.round(selected.suitability.coveragePct)}%</strong>
                </p>
                {selected.suitability.elevationWarning && (
                  <p className="text-amber-800 bg-amber-50 border border-amber-200 rounded p-1.5 text-[11px]">
                    Flat-response warning: your top and bottom RIASEC scores are within a narrow range.
                  </p>
                )}
                <p className="text-[11px] text-slate-600">
                  Academic field status: <strong>{selected.suitability.academicAlignment.status}</strong>
                </p>
                {selected.suitability.missingDimensions.length > 0 && (
                  <ul className="list-disc list-inside text-[11px] text-slate-500">
                    {selected.suitability.missingDimensions.map((m, i) => <li key={i}>{m}</li>)}
                  </ul>
                )}
              </div>

              {/* Readiness Card */}
              <div className="p-4 rounded-xl bg-emerald-50/50 border border-emerald-100 space-y-2 text-xs">
                <p className="font-bold text-emerald-900">Career Readiness</p>
                <div className="flex items-baseline gap-4">
                  <div>
                    <p className="text-[10px] uppercase text-slate-500">Readiness on Assessed Skills</p>
                    <p className="text-xl font-bold text-slate-900">{formatScore(selected.readiness.readinessScore, 'Unassessed')}</p>
                  </div>
                  <div>
                    <p className="text-[10px] uppercase text-slate-500">Overall Requirement Fulfillment</p>
                    <p className="text-xl font-bold text-slate-900">{formatScore(selected.readiness.conservativeFulfillmentScore, 'Unavailable')}</p>
                  </div>
                </div>
                <p className="text-slate-600">
                  Essential met: <strong>{selected.readiness.essentialMetCount}/{selected.readiness.essentialTotalCount}</strong> · Met total: <strong>{selected.readiness.metSkillsCount}/{selected.readiness.totalRequiredSkillsCount}</strong>
                </p>
                <p className="text-[11px] text-slate-600">
                  Verified proficiency evidence: <strong>{selected.readiness.verificationSummary.anyVerifiedScoredAssessedCount}</strong> ·
                  Verified artifact attached (proficiency unverified): <strong>{selected.readiness.verificationSummary.anyVerifiedArtifactAssessedCount}</strong>
                </p>
              </div>
            </div>

            {/* Met & Gap Skills */}
            {selected.readiness.metSkills.length > 0 && (
              <div className="space-y-2">
                <h3 className="text-xs font-bold text-slate-700 uppercase">Met Skills</h3>
                <div className="flex flex-wrap gap-2 text-[11px]">
                  {selected.readiness.metSkills.map(s => (
                    <span key={s.skillId} className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-emerald-50 border border-emerald-200 text-emerald-800">
                      <CheckCircle2 className="w-3 h-3" /> {s.skillName} ({s.effectiveProficiency}/{s.requiredLevel})
                    </span>
                  ))}
                </div>
              </div>
            )}

            {selected.readiness.gaps.length > 0 && (
              <div className="space-y-2">
                <h3 className="text-xs font-bold text-slate-700 uppercase">Prioritized Skill Gaps</h3>
                <div className="divide-y divide-slate-100 border border-slate-200 rounded-xl text-xs">
                  {selected.readiness.gaps.map(g => (
                    <div key={g.skillId} className="px-3 py-2 flex flex-wrap items-center justify-between gap-2">
                      <span className="font-semibold text-slate-800">
                        {g.skillName} {g.isEssential && <span className="text-rose-600 text-[10px]">(Essential)</span>}
                      </span>
                      <span className="text-slate-600">
                        {g.status === 'UNASSESSED'
                          ? `Unassessed (requires ${g.requiredLevel})`
                          : `Level ${g.effectiveProficiency} / ${g.requiredLevel} (needs +${g.levelDeficit})`}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {/* Evaluation History */}
            <div className="space-y-2 pt-2 border-t border-slate-100">
              <h3 className="text-xs font-bold text-slate-700 uppercase flex items-center gap-1.5">
                <History className="w-3.5 h-3.5" /> Evaluation History
              </h3>
              {loadingHistory ? (
                <p className="text-xs text-slate-400">Loading history...</p>
              ) : history.length === 0 ? (
                <p className="text-xs text-slate-500">No historical evaluations found.</p>
              ) : (
                <div className="space-y-1.5 text-[11px]">
                  {history.map(h => (
                    <div key={h.evaluationId} className="px-3 py-2 rounded-lg bg-slate-50 border border-slate-100 flex flex-wrap justify-between gap-2">
                      <span className="font-medium text-slate-700">
                        {h.isCurrent ? 'Current' : 'Historical'} · {h.configVersion}
                      </span>
                      <span className="text-slate-600">
                        Suitability: {formatScore(h.suitability.score, 'N/A')} · Readiness: {formatScore(h.readiness.readinessScore, 'N/A')} · Fulfillment: {formatScore(h.readiness.conservativeFulfillmentScore, 'N/A')}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
