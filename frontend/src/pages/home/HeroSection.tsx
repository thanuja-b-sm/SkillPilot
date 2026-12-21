import React from 'react';
import { useApp } from '../../context/AppContext';
import { ArrowRight } from 'lucide-react';
import { CareerConstellation } from './CareerConstellation';

interface HeroSectionProps {
  onScrollToJourney: () => void;
}

export const HeroSection: React.FC<HeroSectionProps> = ({ onScrollToJourney }) => {
  const { navigateTo } = useApp();

  return (
    <section className="relative w-full bg-slate-950 text-white pt-14 pb-20 sm:pt-20 sm:pb-28 lg:pt-24 lg:pb-36 overflow-hidden">
      
      {/* Background ambient lighting and depth washes */}
      <div className="absolute top-0 left-1/4 w-[500px] h-[500px] bg-blue-600/10 rounded-full blur-[140px] pointer-events-none" />
      <div className="absolute top-1/3 right-10 w-[450px] h-[450px] bg-sky-500/10 rounded-full blur-[160px] pointer-events-none" />
      <div className="absolute -bottom-20 left-1/2 -translate-x-1/2 w-[800px] h-[220px] bg-emerald-500/5 rounded-full blur-[120px] pointer-events-none" />

      {/* Grid container */}
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 relative z-10">
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-12 lg:gap-14 items-center">
          
          {/* Left: Editorial Hero Typography & Single Focused CTA */}
          <div className="lg:col-span-6 space-y-7 text-left">
            
            {/* Editorial Display Headline */}
            <h1 className="text-4xl sm:text-5xl md:text-6xl lg:text-[68px] font-black tracking-tight text-white leading-[1.04]">
              Find a direction.<br />
              <span className="text-transparent bg-clip-text bg-gradient-to-r from-blue-400 via-sky-300 to-emerald-400">
                Build the path.
              </span>
            </h1>

            {/* Supporting Copy */}
            <p className="text-base sm:text-lg text-slate-300/90 leading-relaxed font-normal max-w-xl">
              SkillPilot helps you explore careers, understand your strengths and gaps, choose a target, and build a realistic path toward it.
            </p>

            {/* Focused Action Area: Single Primary CTA + Secondary Text Link */}
            <div className="pt-2 flex flex-col sm:flex-row sm:items-center gap-5">
              <button
                onClick={() => navigateTo('discovery')}
                className="px-7 py-4 rounded-xl bg-blue-600 hover:bg-blue-500 text-white font-bold text-base shadow-lg shadow-blue-600/25 transition-all duration-200 flex items-center justify-center gap-2.5 group cursor-pointer"
              >
                <span>Start Exploring</span>
                <span className="transition-transform group-hover:translate-x-1">→</span>
              </button>

              <button
                onClick={onScrollToJourney}
                className="text-slate-400 hover:text-white text-sm font-semibold transition-colors duration-200 flex items-center gap-1.5 cursor-pointer group py-2"
              >
                <span>See how it works</span>
                <span className="transition-transform group-hover:translate-y-0.5">↓</span>
              </button>
            </div>

          </div>

          {/* Right: Career Constellation Map Visual */}
          <div className="lg:col-span-6 flex justify-center items-center">
            <CareerConstellation />
          </div>

        </div>
      </div>

      {/* Smooth gradient transition to next section */}
      <div className="absolute bottom-0 left-0 right-0 h-16 bg-gradient-to-b from-transparent to-slate-50 pointer-events-none" />

    </section>
  );
};
