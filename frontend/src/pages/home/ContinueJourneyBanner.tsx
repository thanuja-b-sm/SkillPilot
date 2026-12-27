import React, { useEffect, useState } from 'react';
import { useApp } from '../../context/AppContext';
import { roadmapApi } from '../../services/api';
import { CareerRoadmap } from '../../types';
import { ArrowRight, Compass, Target } from 'lucide-react';
import { useTargetCareer } from '../../features/target/useTargetCareer';

export const ContinueJourneyBanner: React.FC = () => {
  const { userProfile, userRole, token, navigateTo } = useApp();
  const { selectedTargetCareer } = useTargetCareer();
  const [roadmap, setRoadmap] = useState<CareerRoadmap | null>(null);


  const isAuthenticated = userRole !== 'guest' && Boolean(token);

  useEffect(() => {
    let isMounted = true;
    if (!isAuthenticated) return;

    roadmapApi.get()
      .then(data => {
        if (isMounted) setRoadmap(data);
      })
      .catch(() => {
        if (isMounted) setRoadmap(null);
      });

    return () => {
      isMounted = false;
    };
  }, [isAuthenticated]);

  if (!isAuthenticated) return null;

  // Determine current focus task or milestone from real data
  const currentWeekTasks = roadmap?.phases
    ?.flatMap(p => p.milestones)
    ?.flatMap(m => m.tasks)
    ?.filter(t => t.plannedWeek === (roadmap.currentCalendarWeek || 1)) || [];

  const topTask = currentWeekTasks.find(t => t.status !== 'COMPLETED') || currentWeekTasks[0];
  const activeMilestone = roadmap?.phases
    ?.flatMap(p => p.milestones)
    ?.find(m => m.status !== 'COMPLETED');

  const targetTitle = roadmap?.careerTitle || selectedTargetCareer?.title || 'Not selected yet';
  const currentFocus = topTask?.title || activeMilestone?.title || 'Review Your Directions';

  return (
    <div className="w-full bg-slate-950 border-b border-slate-800/80 py-3.5 px-4 sm:px-6 lg:px-8">
      <div className="max-w-7xl mx-auto flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs">
        
        {/* User context */}
        <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-slate-300">
          <div className="flex items-center gap-2">
            <span className="w-2 h-2 rounded-full bg-emerald-400" />
            <span className="font-semibold text-white">Welcome back, {userProfile.name}.</span>
          </div>

          <div className="flex items-center gap-1.5 text-slate-400">
            <span>Target:</span>
            <span className="font-semibold text-white">{targetTitle}</span>
          </div>

          <div className="flex items-center gap-1.5 text-slate-400">
            <span>Focus:</span>
            <span className="font-semibold text-sky-400">{currentFocus}</span>
          </div>
        </div>

        {/* Compact CTA */}
        <button
          onClick={() => navigateTo(roadmap ? 'roadmap' : selectedTargetCareer ? 'roadmap' : 'discovery')}
          className="self-start sm:self-center px-4 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-500 text-white font-bold text-xs shadow-xs transition-colors flex items-center gap-1.5 cursor-pointer"
        >
          <span>Continue My Journey</span>
          <ArrowRight className="w-3.5 h-3.5" />
        </button>

      </div>
    </div>
  );
};
