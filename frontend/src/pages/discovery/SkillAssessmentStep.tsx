import React from 'react';
import { RelevantSkill } from '../../types';
import { 
  ArrowLeft, 
  ArrowRight, 
  CheckCircle2, 
  Sparkles, 
  Sliders,
  Check
} from 'lucide-react';

interface SkillAssessmentStepProps {
  relevantSkills: RelevantSkill[];
  skillRatings: Record<string, number>;
  activeSkillIndex: number;
  onRateSkill: (skillId: string, level: number) => void;
  onSelectSkillIndex: (index: number) => void;
  onBack: () => void;
  onProceedToCareerAssessment: () => void;
}

const HUMAN_SKILL_LEVELS = [
  { level: 0, title: 'Unfamiliar', desc: 'No experience or exposure to this skill yet.' },
  { level: 1, title: 'Novice', desc: 'Basic conceptual understanding, need step-by-step guidance.' },
  { level: 2, title: 'Developing', desc: 'Can handle routine tasks with mentorship or documentation.' },
  { level: 3, title: 'Proficient', desc: 'Can execute independently and deliver reliable work.' },
  { level: 4, title: 'Advanced', desc: 'Deep domain competence, troubleshooting complex problems.' },
  { level: 5, title: 'Expert', desc: 'Authoritative mastery, architectural design, and mentoring.' }
];

export const SkillAssessmentStep: React.FC<SkillAssessmentStepProps> = ({
  relevantSkills,
  skillRatings,
  activeSkillIndex,
  onRateSkill,
  onSelectSkillIndex,
  onBack,
  onProceedToCareerAssessment
}) => {
  const currentSkill = relevantSkills[activeSkillIndex];
  if (!currentSkill) return null;

  const currentRating = skillRatings[currentSkill.skillId] || 0;
  const totalSkills = relevantSkills.length;
  const assessedCount = Object.keys(skillRatings).filter(id => (skillRatings[id] || 0) > 0).length;

  return (
    <div className="space-y-6">
      {/* Guidance Header */}
      <div className="bg-gradient-to-r from-blue-50/70 via-indigo-50/40 to-white p-5 rounded-2xl border border-blue-100 text-xs text-slate-600 flex items-start justify-between gap-4">
        <div className="flex items-start gap-3">
          <Sliders className="w-5 h-5 text-blue-600 shrink-0 mt-0.5" />
          <div>
            <p className="font-bold text-slate-900 mb-0.5">Rate Your Competencies</p>
            <p>
              Select your current comfort level for each skill below. Be honest — this directly powers accurate gap analysis and custom learning roadmaps.
            </p>
          </div>
        </div>
        <div className="text-right shrink-0">
          <span className="text-[11px] font-semibold text-slate-500 block">Progress</span>
          <span className="text-xs font-bold text-blue-700">
            {activeSkillIndex + 1} of {totalSkills}
          </span>
        </div>
      </div>

      {/* Horizontal Skill Carousel / Tab Pill Selector */}
      <div className="flex items-center gap-1.5 overflow-x-auto pb-2 scrollbar-none text-left">
        {relevantSkills.map((s, idx) => {
          const isRated = (skillRatings[s.skillId] || 0) > 0;
          const isCurrent = idx === activeSkillIndex;

          return (
            <button
              key={s.skillId}
              onClick={() => onSelectSkillIndex(idx)}
              className={`px-3 py-1.5 rounded-xl text-xs font-bold whitespace-nowrap transition-all flex items-center gap-1.5 cursor-pointer shrink-0 ${
                isCurrent
                  ? 'bg-blue-600 text-white shadow-xs'
                  : isRated
                  ? 'bg-emerald-50 text-emerald-800 border border-emerald-200 hover:bg-emerald-100'
                  : 'bg-white text-slate-600 border border-slate-200 hover:bg-slate-50'
              }`}
            >
              {isRated ? (
                <Check className="w-3 h-3" />
              ) : (
                <span className="w-1.5 h-1.5 rounded-full bg-slate-300" />
              )}
              <span>{s.name}</span>
            </button>
          );
        })}
      </div>

      {/* Focused Skill Question Card */}
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-slate-200/90 shadow-md space-y-6 text-left">
        {/* Card Header */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-4 border-b border-slate-100">
          <div>
            <div className="flex items-center gap-2">
              <span className="text-[10px] font-bold text-slate-500 bg-slate-100 px-2 py-0.5 rounded-md uppercase">
                Skill {activeSkillIndex + 1} of {totalSkills}
              </span>
              <span className="text-[10px] font-semibold text-blue-600 bg-blue-50 px-2 py-0.5 rounded-md">
                {currentSkill.categoryName || currentSkill.category}
              </span>
              {currentSkill.isEssential && (
                <span className="text-[10px] font-bold text-amber-700 bg-amber-50 px-2 py-0.5 rounded-md border border-amber-200">
                  Essential
                </span>
              )}
            </div>
            <h2 className="text-xl font-extrabold text-slate-950 mt-1">
              How comfortable are you with {currentSkill.name}?
            </h2>
          </div>

          <div className="text-right">
            <span className="text-xs text-slate-400 font-medium block">
              Required for:
            </span>
            <span 
              className="text-xs font-bold text-slate-700 truncate max-w-[220px] block" 
              title={currentSkill.careerTitles.join(', ')}
            >
              {currentSkill.careerTitles.join(', ')}
            </span>
          </div>
        </div>

        {/* Human Level Options Grid */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          {HUMAN_SKILL_LEVELS.map(item => {
            const isSelected = currentRating === item.level;
            return (
              <div
                key={item.level}
                onClick={() => onRateSkill(currentSkill.skillId, item.level)}
                onKeyDown={e => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    onRateSkill(currentSkill.skillId, item.level);
                  }
                }}
                tabIndex={0}
                role="radio"
                aria-checked={isSelected}
                className={`p-4 rounded-2xl border cursor-pointer select-none transition-all flex items-start gap-3 outline-none focus:ring-2 focus:ring-blue-500 ${
                  isSelected
                    ? 'bg-blue-50/70 border-blue-600 shadow-xs ring-1 ring-blue-600/30'
                    : 'bg-white border-slate-200 hover:bg-slate-50 hover:border-slate-300'
                }`}
              >
                <div className={`w-7 h-7 rounded-xl flex items-center justify-center font-extrabold text-xs shrink-0 transition-colors ${
                  isSelected
                    ? 'bg-blue-600 text-white'
                    : 'bg-slate-100 text-slate-600'
                }`}>
                  {item.level}
                </div>

                <div className="space-y-0.5">
                  <h4 className="text-xs font-bold text-slate-950">{item.title}</h4>
                  <p className="text-[11px] text-slate-500 leading-normal">{item.desc}</p>
                </div>
              </div>
            );
          })}
        </div>

        {/* Navigation Buttons */}
        <div className="pt-4 border-t border-slate-100 flex items-center justify-between">
          <button
            onClick={() => {
              if (activeSkillIndex > 0) {
                onSelectSkillIndex(activeSkillIndex - 1);
              } else {
                onBack();
              }
            }}
            className="px-4 py-2 rounded-xl text-xs font-bold text-slate-700 bg-slate-100 hover:bg-slate-200 flex items-center gap-1.5 transition-colors cursor-pointer"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            <span>{activeSkillIndex === 0 ? 'Back to Skills' : 'Previous Skill'}</span>
          </button>

          {activeSkillIndex < totalSkills - 1 ? (
            <button
              onClick={() => onSelectSkillIndex(activeSkillIndex + 1)}
              className="px-4 py-2 bg-slate-900 hover:bg-slate-800 text-white rounded-xl text-xs font-bold flex items-center gap-1.5 transition-colors cursor-pointer shadow-xs"
            >
              <span>Next Skill</span>
              <ArrowRight className="w-3.5 h-3.5" />
            </button>
          ) : (
            <button
              onClick={onProceedToCareerAssessment}
              className="px-6 py-2.5 bg-blue-600 hover:bg-blue-700 text-white rounded-xl text-xs font-bold flex items-center gap-2 transition-colors cursor-pointer shadow-xs"
            >
              <span>Proceed to Career Assessment</span>
              <ArrowRight className="w-4 h-4" />
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
