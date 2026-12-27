import React from 'react';
import { useApp } from '../../context/AppContext';
import { ArrowRight } from 'lucide-react';

export const FinalCtaSection: React.FC = () => {
  const { navigateTo } = useApp();

  return (
    <section className="w-full bg-gradient-to-b from-slate-950 via-slate-900 to-slate-950 text-white py-28 sm:py-36 lg:py-44 relative overflow-hidden border-t border-slate-900">
      
      {/* Central radial glow */}
      <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-[600px] h-[350px] bg-blue-600/10 rounded-full blur-[140px] pointer-events-none" />

      <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 text-center relative z-10 space-y-8">
        
        {/* Large Editorial Headline */}
        <h2 className="text-4xl sm:text-5xl md:text-6xl lg:text-7xl font-black text-white tracking-tight leading-[1.04]">
          You don’t need your whole future figured out.
        </h2>

        {/* Minimal Supporting Line */}
        <p className="text-xl sm:text-2xl md:text-3xl font-light text-slate-300 tracking-tight">
          Start with one direction.
        </p>

        {/* Single Focused CTA */}
        <div className="pt-4 flex justify-center">
          <button
            onClick={() => navigateTo('discovery')}
            className="px-8 py-4 sm:px-10 sm:py-5 rounded-2xl bg-blue-600 hover:bg-blue-500 text-white font-bold text-base sm:text-lg shadow-xl shadow-blue-600/25 transition-all duration-200 flex items-center gap-3 group cursor-pointer"
          >
            <span>Start Career Discovery</span>
            <span className="transition-transform duration-200 group-hover:translate-x-1">→</span>
          </button>
        </div>

      </div>
    </section>
  );
};
