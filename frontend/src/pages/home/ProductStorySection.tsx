import React, { useState } from 'react';
import { 
  Sparkles, 
  ArrowRight, 
  CheckCircle2, 
  Layers, 
  ChevronRight,
  Compass,
  Check
} from 'lucide-react';

type StoryState = 'explore' | 'discover' | 'understand' | 'build';

interface StoryStepMeta {
  id: StoryState;
  label: string;
  sublabel: string;
}

const STEPS: StoryStepMeta[] = [
  { id: 'explore', label: 'Explore', sublabel: 'Career Domains' },
  { id: 'discover', label: 'Discover', sublabel: 'Career Match' },
  { id: 'understand', label: 'Understand', sublabel: 'Skill Gaps' },
  { id: 'build', label: 'Build', sublabel: 'Phased Roadmap' },
];

export const ProductStorySection: React.FC = () => {
  const [activeState, setActiveState] = useState<StoryState>('understand');

  return (
    <section className="w-full bg-white text-slate-900 py-20 sm:py-28 lg:py-36 relative overflow-hidden border-t border-slate-200/80">
      
      {/* Background ambient light wash */}
      <div className="absolute top-1/4 right-1/4 w-[500px] h-[500px] bg-sky-100/40 rounded-full blur-[140px] pointer-events-none" />

      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 relative z-10 space-y-12">
        
        {/* Section Header */}
        <div className="text-center max-w-2xl mx-auto space-y-4">
          <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
            Product Story
          </span>
          <h2 className="text-3xl sm:text-4xl md:text-5xl font-black text-slate-900 tracking-tight leading-[1.08]">
            See your career path take shape.
          </h2>
          <p className="text-base sm:text-lg text-slate-600 font-normal leading-relaxed">
            Watch how SkillPilot transforms broad curiosities into a targeted goal and an actionable weekly schedule.
          </p>

          {/* Stepper Selector */}
          <div className="pt-4 flex justify-center">
            <div className="inline-flex p-1.5 rounded-2xl bg-slate-100 border border-slate-200/80 shadow-inner gap-1">
              {STEPS.map((step) => {
                const isActive = activeState === step.id;
                return (
                  <button
                    key={step.id}
                    onClick={() => setActiveState(step.id)}
                    className={`px-4 sm:px-6 py-2.5 rounded-xl text-xs sm:text-sm font-bold transition-all duration-200 cursor-pointer ${
                      isActive
                        ? 'bg-slate-900 text-white shadow-md scale-[1.02]'
                        : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/60'
                    }`}
                  >
                    <span>{step.label}</span>
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        {/* ONE LARGE DARK VISUAL TRANSFORMATION STAGE */}
        <div className="bg-slate-950 text-white rounded-3xl border border-slate-800/90 p-6 sm:p-10 md:p-12 shadow-2xl relative overflow-hidden min-h-[400px] flex flex-col justify-between">
          
          {/* Subtle star speckle background */}
          <div 
            className="absolute inset-0 opacity-15 pointer-events-none"
            style={{
              backgroundImage: `radial-gradient(circle at 1px 1px, #38bdf8 1px, transparent 0)`,
              backgroundSize: '24px 24px'
            }}
          />

          {/* Top Stage Indicator Strip */}
          <div className="relative z-10 flex items-center justify-between border-b border-slate-800/70 pb-4 mb-6">
            <div className="flex items-center gap-2">
              <span className="w-2.5 h-2.5 rounded-full bg-blue-400 animate-pulse" />
              <span className="text-xs font-mono uppercase tracking-wider text-slate-300 font-bold">
                {activeState === 'explore' && 'Step 1 · Explore Career Domains'}
                {activeState === 'discover' && 'Step 2 · Career Match'}
                {activeState === 'understand' && 'Step 3 · Understand Your Gaps'}
                {activeState === 'build' && 'Step 4 · Build The Path'}
              </span>
            </div>
            <span className="text-[11px] font-mono text-slate-400 bg-slate-900 px-2.5 py-1 rounded-md border border-slate-800">
              Interactive Story
            </span>
          </div>

          {/* STATE 1: EXPLORE (Career Domains) */}
          {activeState === 'explore' && (
            <div className="relative z-10 space-y-6">
              <div>
                <span className="text-xs font-bold uppercase tracking-wider text-sky-400">Step 1</span>
                <h3 className="text-2xl sm:text-3xl font-black text-white mt-1">Explore Career Areas</h3>
                <p className="text-sm text-slate-300 mt-1 max-w-xl">
                  Calibrate your natural interests across major technical disciplines without being forced into narrow job titles.
                </p>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-2">
                <div className="p-4 rounded-2xl bg-slate-900/90 border border-blue-500/40 space-y-2">
                  <span className="text-sm font-bold text-white block">AI & Machine Learning</span>
                  <p className="text-xs text-slate-400">Neural networks, generative models, algorithmic research</p>
                  <span className="text-[11px] font-medium text-sky-300 block pt-1">High Alignment</span>
                </div>
                <div className="p-4 rounded-2xl bg-slate-900/80 border border-slate-800 space-y-2">
                  <span className="text-sm font-bold text-white block">Software Engineering</span>
                  <p className="text-xs text-slate-400">Core architecture, robust APIs, scalable systems</p>
                  <span className="text-[11px] font-medium text-slate-400 block pt-1">Strong Baseline</span>
                </div>
                <div className="p-4 rounded-2xl bg-slate-900/80 border border-slate-800 space-y-2">
                  <span className="text-sm font-bold text-white block">Cloud Architecture</span>
                  <p className="text-xs text-slate-400">Distributed infrastructure, Kubernetes, resilience</p>
                  <span className="text-[11px] font-medium text-slate-400 block pt-1">Exploratory</span>
                </div>
              </div>
            </div>
          )}

          {/* STATE 2: DISCOVER (Career Match) */}
          {activeState === 'discover' && (
            <div className="relative z-10 space-y-6">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                <div>
                  <span className="text-xs font-bold uppercase tracking-wider text-sky-400">Step 2</span>
                  <h3 className="text-2xl sm:text-3xl font-black text-white mt-1">AI Solutions Engineer</h3>
                  <p className="text-sm text-slate-300 mt-1 max-w-xl">
                    A role matching your curiosity in software building with cutting-edge AI integration.
                  </p>
                </div>
                <div className="shrink-0 bg-slate-900 px-4 py-2.5 rounded-2xl border border-sky-500/40 text-right">
                  <span className="text-xs font-bold text-emerald-400 block">Strong Fit</span>
                  <span className="text-xs text-slate-400">Verified compatibility</span>
                </div>
              </div>

              <div className="p-4 rounded-2xl bg-slate-900/80 border border-slate-800 space-y-2 text-xs">
                <span className="text-xs font-bold text-slate-200 block">See why it fits:</span>
                <p className="text-slate-300 leading-relaxed">
                  Your baseline programming experience and interest in intelligent applications provide a solid springboard, requiring focused upskilling across three key areas.
                </p>
              </div>
            </div>
          )}

          {/* STATE 3: UNDERSTAND (Skill Gaps: Python 2->4, ML 1->3, System Design —->3) */}
          {activeState === 'understand' && (
            <div className="relative z-10 space-y-6">
              <div>
                <span className="text-xs font-bold uppercase tracking-wider text-amber-400">Step 3</span>
                <h3 className="text-2xl sm:text-3xl font-black text-white mt-1">See what’s missing.</h3>
                <p className="text-sm text-slate-300 mt-1 max-w-xl">
                  Clear, honest comparison of your current level versus expectations for your target role.
                </p>
              </div>

              {/* Exact Skill Gaps Requested */}
              <div className="space-y-3 pt-1">
                {[
                  { skill: 'Python', current: '2', target: '4', priority: 'High Priority', note: 'Advanced language patterns & async programming' },
                  { skill: 'Machine Learning', current: '1', target: '3', priority: 'High Priority', note: 'Model evaluation, fine-tuning, vector pipelines' },
                  { skill: 'System Design', current: '—', target: '3', priority: 'Medium Priority', note: 'Distributed services & resilient architecture' }
                ].map((item, idx) => (
                  <div 
                    key={idx} 
                    className="p-3.5 sm:p-4 rounded-2xl bg-slate-900/90 border border-slate-800/90 flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs"
                  >
                    <div className="space-y-0.5">
                      <span className="text-sm font-bold text-white block">{item.skill}</span>
                      <span className="text-slate-400 text-[11px]">{item.note}</span>
                    </div>

                    <div className="flex items-center gap-4 sm:gap-6 self-start sm:self-center">
                      <div className="font-mono text-xs font-bold">
                        <span className="text-sky-400">Level {item.current}</span>
                        <span className="text-slate-500 mx-2">→</span>
                        <span className="text-emerald-400">Level {item.target}</span>
                      </div>

                      <span className="text-[11px] font-medium px-2 py-0.5 rounded-md bg-slate-800 text-slate-300 border border-slate-700/80">
                        {item.priority}
                      </span>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* STATE 4: BUILD (Foundation -> Capability -> Apply -> Validate) */}
          {activeState === 'build' && (
            <div className="relative z-10 space-y-6">
              <div>
                <span className="text-xs font-bold uppercase tracking-wider text-emerald-400">Step 4</span>
                <h3 className="text-2xl sm:text-3xl font-black text-white mt-1">A plan that fits your life.</h3>
                <p className="text-sm text-slate-300 mt-1 max-w-xl">
                  Sequenced learning phases tailored to your weekly availability so progress stays structured and steady.
                </p>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-4 gap-3 pt-2">
                {[
                  { phase: 'Foundation', focus: 'Prerequisites & Core Theory', concept: 'LEARN', color: 'border-blue-500/40' },
                  { phase: 'Capability', focus: 'Hands-on Drills & Modules', concept: 'PRACTICE', color: 'border-sky-500/40' },
                  { phase: 'Apply', focus: 'System Integration & Projects', concept: 'BUILD', color: 'border-emerald-500/40' },
                  { phase: 'Validate', focus: 'Benchmark Verification', concept: 'VALIDATE', color: 'border-amber-500/40' }
                ].map((p, idx) => (
                  <div key={idx} className={`p-4 rounded-2xl bg-slate-900/90 border ${p.color} space-y-2`}>
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-bold text-white">{p.phase}</span>
                      <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-slate-800 text-sky-300 border border-slate-700">
                        {p.concept}
                      </span>
                    </div>
                    <p className="text-xs text-slate-400 leading-relaxed">{p.focus}</p>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Bottom Narrative Flow Note */}
          <div className="relative z-10 pt-6 border-t border-slate-800/70 flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs text-slate-400">
            <span>Click any step above to see how your career journey takes shape</span>
            <div className="flex items-center gap-2">
              <span className="text-slate-500">Stage:</span>
              <span className="font-semibold text-slate-200 capitalize">
                {activeState}
              </span>
            </div>
          </div>

        </div>

      </div>
    </section>
  );
};
