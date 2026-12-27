import React, { useMemo } from 'react';
import { Career, CareerInterestPreference } from '../../types';
import { 
  ArrowLeft, 
  ArrowRight, 
  CheckCircle2, 
  HelpCircle, 
  XCircle, 
  Briefcase, 
  TrendingUp, 
  Sparkles 
} from 'lucide-react';

interface CareerDirectionStepProps {
  careersList: Career[];
  careerPreferences: Record<string, CareerInterestPreference>;
  onSetPreference: (careerId: string, pref: CareerInterestPreference) => void;
  onBack: () => void;
  onProceed: () => void;
  isLoading: boolean;
}

export const CareerDirectionStep: React.FC<CareerDirectionStepProps> = ({
  careersList,
  careerPreferences,
  onSetPreference,
  onBack,
  onProceed,
  isLoading
}) => {
  const interestedCount = useMemo(() => {
    return Object.values(careerPreferences).filter(p => p === 'INTERESTED').length;
  }, [careerPreferences]);

  const maybeCount = useMemo(() => {
    return Object.values(careerPreferences).filter(p => p === 'MAYBE').length;
  }, [careerPreferences]);

  const totalActionable = interestedCount + maybeCount;

  return (
    <div className="space-y-6">
      {/* Guidance Banner */}
      <div className="bg-gradient-to-r from-blue-50/70 via-indigo-50/40 to-white p-5 rounded-2xl border border-blue-100 text-xs text-slate-600 flex items-start gap-3">
        <Sparkles className="w-5 h-5 text-indigo-600 shrink-0 mt-0.5" />
        <div>
          <p className="font-bold text-slate-900 mb-0.5">Prioritize Career Directions</p>
          <p>
            Signal which roles match your ambitions. Marked <strong className="text-emerald-700">Interested</strong> directions receive full relevance weight (1.0), <strong className="text-amber-700">Maybe</strong> gives explorer weight (0.5), and <strong className="text-slate-700">Not for me</strong> excludes the role.
          </p>
        </div>
      </div>

      {/* Career Cards List */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {careersList.map(career => {
          const pref = careerPreferences[career.id] || 'MAYBE';

          const isDismissed = pref === 'NOT_FOR_ME' || pref === 'DISMISSED';

          return (
            <div
              key={career.id}
              className={`p-5 rounded-2xl border transition-all text-left flex flex-col justify-between space-y-4 ${
                pref === 'INTERESTED'
                  ? 'bg-emerald-50/30 border-emerald-300 shadow-xs ring-1 ring-emerald-500/20'
                  : isDismissed
                  ? 'bg-slate-50/50 border-slate-200 opacity-60'
                  : 'bg-white border-slate-200 shadow-2xs hover:border-slate-300'
              }`}
            >
              <div className="space-y-2">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="text-[10px] font-bold text-blue-600 bg-blue-50 px-2 py-0.5 rounded-md uppercase tracking-wider">
                      {career.category}
                    </span>
                    <h3 className="text-base font-bold text-slate-950 mt-1">{career.title}</h3>
                  </div>

                  {career.demandLevel && (
                    <span className="inline-flex items-center gap-1 text-[10px] font-bold px-2 py-0.5 rounded-md bg-slate-100 text-slate-700 shrink-0">
                      <TrendingUp className="w-3 h-3 text-slate-500" />
                      {career.demandLevel} Demand
                    </span>
                  )}
                </div>

                <p className="text-xs text-slate-600 line-clamp-2 leading-relaxed">
                  {career.description}
                </p>

                {career.averageSalary && (
                  <div className="text-[11px] font-semibold text-slate-500 flex items-center gap-1 pt-1">
                    <Briefcase className="w-3.5 h-3.5 text-slate-400" />
                    <span>Est. Compensation: {career.averageSalary}</span>
                  </div>
                )}
              </div>

              {/* Preference Toggle Buttons */}
              <div className="pt-3 border-t border-slate-100 flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={() => onSetPreference(career.id, 'INTERESTED')}
                  className={`flex-1 py-1.5 px-2 rounded-xl text-xs font-bold flex items-center justify-center gap-1 transition-colors cursor-pointer ${
                    pref === 'INTERESTED'
                      ? 'bg-emerald-600 text-white shadow-xs'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                  }`}
                >
                  <CheckCircle2 className="w-3.5 h-3.5" />
                  <span>Interested</span>
                </button>

                <button
                  type="button"
                  onClick={() => onSetPreference(career.id, 'MAYBE')}
                  className={`flex-1 py-1.5 px-2 rounded-xl text-xs font-bold flex items-center justify-center gap-1 transition-colors cursor-pointer ${
                    pref === 'MAYBE'
                      ? 'bg-amber-600 text-white shadow-xs'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                  }`}
                >
                  <HelpCircle className="w-3.5 h-3.5" />
                  <span>Maybe</span>
                </button>

                <button
                  type="button"
                  onClick={() => onSetPreference(career.id, 'DISMISSED')}
                  className={`py-1.5 px-2.5 rounded-xl text-xs font-bold flex items-center justify-center gap-1 transition-colors cursor-pointer ${
                    isDismissed
                      ? 'bg-slate-700 text-white shadow-xs'
                      : 'bg-slate-100 text-slate-400 hover:bg-slate-200'
                  }`}
                  title="Not for me (exclude from skills)"
                >
                  <XCircle className="w-3.5 h-3.5" />
                  <span className="hidden sm:inline">Pass</span>
                </button>
              </div>
            </div>
          );
        })}
      </div>

      {/* Action Footer */}
      <div className="pt-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-t border-slate-200/80">
        <button
          onClick={onBack}
          className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
        >
          <ArrowLeft className="w-4 h-4" />
          <span>Change Domains</span>
        </button>

        <div className="flex items-center gap-4">
          <div className="text-xs text-slate-500 text-right hidden sm:block">
            <span className="font-bold text-emerald-700">{interestedCount} Interested</span>
            {maybeCount > 0 && <span>, <strong className="text-amber-700">{maybeCount} Maybe</strong></span>}
          </div>

          <button
            onClick={onProceed}
            disabled={totalActionable === 0 || isLoading}
            className="px-6 py-2.5 bg-blue-600 hover:bg-blue-700 disabled:opacity-40 text-white font-bold text-xs rounded-xl shadow-xs transition-colors flex items-center justify-center gap-2 cursor-pointer disabled:cursor-not-allowed"
          >
            <span>{isLoading ? 'Analyzing Skills…' : 'Continue to Skill Discovery'}</span>
            <ArrowRight className="w-4 h-4" />
          </button>
        </div>
      </div>
    </div>
  );
};
