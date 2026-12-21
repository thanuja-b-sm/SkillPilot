import React from 'react';
import { 
  Sparkles, 
  X, 
  CheckCircle2, 
  ArrowRight, 
  Info, 
  ShieldCheck, 
  Clock, 
  Zap, 
  AlertCircle,
  Database,
  Cpu
} from 'lucide-react';
import { AiStructuredResponse } from '../api/ai.api';

interface AiExplanationModalProps {
  isOpen: boolean;
  onClose: () => void;
  isLoading: boolean;
  data: AiStructuredResponse | null;
  error?: string | null;
  onRetry?: () => void;
  contextTitle?: string;
  contextSubtitle?: string;
}

export const AiExplanationModal: React.FC<AiExplanationModalProps> = ({
  isOpen,
  onClose,
  isLoading,
  data,
  error,
  onRetry,
  contextTitle = 'AI Grounded Explanation',
  contextSubtitle = 'Deterministic telemetry contextualized by Gemini'
}) => {
  if (!isOpen) return null;

  const isFallback = data?.source === 'DETERMINISTIC_FALLBACK' || data?.source === 'DETERMINISTIC_FALLBACK_RULE_ENGINE';

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/70 backdrop-blur-xs animate-in fade-in duration-200">
      <div 
        className="bg-slate-900 border border-slate-800 rounded-2xl w-full max-w-2xl max-h-[90vh] flex flex-col shadow-2xl overflow-hidden animate-in zoom-in-95 duration-200 text-slate-100"
        role="dialog"
        aria-modal="true"
      >
        {/* Modal Header */}
        <div className="px-6 py-4 border-b border-slate-800 bg-slate-950/50 flex items-start justify-between shrink-0">
          <div className="flex items-start gap-3">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-indigo-600 to-cyan-500 flex items-center justify-center text-white shadow-lg shadow-indigo-500/20 shrink-0">
              <Sparkles className="w-5 h-5 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center gap-2 flex-wrap">
                <h3 className="text-base font-bold text-white tracking-tight">
                  {data?.title || contextTitle}
                </h3>
                {data && (
                  <span className={`text-[10px] font-mono font-semibold px-2 py-0.5 rounded-full border ${
                    isFallback 
                      ? 'bg-amber-950/60 text-amber-300 border-amber-800/80' 
                      : 'bg-emerald-950/60 text-emerald-300 border-emerald-800/80'
                  }`}>
                    {data.source || (isFallback ? 'DETERMINISTIC_FALLBACK' : 'GEMINI')}
                  </span>
                )}
                {data?.providerStatus && (
                  <span className={`text-[10px] font-mono px-2 py-0.5 rounded-full border ${
                    data.providerStatus === 'CONNECTED'
                      ? 'bg-emerald-950/50 text-emerald-300 border-emerald-800/60'
                      : 'bg-amber-950/50 text-amber-300 border-amber-800/60'
                  }`}>
                    {data.providerStatus}
                  </span>
                )}
                {data?.model && (
                  <span className="text-[10px] font-mono text-cyan-400 bg-cyan-950/50 border border-cyan-800/60 px-2 py-0.5 rounded-full flex items-center gap-1">
                    <Cpu className="w-3 h-3" />
                    {data.model}
                  </span>
                )}
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                {contextSubtitle}
              </p>
            </div>
          </div>

          <button
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-white hover:bg-slate-800 rounded-lg transition cursor-pointer"
            title="Close explanation"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Modal Body */}
        <div className="p-6 overflow-y-auto space-y-5 flex-1">
          {isLoading && (
            <div className="py-12 flex flex-col items-center justify-center space-y-4">
              <div className="w-12 h-12 rounded-2xl bg-indigo-950/80 border border-indigo-700/60 flex items-center justify-center text-indigo-400 animate-spin">
                <Sparkles className="w-6 h-6" />
              </div>
              <div className="text-center space-y-1">
                <p className="text-sm font-bold text-white">Synthesizing Grounded Insights...</p>
                <p className="text-xs text-slate-400 max-w-sm">
                  Binding verified skill evaluations, market telemetry, and curriculum evidence without hallucinations.
                </p>
              </div>
            </div>
          )}

          {error && !isLoading && (
            <div className="p-4 rounded-xl bg-rose-950/50 border border-rose-800 text-rose-200 space-y-2">
              <div className="flex items-center gap-2 font-bold text-sm text-rose-400">
                <AlertCircle className="w-4 h-4" />
                <span>Unable to Generate Explanation</span>
              </div>
              <p className="text-xs text-rose-300">{error}</p>
              {onRetry && (
                <button
                  onClick={onRetry}
                  className="mt-2 px-3 py-1.5 bg-rose-800 hover:bg-rose-700 text-white rounded-lg text-xs font-semibold transition cursor-pointer"
                >
                  Try Again
                </button>
              )}
            </div>
          )}

          {data && !isLoading && (
            <>
              {/* Executive Summary */}
              <div className="p-4 rounded-xl bg-slate-800/60 border border-slate-700/80 space-y-1.5">
                <div className="text-[11px] font-bold text-indigo-400 uppercase tracking-wider flex items-center gap-1.5">
                  <Info className="w-3.5 h-3.5" />
                  Executive Summary
                </div>
                <p className="text-sm text-slate-200 leading-relaxed font-medium">
                  {data.summary}
                </p>
              </div>

              {/* Key Insights / Points */}
              {data.keyPoints && data.keyPoints.length > 0 && (
                <div className="space-y-2.5">
                  <div className="text-xs font-bold text-slate-300 uppercase tracking-wider flex items-center gap-1.5">
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                    Key Evaluation Points
                  </div>
                  <div className="space-y-2">
                    {data.keyPoints.map((point, idx) => (
                      <div 
                        key={idx} 
                        className="flex items-start gap-2.5 p-3 rounded-lg bg-slate-950/40 border border-slate-800/80 text-xs text-slate-300"
                      >
                        <span className="w-5 h-5 rounded-full bg-indigo-950/80 border border-indigo-800 text-indigo-300 flex items-center justify-center font-mono font-bold text-[10px] shrink-0 mt-0.5">
                          {idx + 1}
                        </span>
                        <span className="leading-relaxed">{point}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Actionable Next Step Callout */}
              {data.nextStep && (
                <div className="p-4 rounded-xl bg-gradient-to-r from-indigo-950/60 to-cyan-950/40 border border-indigo-800/80 space-y-1.5">
                  <div className="text-[11px] font-bold text-cyan-300 uppercase tracking-wider flex items-center gap-1.5">
                    <ArrowRight className="w-3.5 h-3.5" />
                    Recommended Next Step
                  </div>
                  <p className="text-xs font-semibold text-white leading-relaxed">
                    {data.nextStep}
                  </p>
                </div>
              )}

              {/* Grounded Facts Used */}
              {data.groundedFacts && data.groundedFacts.length > 0 && (
                <div className="space-y-2">
                  <div className="text-xs font-bold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
                    <Database className="w-3.5 h-3.5 text-cyan-400" />
                    Underlying Grounded Facts (Deterministic Source of Truth)
                  </div>
                  <div className="p-3 rounded-lg bg-slate-950 border border-slate-800 text-xs font-mono text-slate-300 space-y-1">
                    {data.groundedFacts.map((fact, idx) => (
                      <div key={idx} className="flex items-center gap-2">
                        <span className="text-indigo-400 select-none">•</span>
                        <span>{fact}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Limitations / Evidence Boundaries */}
              {data.limitations && data.limitations.length > 0 && (
                <div className="p-3 rounded-lg bg-slate-950/60 border border-slate-800 text-xs text-slate-400 space-y-1">
                  <div className="font-semibold text-slate-300 flex items-center gap-1.5">
                    <ShieldCheck className="w-3.5 h-3.5 text-indigo-400" />
                    Evidence Integrity Note
                  </div>
                  <p className="leading-relaxed">
                    {data.limitations.join(' ')} Missing evidence is never interpreted as negative evidence.
                  </p>
                </div>
              )}

              {/* Telemetry Footnote */}
              <div className="flex items-center justify-between pt-2 border-t border-slate-800/60 text-[10px] text-slate-500 font-mono">
                <div className="flex items-center gap-3">
                  {data.latencyMs !== undefined && (
                    <span className="flex items-center gap-1">
                      <Clock className="w-3 h-3" />
                      {data.latencyMs}ms
                    </span>
                  )}
                  {data.cached && (
                    <span className="flex items-center gap-1 text-emerald-400 font-semibold">
                      <Zap className="w-3 h-3" />
                      Cached
                    </span>
                  )}
                  {data.promptVersion && (
                    <span>v:{data.promptVersion}</span>
                  )}
                  {data.source && (
                    <span className="text-slate-400">src:{data.source}</span>
                  )}
                </div>
                <div className="text-right">
                  {data.providerStatus === 'CONNECTED' ? 'Gemini Verified' : 'Deterministic Fallback'}
                </div>
              </div>
            </>
          )}
        </div>

        {/* Modal Footer */}
        <div className="px-6 py-3 border-t border-slate-800 bg-slate-950/60 flex items-center justify-between shrink-0">
          <p className="text-[11px] text-slate-500">
            Powered by SkillPilot AI Layer & Gemini Intelligence
          </p>
          <div className="flex items-center gap-2">
            {onRetry && (
              <button
                onClick={onRetry}
                disabled={isLoading}
                className="px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-slate-300 text-xs font-semibold rounded-lg transition cursor-pointer"
              >
                Re-analyze
              </button>
            )}
            <button
              onClick={onClose}
              className="px-4 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-bold rounded-lg transition cursor-pointer shadow-xs"
            >
              Close
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
