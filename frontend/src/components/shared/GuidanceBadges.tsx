import React from 'react';
import { AlertTriangle, RefreshCw, Loader2 } from 'lucide-react';
import type { ReadinessBand, SuitabilityConfidence } from '../../features/guidance-v2/types';
import { formatScore, READINESS_BAND_META } from '../../features/guidance-v2/helpers';

export const ScoreBadge: React.FC<{
  value: number | null | undefined;
  unavailableLabel?: string;
  className?: string;
}> = ({ value, unavailableLabel = 'Unavailable', className = '' }) => {
  const isNull = value === null || value === undefined || Number.isNaN(value);
  return (
    <span
      className={`font-bold ${isNull ? 'text-slate-400 italic font-medium' : 'text-slate-900'} ${className}`}
    >
      {formatScore(value, unavailableLabel)}
    </span>
  );
};

const CONFIDENCE_STYLE: Record<SuitabilityConfidence, string> = {
  HIGH: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  MEDIUM: 'bg-blue-50 text-blue-800 border-blue-200',
  LOW: 'bg-amber-50 text-amber-800 border-amber-200',
  INSUFFICIENT_EVIDENCE: 'bg-slate-100 text-slate-600 border-slate-200',
};

export const ConfidencePill: React.FC<{ confidence: SuitabilityConfidence }> = ({ confidence }) => (
  <span className={`px-2 py-0.5 rounded-full border text-[10px] font-semibold ${CONFIDENCE_STYLE[confidence] ?? CONFIDENCE_STYLE.INSUFFICIENT_EVIDENCE}`}>
    {confidence.replace(/_/g, ' ')}
  </span>
);

export const ReadinessBandBadge: React.FC<{ band: ReadinessBand | null | undefined }> = ({ band }) => {
  if (!band) {
    return (
      <span className="px-2 py-0.5 rounded-full border text-[10px] font-semibold bg-slate-100 text-slate-600 border-slate-200">
        Unevaluated
      </span>
    );
  }
  const meta = READINESS_BAND_META[band];
  return (
    <span className={`px-2 py-0.5 rounded-full border text-[10px] font-semibold ${meta.badgeClass}`}>
      {meta.label}
    </span>
  );
};

export const StaleEvaluationBanner: React.FC<{
  message: string;
  onRefresh: () => void;
  refreshing: boolean;
}> = ({ message, onRefresh, refreshing }) => (
  <div
    role="status"
    data-testid="stale-evaluation-banner"
    className="p-4 rounded-2xl bg-amber-50 border border-amber-200 text-amber-900 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3"
  >
    <div className="flex items-start gap-2.5 text-xs">
      <AlertTriangle className="w-4 h-4 text-amber-600 mt-0.5 shrink-0" />
      <p>{message}</p>
    </div>
    <button
      type="button"
      onClick={onRefresh}
      disabled={refreshing}
      data-testid="refresh-evaluation-btn"
      className="inline-flex items-center justify-center gap-1.5 px-4 py-2 rounded-xl bg-amber-600 hover:bg-amber-700 disabled:bg-amber-300 text-white text-xs font-semibold shrink-0 cursor-pointer"
    >
      {refreshing ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <RefreshCw className="w-3.5 h-3.5" />}
      Refresh Evaluation
    </button>
  </div>
);
