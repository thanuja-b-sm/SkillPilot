import React from 'react';
import { RelevantSkill } from '../../types';
import { 
  ArrowLeft, 
  ArrowRight, 
  Sparkles, 
  FolderKanban, 
  CheckCircle2, 
  Layers 
} from 'lucide-react';

interface SkillDiscoveryStepProps {
  skillsByCategory: { categoryId?: string; categoryName: string; skills: RelevantSkill[] }[];
  totalSkillsCount: number;
  onBack: () => void;
  onProceed: () => void;
}

export const SkillDiscoveryStep: React.FC<SkillDiscoveryStepProps> = ({
  skillsByCategory,
  totalSkillsCount,
  onBack,
  onProceed
}) => {
  return (
    <div className="space-y-6">
      {/* Guidance Banner */}
      <div className="bg-gradient-to-r from-blue-50/70 via-sky-50/40 to-white p-5 rounded-2xl border border-blue-100 text-xs text-slate-600 flex items-start gap-3">
        <Layers className="w-5 h-5 text-blue-600 shrink-0 mt-0.5" />
        <div>
          <p className="font-bold text-slate-900 mb-0.5">Authoritative Skill Requirements</p>
          <p>
            Based on your selected career directions, we have identified and ranked the most impactful skills. They are grouped below by category. In the next step, you will self-rate your comfort in each.
          </p>
        </div>
      </div>

      {/* Dynamic Skill Category Groups */}
      <div className="space-y-6">
        {skillsByCategory.map(group => (
          <div key={group.categoryName} className="space-y-3">
            {/* Category Header */}
            <div className="flex items-center gap-2 px-1">
              <FolderKanban className="w-4 h-4 text-blue-600" />
              <h3 className="text-sm font-bold text-slate-900">
                {group.categoryName}
              </h3>
              <span className="text-[10px] font-bold text-slate-500 bg-slate-100 px-2 py-0.5 rounded-full">
                {group.skills.length} {group.skills.length === 1 ? 'skill' : 'skills'}
              </span>
            </div>

            {/* Category Skills Grid */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3.5">
              {group.skills.map(skill => (
                <div
                  key={skill.skillId}
                  className="p-4 rounded-2xl bg-white border border-slate-200/90 shadow-2xs text-left flex flex-col justify-between space-y-3 hover:border-slate-300 transition-colors"
                >
                  <div className="space-y-1.5">
                    <div className="flex items-start justify-between gap-2">
                      <h4 className="text-sm font-bold text-slate-950">{skill.name}</h4>
                      <div className="flex items-center gap-1.5 shrink-0">
                        {skill.isEssential && (
                          <span className="text-[10px] font-bold text-amber-700 bg-amber-50 border border-amber-200 px-2 py-0.5 rounded-md">
                            Essential
                          </span>
                        )}
                        <span className="text-[10px] font-semibold text-blue-700 bg-blue-50 px-2 py-0.5 rounded-md">
                          {skill.categoryName || skill.category}
                        </span>
                      </div>
                    </div>

                    <p className="text-xs text-slate-600 leading-relaxed">
                      {skill.reason}
                    </p>

                    {skill.careerTitles.length > 0 && (
                      <div className="text-[11px] text-slate-400 font-medium pt-1">
                        Required in: <strong className="text-slate-600">{skill.careerTitles.join(', ')}</strong>
                      </div>
                    )}
                  </div>

                  <div className="pt-2.5 border-t border-slate-100 flex items-center justify-between text-xs">
                    <span className="text-[11px] text-slate-400 font-medium">
                      Target Level: <strong className="text-slate-700">L{skill.recommendedLevel}</strong>
                    </span>

                    {skill.currentLevel > 0 ? (
                      <span className="inline-flex items-center gap-1 text-[11px] font-bold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded-md border border-emerald-200">
                        <CheckCircle2 className="w-3 h-3" /> Assessed (L{skill.currentLevel})
                      </span>
                    ) : (
                      <span className="text-[11px] font-medium text-slate-400">
                        Not rated yet
                      </span>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </div>
        ))}
      </div>

      {/* Action Footer */}
      <div className="pt-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-t border-slate-200/80">
        <button
          onClick={onBack}
          className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
        >
          <ArrowLeft className="w-4 h-4" />
          <span>Adjust Career Directions</span>
        </button>

        <div className="flex items-center gap-4">
          <span className="text-xs text-slate-500 hidden sm:inline">
            <strong className="text-slate-800">{totalSkillsCount}</strong> skills identified
          </span>

          <button
            onClick={onProceed}
            className="px-6 py-2.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-xs transition-colors flex items-center justify-center gap-2 cursor-pointer"
          >
            <span>Begin Skill Self-Assessment</span>
            <ArrowRight className="w-4 h-4" />
          </button>
        </div>
      </div>
    </div>
  );
};
