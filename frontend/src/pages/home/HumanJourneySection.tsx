import React from 'react';
import { ArrowRight, Sparkles, Compass, CheckCircle2, User } from 'lucide-react';

export const HumanJourneySection: React.FC = () => {
  return (
    <section id="how-it-works" className="w-full bg-slate-50 text-slate-900 py-20 sm:py-28 lg:py-36 relative overflow-hidden border-t border-slate-200/70">
      
      {/* Subtle ambient light wash */}
      <div className="absolute top-1/2 right-1/4 -translate-y-1/2 w-[600px] h-[400px] bg-blue-100/60 rounded-full blur-[140px] pointer-events-none" />
      <div className="absolute bottom-0 left-10 w-[400px] h-[300px] bg-sky-100/50 rounded-full blur-[120px] pointer-events-none" />

      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 relative z-10 space-y-16 lg:space-y-24">
        
        {/* Section Headline */}
        <div className="max-w-3xl space-y-5">
          <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
            The Career Journey
          </span>
          <h2 className="text-3xl sm:text-4xl md:text-5xl lg:text-6xl font-black text-slate-900 tracking-tight leading-[1.08]">
            Most people start with a job title.<br />
            <span className="text-blue-600">
              SkillPilot starts with you.
            </span>
          </h2>
          <p className="text-base sm:text-lg text-slate-600 font-normal leading-relaxed max-w-2xl">
            Your interests, abilities, preferences and goals become the starting point—not a random list of job titles.
          </p>
        </div>

        {/* Human Storytelling Composition (Continuous Narrative Flow, NOT 4 boxed cards) */}
        <div className="relative bg-white/80 rounded-3xl border border-slate-200/80 p-6 sm:p-10 lg:p-12 shadow-xl shadow-slate-200/40 backdrop-blur-sm">
          
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12 items-center">
            
            {/* Step 1: Uncertain Beginnings & Raw Thoughts */}
            <div className="lg:col-span-5 space-y-4">
              <div className="flex items-center gap-2.5 text-xs font-bold text-slate-500 uppercase tracking-wider">
                <span className="w-2 h-2 rounded-full bg-amber-400" />
                <span>Beginning Uncertainly</span>
              </div>
              <h3 className="text-xl sm:text-2xl font-bold text-slate-900">
                You bring natural curiosities
              </h3>
              <p className="text-sm text-slate-600 leading-relaxed">
                You might not know which exact title fits yet, but you know what types of challenges energize you and what kind of work you value.
              </p>

              {/* Floating Thought Prompts */}
              <div className="pt-2 grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                {[
                  "I like solving problems.",
                  "I enjoy working with data.",
                  "I want to build things.",
                  "I want meaningful work."
                ].map((thought, idx) => (
                  <div 
                    key={idx}
                    className="p-3 rounded-2xl bg-slate-50 border border-slate-200 text-slate-700 text-xs sm:text-[13px] font-medium shadow-xs flex items-center gap-2"
                  >
                    <span className="w-1.5 h-1.5 rounded-full bg-blue-500 shrink-0" />
                    <span>"{thought}"</span>
                  </div>
                ))}
              </div>
            </div>

            {/* Transition Stream Indicator (Desktop horizontal arrow / Mobile vertical arrow) */}
            <div className="lg:col-span-2 flex flex-col items-center justify-center py-2 lg:py-0">
              <div className="hidden lg:flex flex-col items-center gap-2 text-slate-400">
                <span className="text-[11px] font-semibold tracking-wider uppercase text-blue-600">Resolves into</span>
                <div className="w-20 h-0.5 bg-gradient-to-r from-blue-400 via-sky-400 to-emerald-400" />
                <ArrowRight className="w-4 h-4 text-emerald-500" />
              </div>
              <div className="lg:hidden flex items-center gap-2 text-slate-400 py-2">
                <div className="h-6 w-0.5 bg-blue-400" />
                <span className="text-xs font-semibold text-blue-600">Resolves into direction</span>
                <div className="h-6 w-0.5 bg-emerald-400" />
              </div>
            </div>

            {/* Step 2 & 3: Emerging Possibilities & Clarified Direction */}
            <div className="lg:col-span-5 space-y-5">
              <div className="flex items-center gap-2.5 text-xs font-bold text-slate-500 uppercase tracking-wider">
                <span className="w-2 h-2 rounded-full bg-emerald-500" />
                <span>Crystallizing Direction</span>
              </div>
              <h3 className="text-xl sm:text-2xl font-bold text-slate-900">
                Possibilities turn into clarity
              </h3>
              <p className="text-sm text-slate-600 leading-relaxed">
                SkillPilot evaluates your motivations against real career requirements, surfacing genuine matches and pinpointing the exact target that fits you best.
              </p>

              {/* Emerging domains resolving into one clear target */}
              <div className="space-y-3 pt-1">
                <div className="p-3.5 rounded-2xl bg-slate-50 border border-slate-200/90 space-y-2">
                  <span className="text-[11px] font-bold uppercase tracking-wider text-slate-500 block">
                    Possible Directions Explored
                  </span>
                  <div className="flex flex-wrap gap-1.5">
                    {['Data Systems', 'AI & Intelligence', 'Software Engineering', 'Cloud Architecture'].map((dom, i) => (
                      <span key={i} className="text-xs px-2.5 py-1 rounded-lg bg-white border border-slate-200 text-slate-700 font-medium">
                        {dom}
                      </span>
                    ))}
                  </div>
                </div>

                {/* The Clear Target */}
                <div className="p-4 rounded-2xl bg-gradient-to-r from-blue-50 to-emerald-50 border border-emerald-200/80 flex items-center justify-between gap-3 shadow-xs">
                  <div>
                    <span className="text-[10px] font-bold uppercase tracking-wider text-emerald-700 block">
                      Target Chosen
                    </span>
                    <span className="text-base font-bold text-slate-900 block mt-0.5">
                      AI Solutions Engineer
                    </span>
                    <p className="text-xs text-slate-600 mt-0.5">
                      Clear, grounded, and matched to your real curiosities.
                    </p>
                  </div>
                  <div className="w-9 h-9 rounded-xl bg-emerald-600 text-white flex items-center justify-center shrink-0 shadow-sm">
                    <CheckCircle2 className="w-5 h-5" />
                  </div>
                </div>
              </div>

            </div>

          </div>

        </div>

      </div>
    </section>
  );
};
