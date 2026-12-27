import React, { useState } from 'react';
import { Clock, Calendar, CheckCircle2 } from 'lucide-react';

interface DurationOption {
  months: number;
  weeks: number;
  label: string;
}

interface HoursOption {
  hours: number;
  label: string;
  paceName: string;
  paceDescription: string;
}

const DURATIONS: DurationOption[] = [
  { months: 3, weeks: 12, label: '3 mo' },
  { months: 6, weeks: 24, label: '6 mo' },
  { months: 12, weeks: 52, label: '12 mo' },
];

const COMMITMENTS: HoursOption[] = [
  { hours: 4, label: '4 hrs', paceName: 'LIGHT PACE', paceDescription: 'Sustainable, low-stress progress alongside demanding work or studies.' },
  { hours: 8, label: '8 hrs', paceName: 'STEADY PACE', paceDescription: 'The balanced standard for consistent, active career transition.' },
  { hours: 15, label: '15 hrs', paceName: 'ACCELERATED PACE', paceDescription: 'Substantial focus for faster career repositioning.' },
  { hours: 20, label: '20 hrs', paceName: 'DEEP FOCUS', paceDescription: 'Immersive commitment for full-time learning and accelerated momentum.' },
];

export const RealLifeSection: React.FC = () => {
  const [selectedDuration, setSelectedDuration] = useState<DurationOption>(DURATIONS[1]); // 6 mo
  const [selectedHours, setSelectedHours] = useState<HoursOption>(COMMITMENTS[1]); // 8 hrs

  return (
    <section className="w-full bg-slate-50 text-slate-900 py-20 sm:py-28 lg:py-36 relative overflow-hidden border-t border-slate-200/80">
      
      {/* Background ambient lighting */}
      <div className="absolute top-1/2 left-1/3 -translate-y-1/2 w-[600px] h-[350px] bg-blue-100/50 rounded-full blur-[140px] pointer-events-none" />

      <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 relative z-10 space-y-12">
        
        {/* Section Header */}
        <div className="text-center max-w-2xl mx-auto space-y-4">
          <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
            Real-Life Planning
          </span>
          <h2 className="text-3xl sm:text-4xl md:text-5xl font-black text-slate-900 tracking-tight leading-[1.08]">
            Your plan should fit your life.
          </h2>
          <p className="text-base sm:text-lg text-slate-600 font-normal leading-relaxed">
            SkillPilot adapts the journey to the time you actually have.
          </p>
        </div>

        {/* Visual Capacity Interaction Container */}
        <div className="bg-white rounded-3xl border border-slate-200/90 p-6 sm:p-10 shadow-xl shadow-slate-200/50 space-y-8">
          
          {/* Controls: Time You Can Give & Plan Length */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
            
            {/* Hours Selector */}
            <div className="space-y-3">
              <span className="text-xs font-bold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
                <Clock className="w-4 h-4 text-blue-600" />
                <span>Time You Can Give</span>
              </span>
              <div className="grid grid-cols-4 gap-2">
                {COMMITMENTS.map(c => {
                  const isSelected = selectedHours.hours === c.hours;
                  return (
                    <button
                      key={c.hours}
                      onClick={() => setSelectedHours(c)}
                      className={`py-3 px-2 rounded-xl text-xs sm:text-sm font-bold text-center transition-all cursor-pointer border ${
                        isSelected
                          ? 'bg-slate-900 text-white border-slate-900 shadow-md scale-[1.02]'
                          : 'bg-slate-50 text-slate-600 border-slate-200 hover:text-slate-900 hover:bg-slate-100'
                      }`}
                    >
                      {c.label}
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Duration Selector */}
            <div className="space-y-3">
              <span className="text-xs font-bold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
                <Calendar className="w-4 h-4 text-blue-600" />
                <span>Plan Length</span>
              </span>
              <div className="grid grid-cols-3 gap-2">
                {DURATIONS.map(d => {
                  const isSelected = selectedDuration.months === d.months;
                  return (
                    <button
                      key={d.months}
                      onClick={() => setSelectedDuration(d)}
                      className={`py-3 px-2 rounded-xl text-xs sm:text-sm font-bold text-center transition-all cursor-pointer border ${
                        isSelected
                          ? 'bg-slate-900 text-white border-slate-900 shadow-md scale-[1.02]'
                          : 'bg-slate-50 text-slate-600 border-slate-200 hover:text-slate-900 hover:bg-slate-100'
                      }`}
                    >
                      {d.label}
                    </button>
                  );
                })}
              </div>
            </div>

          </div>

          {/* Dynamic Human-Paced Roadmap Visualization */}
          <div className="p-6 sm:p-8 rounded-2xl bg-slate-900 text-white shadow-xl space-y-6">
            
            {/* Pace Header */}
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-800 pb-5">
              <div className="space-y-1">
                <div className="flex items-center gap-3">
                  <span className="text-xl sm:text-2xl font-black text-white tracking-wide">
                    {selectedHours.paceName}
                  </span>
                  <span className="text-xs font-medium text-emerald-300 bg-emerald-950/60 border border-emerald-800/60 px-3 py-1 rounded-full">
                    {selectedDuration.months} Month Horizon
                  </span>
                </div>
                <p className="text-xs sm:text-sm text-slate-300">
                  {selectedHours.paceDescription}
                </p>
              </div>

              <div className="text-left sm:text-right shrink-0">
                <span className="text-xs text-slate-400 block">Scheduled Duration</span>
                <span className="text-base font-bold text-white">{selectedDuration.weeks} Weeks Total</span>
              </div>
            </div>

            {/* Visual Roadmap Progression Flow */}
            <div className="space-y-3">
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                <div className="p-4 rounded-xl bg-slate-950 border border-slate-800 space-y-1.5">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-bold text-white">Foundation</span>
                    <span className="text-sky-400 font-mono text-[11px]">
                      {selectedDuration.months === 3 ? 'Wks 1–4' : selectedDuration.months === 6 ? 'Wks 1–8' : 'Wks 1–16'}
                    </span>
                  </div>
                  <p className="text-xs text-slate-400 leading-relaxed">
                    Paced at {selectedHours.hours}h per week with built-in buffers for real life.
                  </p>
                </div>

                <div className="p-4 rounded-xl bg-slate-950 border border-slate-800 space-y-1.5">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-bold text-white">Capability</span>
                    <span className="text-emerald-400 font-mono text-[11px]">
                      {selectedDuration.months === 3 ? 'Wks 5–8' : selectedDuration.months === 6 ? 'Wks 9–16' : 'Wks 17–36'}
                    </span>
                  </div>
                  <p className="text-xs text-slate-400 leading-relaxed">
                    Hands-on exercises and practical skills matching your target.
                  </p>
                </div>

                <div className="p-4 rounded-xl bg-slate-950 border border-slate-800 space-y-1.5">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-bold text-white">Application & Proof</span>
                    <span className="text-amber-400 font-mono text-[11px]">
                      {selectedDuration.months === 3 ? 'Wks 9–12' : selectedDuration.months === 6 ? 'Wks 17–24' : 'Wks 37–52'}
                    </span>
                  </div>
                  <p className="text-xs text-slate-400 leading-relaxed">
                    End-to-end projects demonstrating ready-for-work capability.
                  </p>
                </div>
              </div>
            </div>

            {/* Bottom human assurance note */}
            <div className="pt-2 flex items-center gap-2.5 text-xs text-slate-300 border-t border-slate-800/80">
              <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0" />
              <span>
                SkillPilot adapts the journey to the time you actually have. Your plan updates if your schedule changes.
              </span>
            </div>

          </div>

        </div>

      </div>
    </section>
  );
};
