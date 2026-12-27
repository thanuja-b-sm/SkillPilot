import React, { useState } from 'react';
import { Target, Sparkles, CheckCircle2, ChevronRight, Compass } from 'lucide-react';

interface RoadmapNode {
  id: string;
  step: string;
  phase: string;
  concept: string;
  description: string;
  highlight: string;
  cx: number;
  cy: number;
}

const ROADMAP_NODES: RoadmapNode[] = [
  {
    id: 'foundation',
    step: '01',
    phase: 'FOUNDATION',
    concept: 'LEARN',
    description: 'Core prerequisites, theoretical models, and fundamental system concepts.',
    highlight: 'Build strong foundations without skipping essential principles.',
    cx: 80,
    cy: 280
  },
  {
    id: 'capability',
    step: '02',
    phase: 'CAPABILITY',
    concept: 'PRACTICE',
    description: 'Hands-on coding drills, applied modules, and muscle-memory mastery.',
    highlight: 'Transform passive knowledge into active fluency.',
    cx: 160,
    cy: 220
  },
  {
    id: 'apply',
    step: '03',
    phase: 'APPLY',
    concept: 'BUILD',
    description: 'System integration, end-to-end architectures, and realistic project implementations.',
    highlight: 'Connect individual skills into working end-to-end systems.',
    cx: 245,
    cy: 160
  },
  {
    id: 'validate',
    step: '04',
    phase: 'VALIDATE',
    concept: 'VALIDATE',
    description: 'Benchmark assessment, edge-case testing, and verified industry capability.',
    highlight: 'Prove readiness with concrete evidence, not guesswork.',
    cx: 330,
    cy: 100
  },
  {
    id: 'target',
    step: '05',
    phase: 'TARGET',
    concept: 'ARRIVE & EVOLVE',
    description: 'Your chosen career direction, ready to adapt as your goals expand.',
    highlight: 'A dynamic compass that evolves with your career aspirations.',
    cx: 410,
    cy: 40
  }
];

export const RoadmapStorySection: React.FC = () => {
  const [activeNodeId, setActiveNodeId] = useState<string>('target');
  const activeNode = ROADMAP_NODES.find(n => n.id === activeNodeId) || ROADMAP_NODES[4];

  return (
    <section className="w-full bg-slate-950 text-white py-24 sm:py-36 relative overflow-hidden border-t border-slate-900">
      
      {/* Deep ambient background aura */}
      <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-[700px] h-[500px] bg-blue-600/10 rounded-full blur-[160px] pointer-events-none" />

      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 relative z-10 space-y-16">
        
        {/* Section Header */}
        <div className="text-center max-w-2xl mx-auto space-y-5">
          <span className="text-xs font-bold uppercase tracking-wider text-sky-400">
            Roadmap Journey
          </span>
          <h2 className="text-3xl sm:text-4xl md:text-5xl lg:text-6xl font-black text-white tracking-tight leading-[1.06]">
            A career is not a destination.<br />
            <span className="text-transparent bg-clip-text bg-gradient-to-r from-sky-400 via-blue-300 to-emerald-400">
              It’s a direction.
            </span>
          </h2>
          <div className="space-y-1 text-slate-300 text-base sm:text-lg font-normal leading-relaxed">
            <p>Your target can change.</p>
            <p>Your progress can evolve.</p>
            <p className="text-white font-medium">Your plan should adapt with you.</p>
          </div>
        </div>

        {/* Visual Ascending Glowing Journey (NOT 5 equal boxed cards) */}
        <div className="relative max-w-4xl mx-auto bg-slate-900/70 rounded-3xl border border-slate-800/80 p-6 sm:p-10 shadow-2xl backdrop-blur-md">
          
          <div className="relative w-full h-80 sm:h-96">
            <svg 
              className="w-full h-full overflow-visible" 
              viewBox="0 0 480 320" 
              fill="none"
              role="img"
              aria-label="Ascending career roadmap journey vector"
            >
              <defs>
                <linearGradient id="roadmapAscendingPath" x1="0%" y1="100%" x2="100%" y2="0%">
                  <stop offset="0%" stopColor="#3b82f6" stopOpacity="0.5" />
                  <stop offset="35%" stopColor="#0ea5e9" stopOpacity="0.8" />
                  <stop offset="70%" stopColor="#38bdf8" stopOpacity="0.95" />
                  <stop offset="100%" stopColor="#10b981" stopOpacity="1" />
                </linearGradient>

                <filter id="roadmapGlow" x="-30%" y="-30%" width="160%" height="160%">
                  <feGaussianBlur stdDeviation="4" result="blur" />
                  <feComposite in="SourceGraphic" in2="blur" operator="over" />
                </filter>
              </defs>

              {/* Ascending glowing trajectory spine */}
              <path
                d="M 80 280 C 130 270, 130 220, 160 220 C 200 220, 210 160, 245 160 C 290 160, 290 100, 330 100 C 370 100, 370 40, 410 40"
                stroke="url(#roadmapAscendingPath)"
                strokeWidth="3.5"
                strokeLinecap="round"
                filter="url(#roadmapGlow)"
              />

              {/* Moving light pulse traveling along the ascent */}
              <circle r="4" fill="#38bdf8" filter="url(#roadmapGlow)">
                <animateMotion
                  path="M 80 280 C 130 270, 130 220, 160 220 C 200 220, 210 160, 245 160 C 290 160, 290 100, 330 100 C 370 100, 370 40, 410 40"
                  dur="6s"
                  repeatCount="indefinite"
                />
              </circle>

              {/* Milestone Nodes */}
              {ROADMAP_NODES.map((node) => {
                const isSelected = activeNodeId === node.id;
                const isApex = node.id === 'target';

                return (
                  <g 
                    key={node.id} 
                    className="cursor-pointer group"
                    onClick={() => setActiveNodeId(node.id)}
                    tabIndex={0}
                    role="button"
                    aria-label={`Milestone: ${node.phase} (${node.concept})`}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') {
                        setActiveNodeId(node.id);
                      }
                    }}
                  >
                    {/* Pulsing ring on selected node */}
                    {isSelected && (
                      <circle
                        cx={node.cx}
                        cy={node.cy}
                        r="18"
                        fill="none"
                        stroke={isApex ? '#34d399' : '#38bdf8'}
                        strokeWidth="1.5"
                        opacity="0.6"
                        className="animate-ping"
                      />
                    )}

                    {/* Node circle */}
                    <circle
                      cx={node.cx}
                      cy={node.cy}
                      r={isSelected ? "11" : "8"}
                      fill={isSelected ? (isApex ? '#059669' : '#0284c7') : '#0f172a'}
                      stroke={isSelected ? (isApex ? '#34d399' : '#38bdf8') : '#475569'}
                      strokeWidth={isSelected ? '3' : '2'}
                      className="transition-all duration-300"
                    />

                    {/* Node center point */}
                    <circle
                      cx={node.cx}
                      cy={node.cy}
                      r="3.5"
                      fill={isSelected ? '#ffffff' : '#94a3b8'}
                    />

                    {/* Phase Concept Tag Label */}
                    <text
                      x={node.cx}
                      y={node.cy + 22}
                      textAnchor="middle"
                      className={`text-[10px] font-mono tracking-wider transition-colors ${
                        isSelected 
                          ? isApex ? 'fill-emerald-300 font-extrabold' : 'fill-sky-300 font-extrabold'
                          : 'fill-slate-400 group-hover:fill-slate-200'
                      }`}
                    >
                      {node.phase}
                    </text>

                    {/* Small concept chip above node */}
                    <text
                      x={node.cx}
                      y={node.cy - 14}
                      textAnchor="middle"
                      className={`text-[9px] font-bold uppercase transition-colors ${
                        isSelected ? 'fill-white' : 'fill-slate-500'
                      }`}
                    >
                      {node.concept}
                    </text>
                  </g>
                );
              })}
            </svg>
          </div>

          {/* Dynamic Human-Centered Milestone Detail */}
          <div className="mt-4 p-5 rounded-2xl bg-slate-950/90 border border-slate-800 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="space-y-1">
              <div className="flex items-center gap-2.5">
                <span className="text-xs font-mono font-bold text-sky-400 uppercase tracking-wider">
                  Step {activeNode.step}
                </span>
                <span className="text-base font-black text-white">
                  {activeNode.phase}
                </span>
                <span className="text-[10px] font-mono font-bold px-2 py-0.5 rounded bg-slate-800 text-sky-300 border border-slate-700">
                  {activeNode.concept}
                </span>
              </div>
              <p className="text-xs text-slate-300 font-normal">
                {activeNode.description}
              </p>
              <p className="text-xs text-emerald-400 font-medium">
                {activeNode.highlight}
              </p>
            </div>

            <div className="flex items-center gap-1.5 shrink-0">
              {ROADMAP_NODES.map(n => (
                <button
                  key={n.id}
                  onClick={() => setActiveNodeId(n.id)}
                  aria-label={`View ${n.phase}`}
                  className={`w-2 h-2 rounded-full transition-all cursor-pointer ${
                    activeNodeId === n.id ? 'w-5 bg-sky-400' : 'bg-slate-700 hover:bg-slate-500'
                  }`}
                />
              ))}
            </div>
          </div>

        </div>

      </div>
    </section>
  );
};
