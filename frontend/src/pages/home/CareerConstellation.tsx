import React, { useState } from 'react';
import { Sparkles, Clock, Compass, Target, ArrowRight } from 'lucide-react';

interface ConstellationNode {
  id: string;
  label: string;
  sublabel: string;
  cx: number;
  cy: number;
  r: number;
  branch: 'core' | 'ai' | 'target' | 'software' | 'systems';
  role: string;
  signal?: {
    type: 'fit' | 'gap' | 'pace' | 'plan';
    text: string;
    offsetX: number;
    offsetY: number;
  };
}

const CONSTELLATION_NODES: ConstellationNode[] = [
  {
    id: 'you',
    label: 'YOU',
    sublabel: 'Current Starting Point',
    cx: 70,
    cy: 160,
    r: 10,
    branch: 'core',
    role: 'You are here · Interests & baseline abilities'
  },
  {
    id: 'ai-data',
    label: 'AI & DATA',
    sublabel: 'Explored Domain',
    cx: 175,
    cy: 80,
    r: 8,
    branch: 'ai',
    role: 'Domain exploration: Predictive analytics & neural networks',
    signal: {
      type: 'fit',
      text: 'Strong Fit',
      offsetX: 160,
      offsetY: 42
    }
  },
  {
    id: 'ml',
    label: 'MACHINE LEARNING',
    sublabel: 'Specialization',
    cx: 295,
    cy: 65,
    r: 7,
    branch: 'ai',
    role: 'Deep specialization in model architecture & tuning',
    signal: {
      type: 'gap',
      text: 'Python 2 → 4',
      offsetX: 280,
      offsetY: 30
    }
  },
  {
    id: 'software',
    label: 'SOFTWARE',
    sublabel: 'Foundation',
    cx: 190,
    cy: 220,
    r: 7,
    branch: 'software',
    role: 'Core software engineering & system foundations',
    signal: {
      type: 'gap',
      text: 'Priority Gap',
      offsetX: 170,
      offsetY: 250
    }
  },
  {
    id: 'target',
    label: 'YOUR TARGET',
    sublabel: 'AI Solutions Engineer',
    cx: 340,
    cy: 180,
    r: 11,
    branch: 'target',
    role: 'Chosen destination: Bridges enterprise systems with AI pipelines',
    signal: {
      type: 'plan',
      text: '6 Month Path',
      offsetX: 320,
      offsetY: 218
    }
  },
  {
    id: 'systems',
    label: 'SYSTEMS',
    sublabel: 'Distributed Cloud',
    cx: 110,
    cy: 60,
    r: 5,
    branch: 'systems',
    role: 'Distributed systems & resilient cloud architecture'
  }
];

export const CareerConstellation: React.FC = () => {
  const [activeNodeId, setActiveNodeId] = useState<string>('target');
  const activeNode = CONSTELLATION_NODES.find(n => n.id === activeNodeId) || CONSTELLATION_NODES[4];

  return (
    <div className="relative w-full max-w-xl mx-auto select-none">
      {/* Background celestial glow wash */}
      <div className="absolute -inset-4 bg-gradient-to-tr from-blue-600/20 via-sky-500/15 to-emerald-400/15 rounded-3xl blur-3xl opacity-70 pointer-events-none" />

      {/* Main Constellation Map Container */}
      <div className="relative rounded-3xl bg-slate-950/85 border border-slate-800/90 p-5 sm:p-7 backdrop-blur-2xl shadow-2xl overflow-hidden">
        
        {/* Subtle celestial stars pattern */}
        <div 
          className="absolute inset-0 opacity-20 pointer-events-none"
          style={{
            backgroundImage: `radial-gradient(circle at 1px 1px, #38bdf8 1px, transparent 0)`,
            backgroundSize: '28px 28px'
          }}
        />

        {/* Ambient Top Bar */}
        <div className="relative z-10 flex items-center justify-between border-b border-slate-800/80 pb-3 mb-2 text-xs">
          <div className="flex items-center gap-2">
            <span className="w-2 h-2 rounded-full bg-sky-400 animate-pulse" />
            <span className="font-semibold text-slate-300 tracking-wide text-[11px] uppercase">
              Career Constellation
            </span>
          </div>
          <span className="text-[11px] font-mono text-sky-400/90 bg-sky-950/60 border border-sky-800/50 px-2.5 py-0.5 rounded-full">
            Interactive Map
          </span>
        </div>

        {/* Constellation Canvas */}
        <div className="relative w-full h-72 sm:h-80">
          <svg 
            className="w-full h-full overflow-visible" 
            viewBox="0 0 420 300" 
            fill="none"
            role="img"
            aria-label="Interactive Career Constellation visual showing paths from YOU to YOUR TARGET"
          >
            <defs>
              {/* Primary luminous trajectory gradient */}
              <linearGradient id="constellationPrimaryPath" x1="0%" y1="60%" x2="100%" y2="40%">
                <stop offset="0%" stopColor="#38bdf8" stopOpacity="0.8" />
                <stop offset="50%" stopColor="#60a5fa" stopOpacity="0.95" />
                <stop offset="100%" stopColor="#34d399" stopOpacity="1" />
              </linearGradient>

              {/* Faint alternative celestial lines */}
              <linearGradient id="faintCelestialLine" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stopColor="#94a3b8" stopOpacity="0.3" />
                <stop offset="100%" stopColor="#475569" stopOpacity="0.1" />
              </linearGradient>

              {/* Glow filter */}
              <filter id="starGlow" x="-30%" y="-30%" width="160%" height="160%">
                <feGaussianBlur stdDeviation="3.5" result="blur" />
                <feComposite in="SourceGraphic" in2="blur" operator="over" />
              </filter>
            </defs>

            {/* Background Faint Star Field */}
            {[
              { cx: 30, cy: 40, r: 1.5, o: 0.3 },
              { cx: 230, cy: 30, r: 1, o: 0.4 },
              { cx: 370, cy: 50, r: 1.5, o: 0.35 },
              { cx: 390, cy: 260, r: 1, o: 0.3 },
              { cx: 40, cy: 270, r: 1.5, o: 0.4 },
              { cx: 250, cy: 280, r: 1, o: 0.3 },
              { cx: 330, cy: 120, r: 1.5, o: 0.25 }
            ].map((star, i) => (
              <circle key={i} cx={star.cx} cy={star.cy} r={star.r} fill="#94a3b8" opacity={star.o} />
            ))}

            {/* Faint Branching Constellation Lines */}
            {/* YOU -> SYSTEMS */}
            <line x1="70" y1="160" x2="110" y2="60" stroke="url(#faintCelestialLine)" strokeWidth="1" strokeDasharray="3 3" />
            {/* SYSTEMS -> AI & DATA */}
            <line x1="110" y1="60" x2="175" y2="80" stroke="url(#faintCelestialLine)" strokeWidth="1" strokeDasharray="3 3" />
            {/* AI & DATA -> SOFTWARE */}
            <line x1="175" y1="80" x2="190" y2="220" stroke="url(#faintCelestialLine)" strokeWidth="1" strokeDasharray="3 3" />
            {/* ML -> TARGET */}
            <line x1="295" y1="65" x2="340" y2="180" stroke="url(#faintCelestialLine)" strokeWidth="1.2" strokeDasharray="4 4" />

            {/* HIGHLIGHTED ACTIVE CONSTELLATION PATH */}
            {/* YOU -> AI & DATA */}
            <path
              d="M 70 160 C 110 160, 130 95, 175 80"
              stroke="url(#constellationPrimaryPath)"
              strokeWidth={activeNodeId === 'ai-data' || activeNodeId === 'ml' ? '3.5' : '2'}
              strokeLinecap="round"
              filter="url(#starGlow)"
              className="transition-all duration-300"
            />

            {/* AI & DATA -> ML */}
            <path
              d="M 175 80 C 220 70, 250 65, 295 65"
              stroke="url(#constellationPrimaryPath)"
              strokeWidth={activeNodeId === 'ml' ? '3.5' : '2'}
              strokeLinecap="round"
              filter="url(#starGlow)"
              className="transition-all duration-300"
            />

            {/* YOU -> SOFTWARE */}
            <path
              d="M 70 160 C 105 170, 140 215, 190 220"
              stroke="url(#constellationPrimaryPath)"
              strokeWidth={activeNodeId === 'software' || activeNodeId === 'target' ? '3' : '2'}
              strokeLinecap="round"
              filter="url(#starGlow)"
              className="transition-all duration-300"
            />

            {/* SOFTWARE -> TARGET */}
            <path
              d="M 190 220 C 240 225, 290 200, 340 180"
              stroke="url(#constellationPrimaryPath)"
              strokeWidth={activeNodeId === 'target' ? '3.5' : '2.5'}
              strokeLinecap="round"
              filter="url(#starGlow)"
              className="transition-all duration-300"
            />

            {/* Moving light beacon along the path to target */}
            <circle r="3.5" fill="#38bdf8" filter="url(#starGlow)">
              <animateMotion
                path="M 70 160 C 105 170, 140 215, 190 220 C 240 225, 290 200, 340 180"
                dur="5s"
                repeatCount="indefinite"
              />
            </circle>

            {/* Constellation Star Nodes */}
            {CONSTELLATION_NODES.map((node) => {
              const isSelected = activeNodeId === node.id;
              const isYou = node.id === 'you';
              const isTarget = node.id === 'target';

              return (
                <g
                  key={node.id}
                  className="cursor-pointer group"
                  onClick={() => setActiveNodeId(node.id)}
                  tabIndex={0}
                  role="button"
                  aria-label={`${node.label}: ${node.role}`}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      setActiveNodeId(node.id);
                    }
                  }}
                >
                  {/* Outer pulsating halo on selected node */}
                  {isSelected && (
                    <circle
                      cx={node.cx}
                      cy={node.cy}
                      r={node.r + 9}
                      fill="none"
                      stroke={isTarget ? '#34d399' : '#38bdf8'}
                      strokeWidth="1.5"
                      opacity="0.6"
                      className="animate-ping"
                    />
                  )}

                  {/* Gentle focus aura */}
                  <circle
                    cx={node.cx}
                    cy={node.cy}
                    r={node.r + 5}
                    fill={isTarget ? '#10b981' : isYou ? '#38bdf8' : '#60a5fa'}
                    opacity={isSelected ? 0.25 : 0.08}
                    filter="url(#starGlow)"
                  />

                  {/* Main star sphere */}
                  <circle
                    cx={node.cx}
                    cy={node.cy}
                    r={node.r}
                    fill={isSelected ? (isTarget ? '#059669' : '#0284c7') : '#0f172a'}
                    stroke={isSelected ? (isTarget ? '#34d399' : '#38bdf8') : '#64748b'}
                    strokeWidth={isSelected ? '2.5' : '1.5'}
                    className="transition-all duration-300"
                  />

                  {/* Inner star nucleus */}
                  <circle
                    cx={node.cx}
                    cy={node.cy}
                    r={node.r * 0.4}
                    fill={isSelected ? '#ffffff' : '#cbd5e1'}
                  />

                  {/* Text Label next to node */}
                  <text
                    x={node.cx}
                    y={node.cy + node.r + 13}
                    textAnchor="middle"
                    className={`text-[10px] font-bold tracking-wider transition-colors ${
                      isSelected
                        ? isTarget ? 'fill-emerald-300 font-extrabold' : 'fill-sky-300 font-extrabold'
                        : 'fill-slate-400 group-hover:fill-slate-200'
                    }`}
                  >
                    {node.label}
                  </text>
                </g>
              );
            })}
          </svg>

          {/* Floating Product Signals (Ethereal signal chips attached to journey) */}
          
          {/* Signal 1: Strong Fit */}
          <button
            onClick={() => setActiveNodeId('ai-data')}
            className={`absolute top-[18%] left-[45%] transform -translate-x-1/2 -translate-y-1/2 px-2.5 py-1 rounded-full text-[11px] font-medium transition-all duration-300 cursor-pointer backdrop-blur-md flex items-center gap-1.5 ${
              activeNodeId === 'ai-data'
                ? 'bg-sky-500/20 text-sky-200 border border-sky-400/60 shadow-lg shadow-sky-500/20 ring-1 ring-sky-400/40 scale-105'
                : 'bg-slate-900/70 text-slate-300 border border-slate-700/60 hover:border-slate-500'
            }`}
          >
            <Sparkles className="w-3 h-3 text-sky-300" />
            <span>Strong Fit</span>
          </button>

          {/* Signal 2: Python 2 -> 4 */}
          <button
            onClick={() => setActiveNodeId('ml')}
            className={`absolute top-[12%] right-[10%] transform -translate-y-1/2 px-2.5 py-1 rounded-full text-[11px] font-mono font-medium transition-all duration-300 cursor-pointer backdrop-blur-md ${
              activeNodeId === 'ml'
                ? 'bg-amber-500/20 text-amber-200 border border-amber-400/60 shadow-lg shadow-amber-500/20 ring-1 ring-amber-400/40 scale-105'
                : 'bg-slate-900/70 text-amber-300/80 border border-slate-700/60 hover:border-slate-500'
            }`}
          >
            Python 2 → 4
          </button>

          {/* Signal 3: Priority Gap */}
          <button
            onClick={() => setActiveNodeId('software')}
            className={`absolute bottom-[16%] left-[46%] transform -translate-x-1/2 px-2 py-0.5 rounded-full text-[10px] font-medium transition-all duration-300 cursor-pointer backdrop-blur-md hidden sm:flex items-center gap-1 ${
              activeNodeId === 'software'
                ? 'bg-rose-500/20 text-rose-200 border border-rose-400/60 shadow-lg shadow-rose-500/20 ring-1 ring-rose-400/40 scale-105'
                : 'bg-slate-900/70 text-slate-400 border border-slate-700/60 hover:border-slate-500'
            }`}
          >
            <span className="w-1.5 h-1.5 rounded-full bg-rose-400" />
            <span>Priority Gap</span>
          </button>

          {/* Signal 4: 6 Month Path */}
          <button
            onClick={() => setActiveNodeId('target')}
            className={`absolute bottom-[12%] right-[6%] px-2.5 py-1 rounded-full text-[11px] font-medium transition-all duration-300 cursor-pointer backdrop-blur-md flex items-center gap-1.5 ${
              activeNodeId === 'target'
                ? 'bg-emerald-500/20 text-emerald-200 border border-emerald-400/60 shadow-lg shadow-emerald-500/20 ring-1 ring-emerald-400/40 scale-105'
                : 'bg-slate-900/70 text-emerald-300/80 border border-slate-700/60 hover:border-slate-500'
            }`}
          >
            <Clock className="w-3 h-3 text-emerald-400" />
            <span>6 Month Path</span>
          </button>

          {/* Signal 5: 8 hrs/week */}
          <div className="absolute top-[48%] right-[4%] text-[10px] font-mono text-slate-400 bg-slate-900/60 border border-slate-800/80 px-2 py-0.5 rounded-md backdrop-blur-md hidden sm:block">
            8 hrs/week
          </div>

        </div>

        {/* Human Narrative Detail Footer */}
        <div className="relative z-10 mt-3 p-3.5 sm:p-4 rounded-2xl bg-slate-900/90 border border-slate-800/80 flex items-center justify-between gap-3">
          <div className="space-y-0.5">
            <div className="flex items-center gap-2">
              <span className="text-[10px] font-mono uppercase text-sky-400 tracking-wider">
                Focus Node
              </span>
              <span className="text-xs font-bold text-white">
                {activeNode.label}
              </span>
              <span className="text-[10px] font-medium text-slate-400">
                · {activeNode.sublabel}
              </span>
            </div>
            <p className="text-xs text-slate-300 font-normal">
              {activeNode.role}
            </p>
          </div>

          <div className="flex items-center gap-1.5 shrink-0">
            {CONSTELLATION_NODES.map(n => (
              <button
                key={n.id}
                onClick={() => setActiveNodeId(n.id)}
                aria-label={`Inspect ${n.label}`}
                className={`w-2 h-2 rounded-full transition-all cursor-pointer ${
                  activeNodeId === n.id ? 'w-4 bg-sky-400' : 'bg-slate-700 hover:bg-slate-500'
                }`}
              />
            ))}
          </div>
        </div>

      </div>
    </div>
  );
};
