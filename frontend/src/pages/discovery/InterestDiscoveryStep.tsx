import React from 'react';
import { CareerCategory } from '../../types';
import { Compass, Check, ArrowRight, Sparkles } from 'lucide-react';

interface InterestDiscoveryStepProps {
  categories: CareerCategory[];
  selectedDomains: string[];
  onToggleDomain: (domain: string) => void;
  onProceed: () => void;
  isLoading: boolean;
}

export const InterestDiscoveryStep: React.FC<InterestDiscoveryStepProps> = ({
  categories,
  selectedDomains,
  onToggleDomain,
  onProceed,
  isLoading
}) => {
  return (
    <div className="space-y-6">
      {/* Guidance Banner */}
      <div className="bg-gradient-to-r from-blue-50/70 via-sky-50/40 to-white p-5 rounded-2xl border border-blue-100 text-xs text-slate-600 flex items-start gap-3">
        <Compass className="w-5 h-5 text-blue-600 shrink-0 mt-0.5" />
        <div>
          <p className="font-bold text-slate-900 mb-0.5">Explore by Domain</p>
          <p>
            Select 1 to 3 career fields that interest you. You can change these anytime as your journey evolves. We will use these to surface matching career directions and pinpoint the relevant skills.
          </p>
        </div>
      </div>

      {/* Domain Cards Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3.5">
        {categories.map(cat => {
          const isSelected = selectedDomains.includes(cat.name);
          return (
            <div
              key={cat.name}
              onClick={() => onToggleDomain(cat.name)}
              onKeyDown={e => {
                if (e.key === 'Enter' || e.key === ' ') {
                  e.preventDefault();
                  onToggleDomain(cat.name);
                }
              }}
              tabIndex={0}
              role="checkbox"
              aria-checked={isSelected}
              className={`p-5 rounded-2xl border-2 transition-all cursor-pointer select-none text-left flex flex-col justify-between space-y-3 outline-none focus:ring-2 focus:ring-blue-500 ${
                isSelected 
                  ? 'bg-blue-50/50 border-blue-600 shadow-xs' 
                  : 'bg-white border-slate-200 hover:border-slate-300 hover:shadow-2xs'
              }`}
            >
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h3 className="text-sm font-bold text-slate-950 tracking-tight">{cat.name}</h3>
                  <span className="text-[11px] font-semibold text-blue-600 mt-0.5 inline-block">
                    {cat.careerCount} {cat.careerCount === 1 ? 'Career Path' : 'Career Paths'}
                  </span>
                </div>
                <div className={`w-5 h-5 rounded-full flex items-center justify-center border shrink-0 transition-colors ${
                  isSelected 
                    ? 'bg-blue-600 border-blue-600 text-white' 
                    : 'border-slate-300 bg-slate-50'
                }`}>
                  {isSelected && <Check className="w-3.5 h-3.5 stroke-[3]" />}
                </div>
              </div>

              {cat.description && (
                <p className="text-xs text-slate-500 line-clamp-2 leading-relaxed">
                  {cat.description}
                </p>
              )}
            </div>
          );
        })}
      </div>

      {/* Action Footer */}
      <div className="pt-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-t border-slate-200/80">
        <div className="text-xs text-slate-500">
          <span className="font-bold text-slate-800">{selectedDomains.length}</span> of 3 domains selected
        </div>

        <button
          onClick={onProceed}
          disabled={selectedDomains.length === 0 || isLoading}
          className="px-6 py-2.5 bg-blue-600 hover:bg-blue-700 disabled:opacity-40 text-white font-bold text-xs rounded-xl shadow-xs transition-colors flex items-center justify-center gap-2 cursor-pointer disabled:cursor-not-allowed"
        >
          <span>{isLoading ? 'Calibrating Directions...' : 'Explore Career Directions'}</span>
          <ArrowRight className="w-4 h-4" />
        </button>
      </div>
    </div>
  );
};
