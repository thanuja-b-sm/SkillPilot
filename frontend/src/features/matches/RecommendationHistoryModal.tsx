import React, { useState, useEffect } from 'react';
import { 
  X, 
  History, 
  ArrowUpRight, 
  ArrowDownRight, 
  Minus, 
  Sparkles, 
  CheckCircle2, 
  Loader2, 
  GitCompare, 
  Calendar,
  Layers,
  ArrowRight
} from 'lucide-react';
import { matchesApi } from '../../api';
import { RecommendationRunSummary, RecommendationRunComparison } from '../../types';

interface RecommendationHistoryModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const RecommendationHistoryModal: React.FC<RecommendationHistoryModalProps> = ({
  isOpen,
  onClose
}) => {
  const [runs, setRuns] = useState<RecommendationRunSummary[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [selectedBaseRunId, setSelectedBaseRunId] = useState<string | null>(null);
  const [selectedTargetRunId, setSelectedTargetRunId] = useState<string | null>(null);
  const [comparison, setComparison] = useState<RecommendationRunComparison | null>(null);
  const [isComparing, setIsComparing] = useState(false);

  useEffect(() => {
    if (!isOpen) {
      setComparison(null);
      setSelectedBaseRunId(null);
      setSelectedTargetRunId(null);
      return;
    }

    const fetchHistory = async () => {
      setIsLoading(true);
      setError(null);
      try {
        const data = await matchesApi.getRecommendationHistory(0, 15);
        setRuns(data.content || []);
        // Automatically default base to second run and target to first run if available
        if (data.content && data.content.length >= 2) {
          setSelectedTargetRunId(data.content[0].runId);
          setSelectedBaseRunId(data.content[1].runId);
        } else if (data.content && data.content.length === 1) {
          setSelectedTargetRunId(data.content[0].runId);
        }
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Failed to load recommendation history');
      } finally {
        setIsLoading(false);
      }
    };

    fetchHistory();
  }, [isOpen]);

  const handleCompare = async () => {
    if (!selectedBaseRunId || !selectedTargetRunId || selectedBaseRunId === selectedTargetRunId) {
      return;
    }
    setIsComparing(true);
    try {
      const comp = await matchesApi.compareRecommendationRuns(selectedBaseRunId, selectedTargetRunId);
      setComparison(comp);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Comparison failed');
    } finally {
      setIsComparing(false);
    }
  };

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="relative w-full max-w-4xl max-h-[90vh] bg-white rounded-3xl border border-slate-200 shadow-2xl flex flex-col overflow-hidden text-left">
        
        {/* Header */}
        <div className="p-6 border-b border-slate-100 flex items-center justify-between bg-slate-50/50">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-blue-100 text-blue-700 flex items-center justify-center">
              <History className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-xl font-bold text-slate-900 tracking-tight flex items-center gap-2">
                Recommendation History & Version Trace
              </h2>
              <p className="text-xs text-slate-500">
                Immutable record of recommendation runs, inputs, and algorithmic changes
              </p>
            </div>
          </div>
          <button 
            onClick={onClose}
            className="p-2 text-slate-400 hover:text-slate-600 hover:bg-slate-100 rounded-xl transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Content Body */}
        <div className="flex-1 overflow-y-auto p-6 space-y-6">
          {isLoading ? (
            <div className="py-16 text-center space-y-3">
              <Loader2 className="w-8 h-8 animate-spin text-blue-600 mx-auto" />
              <p className="text-sm font-medium text-slate-500">Loading intelligence history…</p>
            </div>
          ) : error ? (
            <div className="p-4 bg-red-50 text-red-700 border border-red-200 rounded-2xl text-sm">
              {error}
            </div>
          ) : runs.length === 0 ? (
            <div className="py-16 text-center space-y-2">
              <Layers className="w-10 h-10 text-slate-300 mx-auto" />
              <p className="text-base font-semibold text-slate-800">No recommendation history yet</p>
              <p className="text-xs text-slate-500 max-w-sm mx-auto">
                Generate recommendations or refresh your analysis to establish your first historical baseline.
              </p>
            </div>
          ) : (
            <>
              {/* Runs List */}
              <div className="space-y-3">
                <div className="flex items-center justify-between text-xs font-bold text-slate-500 uppercase tracking-wider px-1">
                  <span>Historical Runs ({runs.length})</span>
                  <span>Select for comparison</span>
                </div>

                <div className="space-y-2.5">
                  {runs.map((run) => {
                    const isBase = selectedBaseRunId === run.runId;
                    const isTarget = selectedTargetRunId === run.runId;
                    const isCurrent = run.status === 'CURRENT';

                    return (
                      <div 
                        key={run.runId}
                        className={`p-4 rounded-2xl border transition-all flex flex-col sm:flex-row sm:items-center justify-between gap-3 ${
                          isCurrent 
                            ? 'bg-blue-50/40 border-blue-200/90 shadow-2xs' 
                            : 'bg-white border-slate-200/80 hover:border-slate-300'
                        }`}
                      >
                        <div className="space-y-1.5">
                          <div className="flex flex-wrap items-center gap-2">
                            {isCurrent && (
                              <span className="px-2.5 py-0.5 rounded-full bg-blue-600 text-white text-[11px] font-bold">
                                Current
                              </span>
                            )}
                            <span className="px-2 py-0.5 rounded-md bg-slate-100 text-slate-700 text-[11px] font-semibold border border-slate-200">
                              {run.algorithmVersion}
                            </span>
                            <span className="px-2 py-0.5 rounded-md bg-slate-100 text-slate-600 text-[11px] font-semibold border border-slate-200">
                              Dataset: {run.datasetVersion}
                            </span>
                            <span className="text-xs text-slate-500 flex items-center gap-1">
                              <Calendar className="w-3 h-3 text-slate-400" />
                              {new Date(run.generatedAt).toLocaleString(undefined, {
                                dateStyle: 'medium',
                                timeStyle: 'short'
                              })}
                            </span>
                          </div>

                          <div className="text-sm font-medium text-slate-900 flex items-center gap-2">
                            <span>Top Fit: <strong className="font-bold text-blue-700">{run.topCareerTitle || 'None'}</strong></span>
                            {run.topFitScore != null && (
                              <span className="text-xs text-slate-600 font-semibold bg-slate-100 px-2 py-0.5 rounded-full">
                                {run.topFitScore}% Score
                              </span>
                            )}
                            <span className="text-xs text-slate-400 font-normal">
                              ({run.resultCount} evaluated)
                            </span>
                          </div>

                          {run.changedDimensions && run.changedDimensions.length > 0 && (
                            <div className="text-[11px] text-slate-500 flex items-center gap-1.5">
                              <span className="font-semibold text-slate-700">Inputs updated:</span>
                              {run.changedDimensions.map((d) => (
                                <span key={d} className="bg-slate-100 text-slate-600 px-1.5 py-0.5 rounded text-[10px] font-mono">
                                  {d}
                                </span>
                              ))}
                            </div>
                          )}
                        </div>

                        <div className="flex items-center gap-2 shrink-0 pt-2 sm:pt-0 border-t sm:border-t-0 border-slate-100">
                          <button
                            onClick={() => setSelectedBaseRunId(run.runId)}
                            className={`px-3 py-1.5 text-xs font-semibold rounded-xl border transition-all cursor-pointer ${
                              isBase 
                                ? 'bg-slate-900 text-white border-slate-900 shadow-2xs' 
                                : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                            }`}
                          >
                            {isBase ? 'Base (Earlier)' : 'Set Base'}
                          </button>
                          <button
                            onClick={() => setSelectedTargetRunId(run.runId)}
                            className={`px-3 py-1.5 text-xs font-semibold rounded-xl border transition-all cursor-pointer ${
                              isTarget 
                                ? 'bg-blue-600 text-white border-blue-600 shadow-2xs' 
                                : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                            }`}
                          >
                            {isTarget ? 'Target (Later)' : 'Set Target'}
                          </button>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>

              {/* Comparison Section */}
              {selectedBaseRunId && selectedTargetRunId && selectedBaseRunId !== selectedTargetRunId && (
                <div className="p-5 bg-slate-50 border border-slate-200 rounded-3xl space-y-4">
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div>
                      <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                        <GitCompare className="w-4 h-4 text-blue-600" /> Compare Intelligence Runs
                      </h3>
                      <p className="text-xs text-slate-500">
                        Inspect ranking movements and evidence dimension updates
                      </p>
                    </div>

                    <button
                      onClick={handleCompare}
                      disabled={isComparing}
                      className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl flex items-center gap-1.5 transition-all cursor-pointer disabled:opacity-50"
                    >
                      {isComparing ? (
                        <Loader2 className="w-3.5 h-3.5 animate-spin" />
                      ) : (
                        <ArrowRight className="w-3.5 h-3.5" />
                      )}
                      <span>Compare Selected Runs</span>
                    </button>
                  </div>

                  {comparison && (
                    <div className="space-y-4 pt-3 border-t border-slate-200 animate-in fade-in duration-150">
                      <div className="p-3.5 bg-white border border-slate-200/90 rounded-2xl text-xs space-y-1">
                        <div className="font-bold text-slate-900">Comparison Summary</div>
                        <p className="text-slate-600">{comparison.summary}</p>
                      </div>

                      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
                        <table className="w-full text-xs text-left">
                          <thead className="bg-slate-50 text-slate-500 font-semibold border-b border-slate-200">
                            <tr>
                              <th className="py-2.5 px-3">Career</th>
                              <th className="py-2.5 px-3">Base Rank</th>
                              <th className="py-2.5 px-3">Target Rank</th>
                              <th className="py-2.5 px-3">Score Delta</th>
                              <th className="py-2.5 px-3">Movement</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-slate-100">
                            {comparison.rankingChanges.slice(0, 10).map((change) => {
                              const isPositive = (change.rankDelta || 0) > 0 || (change.scoreDelta || 0) > 0;
                              const isNegative = (change.rankDelta || 0) < 0 || (change.scoreDelta || 0) < 0;

                              return (
                                <tr key={change.careerId} className="hover:bg-slate-50/50">
                                  <td className="py-2.5 px-3 font-semibold text-slate-900">
                                    {change.careerTitle}
                                  </td>
                                  <td className="py-2.5 px-3 text-slate-600">
                                    {change.baseRank ? `#${change.baseRank} (${change.baseFitScore}%)` : '—'}
                                  </td>
                                  <td className="py-2.5 px-3 text-slate-900 font-bold">
                                    {change.targetRank ? `#${change.targetRank} (${change.targetFitScore}%)` : '—'}
                                  </td>
                                  <td className="py-2.5 px-3">
                                    {change.scoreDelta != null ? (
                                      <span className={`font-bold ${
                                        change.scoreDelta > 0 
                                          ? 'text-emerald-600' 
                                          : change.scoreDelta < 0 
                                            ? 'text-red-500' 
                                            : 'text-slate-500'
                                      }`}>
                                        {change.scoreDelta > 0 ? `+${change.scoreDelta}%` : `${change.scoreDelta}%`}
                                      </span>
                                    ) : '—'}
                                  </td>
                                  <td className="py-2.5 px-3">
                                    {change.status === 'MOVED_UP' && (
                                      <span className="inline-flex items-center gap-1 text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded-full font-semibold text-[10px]">
                                        <ArrowUpRight className="w-3 h-3 text-emerald-600" /> Moved Up
                                      </span>
                                    )}
                                    {change.status === 'MOVED_DOWN' && (
                                      <span className="inline-flex items-center gap-1 text-amber-700 bg-amber-50 px-2 py-0.5 rounded-full font-semibold text-[10px]">
                                        <ArrowDownRight className="w-3 h-3 text-amber-600" /> Moved Down
                                      </span>
                                    )}
                                    {change.status === 'UNCHANGED' && (
                                      <span className="inline-flex items-center gap-1 text-slate-600 bg-slate-100 px-2 py-0.5 rounded-full font-semibold text-[10px]">
                                        <Minus className="w-3 h-3 text-slate-400" /> Steady
                                      </span>
                                    )}
                                    {change.status === 'NEW_ENTRY' && (
                                      <span className="inline-flex items-center gap-1 text-blue-700 bg-blue-50 px-2 py-0.5 rounded-full font-semibold text-[10px]">
                                        New Entry
                                      </span>
                                    )}
                                  </td>
                                </tr>
                              );
                            })}
                          </tbody>
                        </table>
                      </div>
                    </div>
                  )}
                </div>
              )}
            </>
          )}
        </div>

        {/* Footer */}
        <div className="p-4 border-t border-slate-100 bg-slate-50/50 flex justify-end">
          <button
            onClick={onClose}
            className="px-5 py-2.5 bg-slate-900 hover:bg-slate-800 text-white text-xs font-bold rounded-xl transition-colors cursor-pointer shadow-xs"
          >
            Close
          </button>
        </div>

      </div>
    </div>
  );
};
