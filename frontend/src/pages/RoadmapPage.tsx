import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useApp } from '../context/AppContext';
import { 
  Map, 
  CheckCircle2, 
  Clock, 
  Sparkles, 
  ArrowRight,
  ShieldCheck,
  Loader2,
  RefreshCw,
  Calendar,
  AlertTriangle,
  Edit3,
  Award,
  ChevronDown,
  ChevronUp,
  BookOpen,
  Code,
  Wrench,
  Check,
  MoveRight,
  TrendingUp,
  Target,
  Layers,
  Info,
  Sliders,
  X
} from 'lucide-react';
import { 
  CareerRoadmap, 
  RoadmapPhase, 
  RoadmapMilestone, 
  RoadmapTask 
} from '../types';
import { roadmapApi } from '../services/api';
import { LearningResourcesModal } from '../components/LearningResourcesModal';
import { aiApi, AiStructuredResponse } from '../api/ai.api';
import { AiExplanationModal } from '../components/AiExplanationModal';
import { analytics } from '../services/analytics.service';

import { useTargetCareer } from '../features/target/useTargetCareer';

export const RoadmapPage: React.FC = () => {
  const { 
    navigateTo,
    userRole,
    showToast,
    userProfile
  } = useApp();
  const { selectedTargetCareer } = useTargetCareer();

  // AI Grounded Roadmap Explanation State
  const [aiModalOpen, setAiModalOpen] = useState(false);
  const [aiLoading, setAiLoading] = useState(false);
  const [aiData, setAiData] = useState<AiStructuredResponse | null>(null);
  const [aiError, setAiError] = useState<string | null>(null);

  const triggerRoadmapAiExplanation = async () => {
    setAiModalOpen(true);
    setAiLoading(true);
    setAiError(null);
    setAiData(null);
    try {
      const res = await aiApi.explainRoadmap();
      setAiData(res);
    } catch (err: any) {
      setAiError(err?.message || 'Failed to generate grounded roadmap explanation');
    } finally {
      setAiLoading(false);
    }
  };

  // Primary server state
  const [roadmap, setRoadmap] = useState<CareerRoadmap | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isOperating, setIsOperating] = useState<boolean>(false);
  const [loadError, setLoadError] = useState<string | null>(null);

  // Generation & preferences config
  const [selectedDuration, setSelectedDuration] = useState<3 | 6 | 12>(6);
  const [selectedWeeklyHours, setSelectedWeeklyHours] = useState<number>(8);
  const [selectedDesiredLevel, setSelectedDesiredLevel] = useState<'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED' | 'VERY_ADVANCED'>('INTERMEDIATE');
  const [personalInstructions, setPersonalInstructions] = useState<string>('');
  const [configuredBufferRatio, setConfiguredBufferRatio] = useState<number>(0.85);
  const [bufferConfigLoaded, setBufferConfigLoaded] = useState<boolean>(false);
  const [isGenerating, setIsGenerating] = useState<boolean>(false);

  // UI view state
  const [activeWeekFilter, setActiveWeekFilter] = useState<'this_week' | 'next_week' | 'later' | 'all'>('this_week');
  const [expandedPhases, setExpandedPhases] = useState<Record<string, boolean>>({});
  const [expandedMilestones, setExpandedMilestones] = useState<Record<string, boolean>>({});
  const [isRegenModalOpen, setIsRegenModalOpen] = useState<boolean>(false);
  const [taskNoteModal, setTaskNoteModal] = useState<{ taskId: string; taskTitle: string; note: string } | null>(null);
  const [taskMoveModal, setTaskMoveModal] = useState<{ taskId: string; taskTitle: string; currentWeek: number } | null>(null);
  const [taskSkipModal, setTaskSkipModal] = useState<{ taskId: string; taskTitle: string; reason: string } | null>(null);
  const [taskDeferModal, setTaskDeferModal] = useState<{ taskId: string; taskTitle: string; currentWeek: number; deferWeeks: number; reason: string } | null>(null);
  const [moveWeekInput, setMoveWeekInput] = useState<number>(1);
  const [activeResourceModal, setActiveResourceModal] = useState<{ taskId: string; taskTitle: string } | null>(null);
  const [isHistoryOpen, setIsHistoryOpen] = useState<boolean>(false);
  const [roadmapHistory, setRoadmapHistory] = useState<CareerRoadmap[]>([]);
  const [isLoadingHistory, setIsLoadingHistory] = useState<boolean>(false);
  const [historyError, setHistoryError] = useState<string | null>(null);

  useEffect(() => {
    if (!isHistoryOpen) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setIsHistoryOpen(false);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [isHistoryOpen]);

  const openHistoryModal = async () => {
    setIsHistoryOpen(true);
    setIsLoadingHistory(true);
    setHistoryError(null);
    try {
      const data = await roadmapApi.getHistory();
      setRoadmapHistory(data || []);
    } catch (err) {
      setHistoryError(err instanceof Error ? err.message : 'Could not load roadmap history.');
    } finally {
      setIsLoadingHistory(false);
    }
  };

  // Load authoritative roadmap from backend API
  const fetchRoadmap = useCallback(async () => {
    if (userRole === 'guest') {
      setIsLoading(false);
      return;
    }

    setIsLoading(true);
    setLoadError(null);
    try {
      analytics.pageView('roadmap');
      const data = await roadmapApi.get();
      setRoadmap(data);
      if (data) {
        analytics.roadmapView(data.id, data.careerId, data.progressPercentage);
        setSelectedDuration((data.durationMonths as (3 | 6 | 12)) || 6);
        setSelectedWeeklyHours(data.weeklyHours || 8);
        // Expand first phase by default
        if (data.phases && data.phases.length > 0) {
          setExpandedPhases({ [data.phases[0].id]: true });
          if (data.phases[0].milestones && data.phases[0].milestones.length > 0) {
            setExpandedMilestones({ [data.phases[0].milestones[0].id]: true });
          }
        }
      }
    } catch (err) {
      // 404 means no roadmap exists yet for this user
      setRoadmap(null);
    } finally {
      setIsLoading(false);
    }
  }, [userRole]);

  useEffect(() => {
    fetchRoadmap();
  }, [fetchRoadmap]);

  // Load server-configured default capacity buffer ratio for accurate pre-generation previews
  useEffect(() => {
    if (userRole === 'guest') return;
    let active = true;
    roadmapApi.getConfig()
      .then(cfg => {
        if (active && typeof cfg?.capacityBufferRatio === 'number') {
          setConfiguredBufferRatio(cfg.capacityBufferRatio);
          setBufferConfigLoaded(true);
        }
      })
      .catch(() => {
        if (active) setBufferConfigLoaded(false);
      });
    return () => { active = false; };
  }, [userRole]);

  // Generate roadmap action
  const handleGenerate = async (
    duration: number,
    weeklyHours: number,
    desiredLevel?: string,
    instructions?: string
  ) => {
    if (!selectedTargetCareer) {
      showToast('Please select your target career first.', 'warning');
      navigateTo('target');
      return;
    }

    setIsGenerating(true);
    try {
      const generated = await roadmapApi.generate(
        duration,
        weeklyHours,
        undefined,
        desiredLevel || selectedDesiredLevel,
        instructions !== undefined ? instructions : personalInstructions
      );
      setRoadmap(generated);
      setIsRegenModalOpen(false);
      showToast(`${duration}-month personalized roadmap created!`, 'success');
      if (generated.phases && generated.phases.length > 0) {
        setExpandedPhases({ [generated.phases[0].id]: true });
      }
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to generate roadmap.', 'error');
    } finally {
      setIsGenerating(false);
    }
  };

  // Toggle task completion with instant DB persistence
  const handleToggleTask = async (task: RoadmapTask) => {
    if (!roadmap || isOperating) return;
    const isCompleted = task.status === 'COMPLETED';
    setIsOperating(true);

    try {
      const updated = await roadmapApi.completeTask(task.id, !isCompleted);
      setRoadmap(updated);
      showToast(
        !isCompleted 
          ? `Completed "${task.title}"!` 
          : `Reopened "${task.title}".`,
        'success'
      );
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to update task status.', 'error');
    } finally {
      setIsOperating(false);
    }
  };

  // Move task to another week
  const handleMoveTask = async (taskId: string, targetWeek: number) => {
    if (!roadmap || isOperating) return;
    setIsOperating(true);

    try {
      const updated = await roadmapApi.moveTask(taskId, targetWeek);
      setRoadmap(updated);
      setTaskMoveModal(null);
      showToast(`Task rescheduled to Week ${targetWeek}.`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to reschedule task.', 'error');
    } finally {
      setIsOperating(false);
    }
  };

  // Save note on a task
  const handleSaveNote = async () => {
    if (!roadmap || !taskNoteModal || isOperating) return;
    setIsOperating(true);

    try {
      const updated = await roadmapApi.addNoteToTask(taskNoteModal.taskId, taskNoteModal.note);
      setRoadmap(updated);
      setTaskNoteModal(null);
      showToast('Learning note saved.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to save note.', 'error');
    } finally {
      setIsOperating(false);
    }
  };

  // Skip task action
  const handleSkipTask = async () => {
    if (!roadmap || !taskSkipModal || isOperating) return;
    setIsOperating(true);
    try {
      const updated = await roadmapApi.skipTask(taskSkipModal.taskId, taskSkipModal.reason);
      setRoadmap(updated);
      setTaskSkipModal(null);
      showToast('Task marked as skipped.', 'info');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to skip task.', 'error');
    } finally {
      setIsOperating(false);
    }
  };

  // Defer task action
  const handleDeferTask = async () => {
    if (!roadmap || !taskDeferModal || isOperating) return;
    setIsOperating(true);
    try {
      const updated = await roadmapApi.deferTask(taskDeferModal.taskId, taskDeferModal.deferWeeks, taskDeferModal.reason);
      setRoadmap(updated);
      setTaskDeferModal(null);
      showToast('Task deferred to later week.', 'info');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to defer task.', 'error');
    } finally {
      setIsOperating(false);
    }
  };

  // Adaptive Replan action
  const handleReplan = async () => {
    if (!roadmap || isOperating) return;
    setIsOperating(true);
    try {
      const updated = await roadmapApi.replan();
      setRoadmap(updated);
      showToast('Roadmap adapted to latest skill evidence.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to replan roadmap.', 'error');
    } finally {
      setIsOperating(false);
    }
  };

  // Toggle phase accordion
  const togglePhase = (phaseId: string) => {
    setExpandedPhases(prev => ({ ...prev, [phaseId]: !prev[phaseId] }));
  };

  // Toggle milestone accordion
  const toggleMilestone = (milestoneId: string) => {
    setExpandedMilestones(prev => ({ ...prev, [milestoneId]: !prev[milestoneId] }));
  };

  // Helper for task type badges
  const getTaskTypeBadge = (type: string) => {
    switch (type.toUpperCase()) {
      case 'LEARN':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-bold bg-blue-50 text-blue-700 border border-blue-200">
            <BookOpen className="w-3 h-3" /> LEARN
          </span>
        );
      case 'PRACTICE':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-bold bg-violet-50 text-violet-700 border border-violet-200">
            <Code className="w-3 h-3" /> PRACTICE
          </span>
        );
      case 'BUILD':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
            <Wrench className="w-3 h-3" /> BUILD
          </span>
        );
      case 'ASSESS':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-bold bg-sky-50 text-sky-700 border border-sky-200">
            <Target className="w-3 h-3" /> ASSESS
          </span>
        );
      case 'REVIEW':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-bold bg-amber-50 text-amber-800 border border-amber-200">
            <Sparkles className="w-3 h-3" /> REVIEW
          </span>
        );
      case 'VALIDATE':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-bold bg-amber-50 text-amber-800 border border-amber-200">
            <ShieldCheck className="w-3 h-3" /> VALIDATE
          </span>
        );
      case 'REFLECT':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-bold bg-indigo-50 text-indigo-700 border border-indigo-200">
            <Sparkles className="w-3 h-3" /> REFLECT
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-bold bg-slate-100 text-slate-700 border border-slate-200">
            {type}
          </span>
        );
    }
  };

  // Helper for task execution status badges
  const getTaskStatusBadge = (status: string) => {
    switch (status.toUpperCase()) {
      case 'COMPLETED':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-bold bg-emerald-100 text-emerald-800 border border-emerald-200">COMPLETED</span>;
      case 'OVERDUE':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-bold bg-rose-100 text-rose-800 border border-rose-200">OVERDUE</span>;
      case 'SKIPPED':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-bold bg-slate-100 text-slate-600 border border-slate-300 border-dashed">SKIPPED</span>;
      case 'DEFERRED':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-bold bg-amber-100 text-amber-800 border border-amber-200">DEFERRED</span>;
      case 'OBSOLETE':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-bold bg-slate-200 text-slate-600 border border-slate-300">GAP CLOSED</span>;
      case 'IN_PROGRESS':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-bold bg-blue-100 text-blue-800 border border-blue-200">IN PROGRESS</span>;
      default:
        return null;
    }
  };

  // Helper for priority badges
  const getPriorityBadge = (priority: string) => {
    switch (priority.toUpperCase()) {
      case 'CRITICAL':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-black uppercase tracking-wider bg-rose-50 text-rose-700 border border-rose-200">CRITICAL</span>;
      case 'HIGH':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-black uppercase tracking-wider bg-amber-50 text-amber-700 border border-amber-200">HIGH</span>;
      case 'MEDIUM':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-black uppercase tracking-wider bg-sky-50 text-sky-700 border border-sky-200">MEDIUM</span>;
      default:
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-black uppercase tracking-wider bg-slate-100 text-slate-600 border border-slate-200">LOW</span>;
    }
  };

  // Helper for on-track pill
  const getOnTrackPill = (status?: string) => {
    switch (status) {
      case 'COMPLETED':
        return (
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-emerald-100 text-emerald-800 border border-emerald-300">
            <Award className="w-3.5 h-3.5 text-emerald-700" /> Completed
          </div>
        );
      case 'ON_TRACK':
        return (
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
            <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" /> On Track
          </div>
        );
      case 'ADAPTED':
        return (
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-indigo-50 text-indigo-700 border border-indigo-200">
            <Sparkles className="w-3.5 h-3.5 text-indigo-600" /> Plan Adapted
          </div>
        );
      case 'AT_RISK':
        return (
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-amber-50 text-amber-800 border border-amber-200">
            <AlertTriangle className="w-3.5 h-3.5 text-amber-600" /> At Risk
          </div>
        );
      case 'BEHIND':
        return (
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-rose-50 text-rose-700 border border-rose-200">
            <Clock className="w-3.5 h-3.5 text-rose-600" /> Behind Schedule
          </div>
        );
      case 'STALE':
        return (
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-amber-100 text-amber-900 border border-amber-300">
            <AlertTriangle className="w-3.5 h-3.5 text-amber-700" /> Needs Replan
          </div>
        );
      default:
        return null;
    }
  };

  // Current calendar week and flattened tasks for filtering
  const currentCalendarWeek = roadmap?.currentCalendarWeek || 1;

  const allTasks = useMemo(() => {
    if (!roadmap || !roadmap.phases) return [];
    const list: { task: RoadmapTask; milestone: RoadmapMilestone; phase: RoadmapPhase }[] = [];
    roadmap.phases.forEach(phase => {
      phase.milestones.forEach(milestone => {
        milestone.tasks.forEach(task => {
          list.push({ task, milestone, phase });
        });
      });
    });
    return list;
  }, [roadmap]);

  // Tasks for current focus (this week)
  const thisWeekTasks = useMemo(() => {
    return allTasks.filter(item => item.task.plannedWeek === currentCalendarWeek);
  }, [allTasks, currentCalendarWeek]);

  // Active milestone for current focus card
  const activeFocusMilestone = useMemo(() => {
    if (!roadmap || !roadmap.phases) return null;
    for (const phase of roadmap.phases) {
      for (const ms of phase.milestones) {
        if (ms.status !== 'COMPLETED') {
          return ms;
        }
      }
    }
    return roadmap.phases[0]?.milestones[0] || null;
  }, [roadmap]);

  // Filtered task list according to selected tab
  const filteredTasks = useMemo(() => {
    if (activeWeekFilter === 'this_week') {
      return allTasks.filter(item => item.task.plannedWeek === currentCalendarWeek);
    }
    if (activeWeekFilter === 'next_week') {
      return allTasks.filter(item => item.task.plannedWeek === currentCalendarWeek + 1);
    }
    if (activeWeekFilter === 'later') {
      return allTasks.filter(item => item.task.plannedWeek > currentCalendarWeek + 1);
    }
    return allTasks;
  }, [allTasks, activeWeekFilter, currentCalendarWeek]);

  // Guest view
  if (userRole === 'guest') {
    return (
      <div className="max-w-xl mx-auto my-16 p-8 bg-white rounded-3xl border border-slate-200 text-center space-y-5 shadow-sm">
        <div className="w-16 h-16 bg-blue-50 text-blue-600 rounded-2xl flex items-center justify-center mx-auto">
          <Map className="w-8 h-8" />
        </div>
        <h2 className="text-2xl font-bold text-slate-900 tracking-tight">Sign in to use your roadmap</h2>
        <p className="text-sm text-slate-600 leading-relaxed">
          SkillPilot builds an ordered, capacity-aware learning plan from your committed target career and diagnostic skill gaps.
        </p>
        <button 
          onClick={() => navigateTo('login')} 
          className="px-6 py-3 bg-blue-600 hover:bg-blue-700 text-white font-bold text-sm rounded-xl transition shadow-sm"
        >
          Sign In to Continue
        </button>
      </div>
    );
  }

  // Loading state
  if (isLoading) {
    return (
      <div className="max-w-4xl mx-auto my-24 p-12 text-center space-y-4">
        <Loader2 className="w-10 h-10 animate-spin text-blue-600 mx-auto" />
        <p className="text-sm font-semibold text-slate-700">Loading your learning roadmap…</p>
      </div>
    );
  }

  // Empty state: No target career selected
  if (!selectedTargetCareer) {
    return (
      <div className="max-w-2xl mx-auto my-16 p-10 bg-white rounded-3xl border border-slate-200 text-center space-y-6 shadow-sm">
        <div className="w-16 h-16 bg-amber-50 text-amber-600 rounded-2xl flex items-center justify-center mx-auto">
          <Target className="w-8 h-8" />
        </div>
        <div className="space-y-2">
          <h2 className="text-2xl font-extrabold text-slate-900 tracking-tight">Choose your career target first</h2>
          <p className="text-sm text-slate-600 leading-relaxed max-w-lg mx-auto">
            Your roadmap is an ordered, capacity-aware plan moving you toward the exact requirements of your chosen role. Select your committed target to begin.
          </p>
        </div>
        <button 
          onClick={() => navigateTo('target')} 
          className="inline-flex items-center gap-2 px-6 py-3 bg-blue-600 hover:bg-blue-700 text-white font-bold text-sm rounded-xl transition shadow-sm"
        >
          Choose My Target <ArrowRight className="w-4 h-4" />
        </button>
      </div>
    );
  }

  // Empty state: Target selected, but no roadmap generated yet
  if (!roadmap) {
    const roundHalfUp1 = (val: number) => Math.floor(val * 10 + 0.5 + 1e-9) / 10;
    const availableWeeks = selectedDuration == 3 ? 12 : (selectedDuration == 6 ? 24 : 52);
    const totalAvailHours = availableWeeks * selectedWeeklyHours;
    const plannedBufferHours = roundHalfUp1(totalAvailHours * configuredBufferRatio);
    const plannedPct = Math.round(configuredBufferRatio * 100);
    const bufferPct = Math.round((1 - configuredBufferRatio) * 100);

    return (
      <div className="max-w-3xl mx-auto my-12 p-8 md:p-12 bg-white rounded-3xl border border-slate-200 shadow-sm space-y-8">
        <div className="text-center space-y-3">
          <div className="w-16 h-16 bg-blue-50 text-blue-600 rounded-2xl flex items-center justify-center mx-auto">
            <Map className="w-8 h-8" />
          </div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-blue-50 text-blue-700 border border-blue-200">
            Target: {selectedTargetCareer.title}
          </span>
          <h1 className="text-3xl font-extrabold text-slate-950 tracking-tight">Build Your Career Roadmap</h1>
          <p className="text-sm text-slate-600 max-w-xl mx-auto leading-relaxed">
            Your target career and diagnostic skill gaps are ready. Now configure your realistic weekly commitment to generate an actionable, phased learning plan.
          </p>
        </div>

        {/* Configuration inputs */}
        <div className="bg-slate-50/70 p-6 rounded-2xl border border-slate-200/80 space-y-6">
          <div className="space-y-3">
            <label className="text-xs font-bold uppercase tracking-wider text-slate-700 block">
              1. Planned Roadmap Duration
            </label>
            <div className="grid grid-cols-3 gap-3">
              {[
                { months: 3, label: '3 Months', sub: '12 Weeks' },
                { months: 6, label: '6 Months', sub: '24 Weeks (Recommended)' },
                { months: 12, label: '12 Months', sub: '52 Weeks' }
              ].map(opt => (
                <button
                  key={opt.months}
                  type="button"
                  onClick={() => setSelectedDuration(opt.months as 3 | 6 | 12)}
                  className={`p-4 rounded-xl border text-left transition ${
                    selectedDuration === opt.months
                      ? 'border-blue-600 bg-white ring-2 ring-blue-500/20 shadow-xs'
                      : 'border-slate-200 bg-white hover:border-slate-300'
                  }`}
                >
                  <p className="font-bold text-sm text-slate-900">{opt.label}</p>
                  <p className="text-[11px] text-slate-500 mt-0.5">{opt.sub}</p>
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-3">
            <label className="text-xs font-bold uppercase tracking-wider text-slate-700 block">
              2. Realistic Weekly Learning Commitment
            </label>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              {[
                { hours: 4, label: 'Light', desc: '3–5 hrs/week' },
                { hours: 8, label: 'Steady', desc: '5–10 hrs/week' },
                { hours: 15, label: 'Intensive', desc: '10–20 hrs/week' },
                { hours: 25, label: 'Full Focus', desc: '20+ hrs/week' }
              ].map(opt => (
                <button
                  key={opt.hours}
                  type="button"
                  onClick={() => setSelectedWeeklyHours(opt.hours)}
                  className={`p-3.5 rounded-xl border text-left transition ${
                    selectedWeeklyHours === opt.hours
                      ? 'border-blue-600 bg-white ring-2 ring-blue-500/20 shadow-xs'
                      : 'border-slate-200 bg-white hover:border-slate-300'
                  }`}
                >
                  <p className="font-bold text-sm text-slate-900">{opt.label}</p>
                  <p className="text-[11px] text-slate-500 mt-0.5">{opt.desc}</p>
                  <p className="text-[11px] font-semibold text-blue-600 mt-1">{opt.hours} hrs/wk</p>
                </button>
              ))}
            </div>
          </div>

          {/* Capacity preview */}
          <div className="p-4 bg-blue-50/60 rounded-xl border border-blue-200/60 flex items-start gap-3">
            <Info className="w-5 h-5 text-blue-600 shrink-0 mt-0.5" />
            <div className="text-xs text-blue-900 leading-relaxed">
              <span className="font-bold">Capacity Model: </span>
              {availableWeeks} weeks × {selectedWeeklyHours} hrs/week = <span className="font-bold">{totalAvailHours} total hours</span>. 
              SkillPilot schedules <span className="font-bold">{plannedBufferHours.toFixed(1)} hours</span> ({plannedPct}% capacity), reserving a {bufferPct}% realistic buffer for review, catch-up, and life interruptions{!bufferConfigLoaded ? ' (using default fallback)' : ''}.
              <p className="mt-1.5 text-[11px] text-blue-800">
                This generates a proposed learning plan, not a guarantee of career readiness. Updating your skill readiness requires submitting evidence in Your Skills.
              </p>
              <div className="mt-2 flex items-center gap-2">
                <label htmlFor="custom-weekly-hours" className="font-semibold text-blue-900">Custom hrs/wk (2–60):</label>
                <input
                  id="custom-weekly-hours"
                  type="number"
                  min={2}
                  max={60}
                  value={selectedWeeklyHours}
                  onChange={e => {
                    const v = Number(e.target.value);
                    if (!Number.isNaN(v)) setSelectedWeeklyHours(Math.max(2, Math.min(60, Math.round(v))));
                  }}
                  className="w-20 px-2 py-1 rounded-lg border border-blue-300 bg-white text-slate-900 font-bold text-xs"
                />
              </div>
            </div>
          </div>
        </div>

        <button
          onClick={() => handleGenerate(selectedDuration, selectedWeeklyHours)}
          disabled={isGenerating}
          className="w-full py-4 bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-extrabold text-sm rounded-xl transition shadow-sm flex items-center justify-center gap-2"
        >
          {isGenerating ? (
            <>
              <Loader2 className="w-5 h-5 animate-spin" />
              <span>Generating Deterministic Roadmap…</span>
            </>
          ) : (
            <>
              <span>Generate My Roadmap</span>
              <ArrowRight className="w-5 h-5" />
            </>
          )}
        </button>
      </div>
    );
  }

  // 100% Completed State Banner
  const isAllCompleted = roadmap.progressPercentage === 100;

  return (
    <div className="max-w-6xl mx-auto px-4 py-8 space-y-8 overflow-x-hidden">
      {/* STALE ROADMAP WARNING BANNER */}
      {roadmap.isStale && (
        <div className="p-4 bg-amber-50 border border-amber-200 rounded-2xl flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-xs">
          <div className="flex items-start gap-3">
            <AlertTriangle className="w-5 h-5 text-amber-600 shrink-0 mt-0.5" />
            <div>
              <p className="font-bold text-sm text-amber-900">
                Your profile or target changed since this plan was created
                {roadmap.staleReasonCode ? ` (${roadmap.staleReasonCode.replace(/_/g, ' ')})` : ''}
              </p>
              <p className="text-xs text-amber-800 mt-0.5">
                {roadmap.staleReason || "Your skill evidence or target career changed. This roadmap may not reflect your current priorities."}
              </p>
            </div>
          </div>
          <div className="flex items-center gap-2 shrink-0">
            <button
              onClick={() => navigateTo('gap-analysis')}
              className="px-3.5 py-2 bg-white text-amber-900 border border-amber-300 hover:bg-amber-100 font-bold text-xs rounded-xl transition"
            >
              Review Skill Gaps
            </button>
            <button
              onClick={() => setIsRegenModalOpen(true)}
              className="px-3.5 py-2 bg-amber-600 text-white hover:bg-amber-700 font-bold text-xs rounded-xl transition"
            >
              Regenerate Plan
            </button>
          </div>
        </div>
      )}

      {/* PROVISIONAL EFFORT & LINEAGE NOTICE */}
      {(roadmap.hasProvisionalMetadata || roadmap.versionNumber || roadmap.sourceEvaluationId) && (
        <div className="flex flex-wrap items-center justify-between gap-2 px-4 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-[11px] text-slate-600">
          <div className="flex flex-wrap items-center gap-3">
            <span className="font-semibold text-slate-700">
              Version {roadmap.versionNumber || 1}
            </span>
            {roadmap.sourceEvaluationId && (
              <span>
                Based on Phase 4 evaluation <code className="text-slate-800">{roadmap.sourceEvaluationId.slice(0, 8)}</code>
                {roadmap.sourceConfigVersion ? ` (${roadmap.sourceConfigVersion})` : ''}
              </span>
            )}
            <span>
              Capacity buffer: {Math.round((1 - (roadmap.capacityBufferRatio ?? 0.85)) * 100)}%
            </span>
          </div>
          {roadmap.hasProvisionalMetadata && (
            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-amber-50 text-amber-800 border border-amber-200 font-semibold">
              <Info className="w-3 h-3" />
              {roadmap.provisionalSkillCount} skill(s) use provisional effort estimates
            </span>
          )}
        </div>
      )}

      {/* NEXT BEST ACTION INTERACTIVE BANNER */}
      {roadmap.nextBestAction && (
        <div className="p-5 rounded-3xl border transition shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4 bg-gradient-to-r from-blue-50/90 via-indigo-50/50 to-white border-blue-200/90">
          <div className="flex items-start gap-3.5">
            <div className="w-10 h-10 rounded-2xl bg-blue-600 text-white flex items-center justify-center shrink-0 shadow-xs">
              <Sparkles className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="text-[10px] font-black uppercase tracking-wider bg-blue-100 text-blue-800 px-2.5 py-0.5 rounded-md border border-blue-200">
                  NEXT BEST ACTION
                </span>
                <span className="text-xs font-semibold text-slate-500">
                  {roadmap.nextBestAction.actionType.replace(/_/g, ' ')}
                </span>
              </div>
              <h3 className="text-base font-extrabold text-slate-900 mt-1">
                {roadmap.nextBestAction.title}
              </h3>
              <p className="text-xs text-slate-600 mt-0.5 leading-relaxed max-w-2xl">
                {roadmap.nextBestAction.description}
              </p>
            </div>
          </div>
          <div className="flex items-center gap-2 shrink-0 sm:self-center">
            {roadmap.nextBestAction.actionType === 'REGENERATE_ROADMAP' && (
              <button
                onClick={handleReplan}
                disabled={isOperating}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-xs transition"
              >
                Replan Roadmap Now
              </button>
            )}
            {roadmap.nextBestAction.actionType === 'RESCHEDULE' && (
              <button
                onClick={() => setActiveWeekFilter('all')}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-xs transition"
              >
                Review Overdue Tasks
              </button>
            )}
            {(roadmap.nextBestAction.actionType === 'START_TASK' || roadmap.nextBestAction.actionType === 'CONTINUE_TASK') && (
              <button
                onClick={() => {
                  if (roadmap.nextBestAction?.targetTaskId) {
                    const target = allTasks.find(t => t.task.id === roadmap.nextBestAction?.targetTaskId);
                    if (target) {
                      handleToggleTask(target.task);
                    }
                  } else if (roadmap.currentFocus) {
                    const target = allTasks.find(t => t.task.id === roadmap.currentFocus?.taskId);
                    if (target) {
                      handleToggleTask(target.task);
                    }
                  }
                }}
                disabled={isOperating}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-xs transition flex items-center gap-1.5"
              >
                <Check className="w-3.5 h-3.5 stroke-[3]" /> Mark Completed
              </button>
            )}
          </div>
        </div>
      )}

      {/* ROADMAP HERO SECTION */}
      <div className="bg-white rounded-3xl border border-slate-200/90 p-6 md:p-8 shadow-sm space-y-6">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="space-y-1.5">
            <div className="flex flex-wrap items-center gap-2">
              <span className="px-3 py-1 rounded-full text-xs font-bold bg-blue-50 text-blue-700 border border-blue-200">
                Target: {roadmap.careerTitle}
              </span>
              {getOnTrackPill(roadmap.adaptiveStatus || roadmap.onTrackStatus)}
              <span className="text-xs font-semibold text-slate-500">
                Week {currentCalendarWeek} of {roadmap.durationWeeks}
              </span>
            </div>
            <h1 className="text-3xl font-extrabold text-slate-950 tracking-tight">
              My Career Roadmap
            </h1>
            <p className="text-sm text-slate-600">
              Ordered, capacity-aware learning plan toward benchmark readiness in <span className="font-semibold text-slate-800">{roadmap.careerTitle}</span>.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5 print:hidden">
            <button
              onClick={triggerRoadmapAiExplanation}
              className="inline-flex items-center gap-2 px-4 py-2.5 bg-gradient-to-r from-indigo-600 to-cyan-600 hover:from-indigo-500 hover:to-cyan-500 text-white font-bold text-xs rounded-xl shadow-xs transition cursor-pointer"
              title="Explain roadmap milestones and focus with AI"
            >
              <Sparkles className="w-3.5 h-3.5 text-cyan-200" /> Explain Roadmap with AI
            </button>
            <button
              onClick={handleReplan}
              disabled={isOperating}
              className="inline-flex items-center gap-2 px-4 py-2.5 bg-indigo-50 hover:bg-indigo-100 text-indigo-700 font-bold text-xs rounded-xl border border-indigo-200 transition cursor-pointer"
              title="Adapt roadmap to updated skill assessments"
            >
              <Sparkles className="w-3.5 h-3.5 text-indigo-600" /> Adapt Plan
            </button>
            <button
              onClick={() => setIsRegenModalOpen(true)}
              className="inline-flex items-center gap-2 px-4 py-2.5 bg-slate-100 hover:bg-slate-200 text-slate-800 font-bold text-xs rounded-xl transition cursor-pointer"
            >
              <RefreshCw className="w-3.5 h-3.5" /> Regenerate Plan
            </button>
            <button
              onClick={openHistoryModal}
              className="inline-flex items-center gap-2 px-4 py-2.5 bg-white hover:bg-slate-50 text-slate-700 font-bold text-xs rounded-xl border border-slate-200 transition cursor-pointer"
              title="View previous roadmap versions"
            >
              <Calendar className="w-3.5 h-3.5" /> History
            </button>
            <button
              onClick={() => window.print()}
              data-testid="print-roadmap-btn"
              className="inline-flex items-center gap-2 px-4 py-2.5 bg-white hover:bg-slate-50 text-slate-700 font-bold text-xs rounded-xl border border-slate-200 transition cursor-pointer"
              title="Print a clean summary of this roadmap"
            >
              Print Summary
            </button>
            <button
              onClick={() => navigateTo('gap-analysis')}
              className="inline-flex items-center gap-2 px-4 py-2.5 bg-blue-50 hover:bg-blue-100 text-blue-700 font-bold text-xs rounded-xl border border-blue-200 transition cursor-pointer"
            >
              <Target className="w-3.5 h-3.5" /> View Skill Gaps
            </button>
          </div>
        </div>
        {(roadmap.desiredLevel || roadmap.feasibilityStatus || roadmap.planningRationale) && (
          <div
            data-testid="roadmap-personalization-summary"
            className="p-4 bg-blue-50/60 border border-blue-200 rounded-2xl space-y-2 text-xs text-slate-700"
          >
            <div className="flex flex-wrap items-center gap-2">
              {roadmap.startingLevel && (
                <span className="px-2.5 py-1 rounded-full bg-white border border-slate-200 font-semibold text-slate-700">
                  Start: {roadmap.startingLevel.replace('_', ' ')}
                </span>
              )}
              {roadmap.desiredLevel && (
                <span className="px-2.5 py-1 rounded-full bg-blue-600 font-bold text-white">
                  Goal: {roadmap.desiredLevel.replace('_', ' ')}
                </span>
              )}
              {roadmap.feasibilityStatus && (
                <span
                  data-testid="roadmap-feasibility-badge"
                  className={`px-2.5 py-1 rounded-full font-bold border ${
                    roadmap.feasibilityStatus === 'REALISTIC'
                      ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                      : roadmap.feasibilityStatus === 'STRETCHED'
                        ? 'bg-amber-50 text-amber-800 border-amber-200'
                        : 'bg-rose-50 text-rose-700 border-rose-200'
                  }`}
                >
                  Feasibility: {roadmap.feasibilityStatus.replace('_', ' ')}
                </span>
              )}
              {roadmap.estimatedRequiredHours != null && (
                <span className="px-2.5 py-1 rounded-full bg-white border border-slate-200 font-semibold text-slate-600">
                  Est. required: {roadmap.estimatedRequiredHours} hrs
                </span>
              )}
              {roadmap.preferenceSignals && roadmap.preferenceSignals.length > 0 && (
                <span className="px-2.5 py-1 rounded-full bg-indigo-50 border border-indigo-200 font-semibold text-indigo-700">
                  Preferences: {roadmap.preferenceSignals.join(', ')}
                </span>
              )}
            </div>
            {roadmap.planningRationale && (
              <p className="text-[11px] leading-relaxed text-slate-600">{roadmap.planningRationale}</p>
            )}
          </div>
        )}
        <div className="px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-[11px] text-slate-600 flex items-start gap-2">
          <ShieldCheck className="w-4 h-4 text-blue-600 shrink-0 mt-0.5" />
          <span>
            <strong className="text-slate-800">Progress vs. Evidence:</strong> Checking off tasks tracks your study progress. It does not automatically change your verified skill proficiency or readiness score—update skill evidence explicitly in <button onClick={() => navigateTo('skills')} className="text-blue-600 font-semibold hover:underline">Your Skills</button>.
          </span>
        </div>

        {/* Hero KPI Metrics */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 pt-2">
          <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/80">
            <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Duration</p>
            <p className="text-xl font-black text-slate-900 mt-1">{roadmap.durationMonths} Months</p>
            <p className="text-[11px] text-slate-500 mt-0.5">{roadmap.durationWeeks} planned weeks</p>
          </div>
          <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/80">
            <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Weekly Commitment</p>
            <p className="text-xl font-black text-slate-900 mt-1">{roadmap.weeklyHours} hrs/wk</p>
            <p className="text-[11px] text-slate-500 mt-0.5">Planned capacity: {roadmap.weeklyCapacityHours ?? 6.8} hrs/wk</p>
          </div>
          <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/80">
            <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Planned Effort</p>
            <p className="text-xl font-black text-slate-900 mt-1">{roadmap.plannedHours} hrs</p>
            <p className="text-[11px] text-slate-500 mt-0.5">Planning budget: {roadmap.planningBudgetHours ?? 163.2} hrs</p>
          </div>
          <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/80">
            <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Overall Progress</p>
            <p className="text-xl font-black text-emerald-600 mt-1">{roadmap.progressPercentage}%</p>
            <p className="text-[11px] text-slate-500 mt-0.5">{roadmap.completedTasksCount} / {roadmap.totalTasksCount} tasks</p>
          </div>
        </div>

        {/* Visual Progress Bar */}
        <div className="space-y-2 pt-1">
          <div className="flex justify-between items-center text-xs font-semibold text-slate-700">
            <span>Roadmap Completion</span>
            <span className="font-bold text-slate-900">{roadmap.progressPercentage}% ({roadmap.completedHours} / {roadmap.plannedHours} hours)</span>
          </div>
          <div className="w-full h-3 bg-slate-100 rounded-full overflow-hidden border border-slate-200">
            <div 
              className="h-full bg-gradient-to-r from-blue-600 to-emerald-500 transition-all duration-500 rounded-full"
              style={{ width: `${Math.max(2, roadmap.progressPercentage || 0)}%` }}
            />
          </div>
          <p className="text-xs text-slate-600 italic">
            {roadmap.onTrackMessage}
          </p>
        </div>
      </div>

      {/* 100% COMPLETED CELEBRATION CARD */}
      {isAllCompleted && (
        <div className="p-8 bg-gradient-to-br from-emerald-500 to-teal-700 text-white rounded-3xl shadow-md text-center space-y-4">
          <div className="w-16 h-16 bg-white/20 rounded-2xl flex items-center justify-center mx-auto backdrop-blur-xs">
            <Award className="w-8 h-8 text-white" />
          </div>
          <h2 className="text-3xl font-black tracking-tight">Roadmap Complete!</h2>
          <p className="text-emerald-100 text-sm max-w-xl mx-auto">
            You have satisfied all planned learning milestones and practical tasks for <span className="font-bold text-white">{roadmap.careerTitle}</span>!
          </p>
          <div className="flex items-center justify-center gap-3 pt-2">
            <button
              onClick={() => navigateTo('gap-analysis')}
              className="px-6 py-3 bg-white text-emerald-900 font-bold text-xs rounded-xl shadow-xs hover:bg-emerald-50 transition"
            >
              Reassess Skill Gaps
            </button>
            <button
              onClick={() => navigateTo('matches')}
              className="px-6 py-3 bg-emerald-900/60 hover:bg-emerald-900 text-white font-bold text-xs rounded-xl transition"
            >
              Review Career Matches
            </button>
          </div>
        </div>
      )}

      {/* AUTHORITATIVE CURRENT FOCUS SPOTLIGHT */}
      {roadmap.currentFocus && (
        <div className="p-6 md:p-8 rounded-3xl bg-gradient-to-br from-slate-900 via-slate-850 to-blue-950 text-white shadow-md space-y-5">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <span className="px-3 py-1 rounded-full text-[10px] font-black uppercase tracking-wider bg-blue-500/30 text-blue-300 border border-blue-400/30">
                CURRENT PRIORITY · WEEK {roadmap.currentFocus.plannedWeek}
              </span>
              <span className="px-2.5 py-0.5 rounded-md text-[11px] font-bold bg-white/10 text-slate-200">
                {roadmap.currentFocus.taskType}
              </span>
              {roadmap.currentFocus.skillName && (
                <span className="text-xs font-semibold text-slate-300">
                  Target Skill: <strong className="text-white">{roadmap.currentFocus.skillName}</strong>
                </span>
              )}
            </div>
            <span className="text-xs font-bold bg-white/10 text-blue-200 px-3 py-1 rounded-xl">
              ~{roadmap.currentFocus.estimatedHours} hrs planned
            </span>
          </div>

          <div>
            <h3 className="text-2xl font-black tracking-tight text-white">
              {roadmap.currentFocus.taskTitle}
            </h3>
            <p className="text-xs text-slate-300 mt-1 font-medium">
              Milestone: {roadmap.currentFocus.milestoneTitle}
            </p>
          </div>

          {/* WHY THIS MATTERS */}
          {roadmap.currentFocus.whyThisMatters && (
            <div className="p-3.5 bg-white/10 rounded-2xl border border-white/15 text-xs text-blue-100 flex items-start gap-2.5">
              <Info className="w-4 h-4 text-blue-300 shrink-0 mt-0.5" />
              <div>
                <span className="font-bold text-white">Why This Priority Matters: </span>
                {roadmap.currentFocus.whyThisMatters}
              </div>
            </div>
          )}

          {/* UNLOCKS DOWNSTREAM SKILLS */}
          {roadmap.currentFocus.unblocksSkills && roadmap.currentFocus.unblocksSkills.length > 0 && (
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <span className="text-slate-300 font-semibold">Unlocks downstream:</span>
              {roadmap.currentFocus.unblocksSkills.map((sk, idx) => (
                <span key={idx} className="px-2.5 py-1 rounded-lg bg-emerald-500/20 text-emerald-300 border border-emerald-500/30 font-bold text-xs flex items-center gap-1">
                  🔓 {sk}
                </span>
              ))}
            </div>
          )}

          {/* ACTION BUTTONS */}
          <div className="flex flex-wrap items-center gap-3 pt-2">
            <button
              onClick={() => {
                const t = allTasks.find(item => item.task.id === roadmap.currentFocus?.taskId);
                if (t) handleToggleTask(t.task);
              }}
              disabled={isOperating}
              className="px-5 py-2.5 bg-blue-500 hover:bg-blue-600 text-white font-extrabold text-xs rounded-xl shadow-xs transition flex items-center gap-1.5"
            >
              <Check className="w-4 h-4 stroke-[3]" /> Mark Completed
            </button>
            <button
              onClick={() => setTaskNoteModal({ taskId: roadmap.currentFocus!.taskId, taskTitle: roadmap.currentFocus!.taskTitle, note: '' })}
              className="px-3.5 py-2.5 bg-white/10 hover:bg-white/20 text-white font-bold text-xs rounded-xl transition flex items-center gap-1.5"
            >
              <Edit3 className="w-3.5 h-3.5" /> Add Note
            </button>
            <button
              onClick={() => setTaskDeferModal({ taskId: roadmap.currentFocus!.taskId, taskTitle: roadmap.currentFocus!.taskTitle, currentWeek: roadmap.currentFocus!.plannedWeek, deferWeeks: 1, reason: '' })}
              className="px-3.5 py-2.5 bg-white/10 hover:bg-white/20 text-amber-200 font-bold text-xs rounded-xl transition"
            >
              Defer Task
            </button>
            <button
              onClick={() => setTaskSkipModal({ taskId: roadmap.currentFocus!.taskId, taskTitle: roadmap.currentFocus!.taskTitle, reason: '' })}
              className="px-3.5 py-2.5 bg-white/10 hover:bg-white/20 text-slate-300 font-bold text-xs rounded-xl transition"
            >
              Skip Task
            </button>
          </div>
        </div>
      )}

      {/* WEEKLY SCHEDULE & TASKS LIST */}
      <div className="bg-white rounded-3xl border border-slate-200/90 p-6 md:p-8 shadow-sm space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-100 pb-4">
          <div className="space-y-1.5">
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-[11px] font-black uppercase tracking-wider text-blue-700 bg-blue-50 px-2.5 py-0.5 rounded-md border border-blue-200">
                THIS WEEK · WEEK {currentCalendarWeek}
              </span>
              <span className="text-xs font-bold text-slate-700 bg-slate-100 px-2.5 py-0.5 rounded-md border border-slate-200">
                This week: {roadmap.weeklyPlannedHours ?? 0} / {roadmap.weeklyCapacityHours ?? 6.8} planned hours ({roadmap.weeklyUtilization ?? 0}%)
              </span>
            </div>
            <h2 className="text-2xl font-bold text-slate-950 tracking-tight">
              Tasks Scheduled for Week {currentCalendarWeek}
            </h2>
          </div>
          {activeFocusMilestone && (
            <div className="text-right sm:text-right">
              <span className="text-xs font-semibold text-slate-500 block">Active Milestone</span>
              <span className="text-sm font-bold text-slate-900">{activeFocusMilestone.title}</span>
            </div>
          )}
        </div>

        {thisWeekTasks.length === 0 ? (
          <div className="p-8 text-center bg-slate-50 rounded-2xl border border-dashed border-slate-300 space-y-3">
            <CheckCircle2 className="w-8 h-8 text-emerald-500 mx-auto" />
            <p className="font-bold text-sm text-slate-800">No pending tasks scheduled for Week {currentCalendarWeek}!</p>
            <p className="text-xs text-slate-500 max-w-md mx-auto">
              You are ahead of schedule for this week. You can move ahead to next week's tasks or review previous implementations.
            </p>
          </div>
        ) : (
          <div className="space-y-3">
            {thisWeekTasks.map(({ task, milestone }) => (
              <div 
                key={task.id}
                className={`p-4 rounded-2xl border transition flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${
                  task.status === 'COMPLETED'
                    ? 'bg-slate-50/70 border-slate-200 opacity-80'
                    : task.status === 'OVERDUE'
                    ? 'bg-rose-50/40 border-rose-200/80 shadow-xs'
                    : task.status === 'OBSOLETE'
                    ? 'bg-slate-100/60 border-slate-200 opacity-60'
                    : 'bg-white border-slate-200/90 shadow-xs hover:border-blue-300'
                }`}
              >
                <div className="flex items-start gap-3.5">
                  <button
                    onClick={() => handleToggleTask(task)}
                    disabled={isOperating || task.status === 'OBSOLETE'}
                    className={`mt-0.5 w-6 h-6 rounded-lg border flex items-center justify-center transition shrink-0 ${
                      task.status === 'COMPLETED'
                        ? 'bg-emerald-600 border-emerald-600 text-white'
                        : task.status === 'OBSOLETE'
                        ? 'bg-slate-200 border-slate-300 text-slate-400 cursor-not-allowed'
                        : 'border-slate-300 hover:border-blue-500 bg-white'
                    }`}
                  >
                    {task.status === 'COMPLETED' && <Check className="w-4 h-4 stroke-[3]" />}
                  </button>

                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      {getTaskTypeBadge(task.taskType)}
                      {getTaskStatusBadge(task.status)}
                      <span className="text-xs font-semibold text-slate-500">{milestone.title}</span>
                    </div>
                    <p className={`text-sm font-bold ${task.status === 'COMPLETED' || task.status === 'OBSOLETE' ? 'line-through text-slate-500' : 'text-slate-900'}`}>
                      {task.title}
                    </p>
                    <p className="text-xs text-slate-600 leading-relaxed">
                      {task.description}
                    </p>
                    {task.learningOutcome && (
                      <p className="text-[11px] text-slate-500 mt-1">
                        <strong className="text-slate-700">Learning outcome:</strong> {task.learningOutcome}
                      </p>
                    )}
                    {task.effortProvenance === 'PROVISIONAL_FALLBACK' && (
                      <span className="inline-flex items-center gap-1 mt-1 px-2 py-0.5 rounded-md text-[10px] font-semibold bg-amber-50 text-amber-800 border border-amber-200">
                        Provisional effort estimate
                      </span>
                    )}
                    {task.note && (
                      <div className="mt-2 text-xs bg-amber-50 text-amber-900 p-2 rounded-lg border border-amber-200 flex items-start gap-2">
                        <Edit3 className="w-3.5 h-3.5 text-amber-700 shrink-0 mt-0.5" />
                        <span><strong className="font-semibold">Note:</strong> {task.note}</span>
                      </div>
                    )}
                  </div>
                </div>

                <div className="flex items-center gap-2 sm:self-center shrink-0">
                  <span className="text-xs font-bold text-slate-600 bg-slate-100 px-2.5 py-1 rounded-lg">
                    ~{task.estimatedHours} hrs
                  </span>
                  <button
                    onClick={() => setActiveResourceModal({ taskId: task.id, taskTitle: task.title })}
                    className="px-2.5 py-1 text-xs font-bold text-indigo-700 bg-indigo-50 hover:bg-indigo-100 rounded-lg border border-indigo-200 transition flex items-center gap-1 cursor-pointer"
                    title="Recommended learning resources"
                  >
                    <BookOpen className="w-3.5 h-3.5" />
                    <span>Resources</span>
                  </button>
                  <button
                    onClick={() => setTaskNoteModal({ taskId: task.id, taskTitle: task.title, note: task.note || '' })}
                    className="p-2 text-slate-500 hover:text-slate-800 hover:bg-slate-100 rounded-lg transition"
                    title="Add learning note"
                  >
                    <Edit3 className="w-4 h-4" />
                  </button>
                  {task.status !== 'COMPLETED' && task.status !== 'OBSOLETE' && (
                    <>
                      <button
                        onClick={() => {
                          setTaskMoveModal({ taskId: task.id, taskTitle: task.title, currentWeek: task.plannedWeek });
                          setMoveWeekInput(task.plannedWeek + 1);
                        }}
                        className="px-2.5 py-1 text-xs font-bold text-blue-700 hover:bg-blue-50 rounded-lg border border-blue-200 transition flex items-center gap-1"
                        title="Move to another week"
                      >
                        <MoveRight className="w-3 h-3" /> Move
                      </button>
                      <button
                        onClick={() => setTaskDeferModal({ taskId: task.id, taskTitle: task.title, currentWeek: task.plannedWeek, deferWeeks: 1, reason: '' })}
                        className="px-2.5 py-1 text-xs font-bold text-amber-700 hover:bg-amber-50 rounded-lg border border-amber-200 transition"
                        title="Defer task"
                      >
                        Defer
                      </button>
                      <button
                        onClick={() => setTaskSkipModal({ taskId: task.id, taskTitle: task.title, reason: '' })}
                        className="px-2.5 py-1 text-xs font-bold text-slate-600 hover:bg-slate-100 rounded-lg border border-slate-200 transition"
                        title="Skip task"
                      >
                        Skip
                      </button>
                    </>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* WEEKLY PLAN & TASKS EXPLORER */}
      <div className="bg-white rounded-3xl border border-slate-200/90 p-6 md:p-8 shadow-sm space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-100 pb-4">
          <div>
            <h2 className="text-xl font-bold text-slate-950 tracking-tight">Weekly Action Plan</h2>
            <p className="text-xs text-slate-500 mt-0.5">Filter tasks across your learning horizon</p>
          </div>

          {/* Filter tabs */}
          <div className="flex items-center gap-1 p-1 bg-slate-100 rounded-xl">
            {[
              { id: 'this_week', label: `This Week (${thisWeekTasks.length})` },
              { id: 'next_week', label: 'Next Week' },
              { id: 'later', label: 'Later Weeks' },
              { id: 'all', label: `All (${allTasks.length})` }
            ].map(tab => (
              <button
                key={tab.id}
                onClick={() => setActiveWeekFilter(tab.id as any)}
                className={`px-3 py-1.5 rounded-lg text-xs font-bold transition ${
                  activeWeekFilter === tab.id
                    ? 'bg-white text-slate-900 shadow-xs'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>
        </div>

        {/* Task List under Active Filter */}
        <div className="space-y-3">
          {filteredTasks.length === 0 ? (
            <div className="p-8 text-center text-slate-500 text-xs">
              No tasks scheduled in this view.
            </div>
          ) : (
            filteredTasks.map(({ task, milestone }) => (
              <div 
                key={task.id}
                className={`p-4 rounded-2xl border transition flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${
                  task.status === 'COMPLETED'
                    ? 'bg-slate-50/60 border-slate-200 opacity-80'
                    : task.status === 'OVERDUE'
                    ? 'bg-rose-50/40 border-rose-200/80 shadow-xs'
                    : task.status === 'OBSOLETE'
                    ? 'bg-slate-100/60 border-slate-200 opacity-60'
                    : 'bg-white border-slate-200 hover:border-slate-300'
                }`}
              >
                <div className="flex items-start gap-3.5">
                  <button
                    onClick={() => handleToggleTask(task)}
                    disabled={isOperating || task.status === 'OBSOLETE'}
                    className={`mt-0.5 w-6 h-6 rounded-lg border flex items-center justify-center transition shrink-0 ${
                      task.status === 'COMPLETED'
                        ? 'bg-emerald-600 border-emerald-600 text-white'
                        : task.status === 'OBSOLETE'
                        ? 'bg-slate-200 border-slate-300 text-slate-400 cursor-not-allowed'
                        : 'border-slate-300 hover:border-blue-500 bg-white'
                    }`}
                  >
                    {task.status === 'COMPLETED' && <Check className="w-4 h-4 stroke-[3]" />}
                  </button>

                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      {getTaskTypeBadge(task.taskType)}
                      {getTaskStatusBadge(task.status)}
                      <span className="text-[11px] font-bold text-slate-500">Week {task.plannedWeek}</span>
                      <span className="text-slate-300">•</span>
                      <span className="text-xs font-semibold text-slate-600">{milestone.title}</span>
                    </div>
                    <p className={`text-sm font-bold ${task.status === 'COMPLETED' || task.status === 'OBSOLETE' ? 'line-through text-slate-500' : 'text-slate-900'}`}>
                      {task.title}
                    </p>
                    <p className="text-xs text-slate-600 leading-relaxed">
                      {task.description}
                    </p>
                    {task.learningOutcome && (
                      <p className="text-[11px] text-slate-500 mt-1">
                        <strong className="text-slate-700">Learning outcome:</strong> {task.learningOutcome}
                      </p>
                    )}
                    {task.effortProvenance === 'PROVISIONAL_FALLBACK' && (
                      <span className="inline-flex items-center gap-1 mt-1 px-2 py-0.5 rounded-md text-[10px] font-semibold bg-amber-50 text-amber-800 border border-amber-200">
                        Provisional effort estimate
                      </span>
                    )}
                    {task.note && (
                      <div className="mt-2 text-xs bg-amber-50 text-amber-900 p-2 rounded-lg border border-amber-200 flex items-start gap-2">
                        <Edit3 className="w-3.5 h-3.5 text-amber-700 shrink-0 mt-0.5" />
                        <span><strong className="font-semibold">Note:</strong> {task.note}</span>
                      </div>
                    )}
                  </div>
                </div>

                <div className="flex items-center gap-2 sm:self-center shrink-0">
                  <span className="text-xs font-bold text-slate-600 bg-slate-100 px-2.5 py-1 rounded-lg">
                    ~{task.estimatedHours} hrs
                  </span>
                  <button
                    onClick={() => setActiveResourceModal({ taskId: task.id, taskTitle: task.title })}
                    className="px-2.5 py-1 text-xs font-bold text-indigo-700 bg-indigo-50 hover:bg-indigo-100 rounded-lg border border-indigo-200 transition flex items-center gap-1 cursor-pointer"
                    title="Recommended learning resources"
                  >
                    <BookOpen className="w-3.5 h-3.5" />
                    <span>Resources</span>
                  </button>
                  <button
                    onClick={() => setTaskNoteModal({ taskId: task.id, taskTitle: task.title, note: task.note || '' })}
                    className="p-2 text-slate-500 hover:text-slate-800 hover:bg-slate-100 rounded-lg transition"
                    title="Add learning note"
                  >
                    <Edit3 className="w-4 h-4" />
                  </button>
                  {task.status !== 'COMPLETED' && task.status !== 'OBSOLETE' && (
                    <>
                      <button
                        onClick={() => {
                          setTaskMoveModal({ taskId: task.id, taskTitle: task.title, currentWeek: task.plannedWeek });
                          setMoveWeekInput(task.plannedWeek + 1);
                        }}
                        className="px-2.5 py-1 text-xs font-bold text-blue-700 hover:bg-blue-50 rounded-lg border border-blue-200 transition flex items-center gap-1"
                        title="Move to another week"
                      >
                        <MoveRight className="w-3 h-3" /> Move
                      </button>
                      <button
                        onClick={() => setTaskDeferModal({ taskId: task.id, taskTitle: task.title, currentWeek: task.plannedWeek, deferWeeks: 1, reason: '' })}
                        className="px-2.5 py-1 text-xs font-bold text-amber-700 hover:bg-amber-50 rounded-lg border border-amber-200 transition"
                        title="Defer task"
                      >
                        Defer
                      </button>
                      <button
                        onClick={() => setTaskSkipModal({ taskId: task.id, taskTitle: task.title, reason: '' })}
                        className="px-2.5 py-1 text-xs font-bold text-slate-600 hover:bg-slate-100 rounded-lg border border-slate-200 transition"
                        title="Skip task"
                      >
                        Skip
                      </button>
                    </>
                  )}
                </div>
              </div>
            ))
          )}
        </div>
      </div>

      {/* PHASE TIMELINE & MILESTONES BREAKDOWN */}
      <div className="space-y-4">
        <div>
          <h2 className="text-2xl font-bold text-slate-950 tracking-tight">Roadmap Phases & Milestones</h2>
          <p className="text-sm text-slate-600">Structured progression across capability clusters</p>
        </div>

        <div className="space-y-4">
          {roadmap.phases.map(phase => {
            const isPhaseOpen = !!expandedPhases[phase.id];
            return (
              <div 
                key={phase.id}
                className="bg-white rounded-3xl border border-slate-200/90 overflow-hidden shadow-xs"
              >
                {/* Phase Header */}
                <div 
                  onClick={() => togglePhase(phase.id)}
                  className="p-6 cursor-pointer hover:bg-slate-50/60 transition flex flex-col md:flex-row md:items-center justify-between gap-4"
                >
                  <div className="space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="px-2.5 py-0.5 rounded-md text-[11px] font-black uppercase tracking-wider bg-slate-100 text-slate-700">
                        PHASE {phase.phaseOrder} · WEEKS {phase.startWeek}–{phase.endWeek}
                      </span>
                      {phase.completionPercentage === 100 && (
                        <span className="px-2 py-0.5 rounded-md text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200 flex items-center gap-1">
                          <Check className="w-3 h-3" /> Completed
                        </span>
                      )}
                    </div>
                    <h3 className="text-xl font-extrabold text-slate-900 tracking-tight">{phase.title}</h3>
                    <p className="text-xs text-slate-600 max-w-2xl">{phase.objective}</p>
                  </div>

                  <div className="flex items-center gap-6 shrink-0">
                    <div className="text-right">
                      <span className="text-xs font-bold text-slate-900 block">{phase.completionPercentage}% Complete</span>
                      <span className="text-[11px] text-slate-500">{phase.completedHours} / {phase.estimatedHours} hrs</span>
                    </div>
                    <div className="w-24 h-2 bg-slate-100 rounded-full overflow-hidden border border-slate-200 hidden sm:block">
                      <div 
                        className="h-full bg-emerald-500 rounded-full transition-all"
                        style={{ width: `${phase.completionPercentage}%` }}
                      />
                    </div>
                    {isPhaseOpen ? <ChevronUp className="w-5 h-5 text-slate-400" /> : <ChevronDown className="w-5 h-5 text-slate-400" />}
                  </div>
                </div>

                {/* Phase Milestones Content */}
                {isPhaseOpen && (
                  <div className="border-t border-slate-100 p-6 bg-slate-50/40 space-y-4">
                    {phase.milestones.map(milestone => {
                      const isMsOpen = !!expandedMilestones[milestone.id];
                      return (
                        <div 
                          key={milestone.id}
                          className="bg-white rounded-2xl border border-slate-200/90 overflow-hidden shadow-xs"
                        >
                          {/* Milestone Header */}
                          <div 
                            onClick={() => toggleMilestone(milestone.id)}
                            className="p-5 cursor-pointer hover:bg-slate-50/80 transition flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                          >
                            <div className="space-y-1">
                              <div className="flex flex-wrap items-center gap-2">
                                {milestone.priority && getPriorityBadge(milestone.priority)}
                                <span className="text-xs font-bold text-slate-500">
                                  Weeks {milestone.startWeek}–{milestone.endWeek}
                                </span>
                                {milestone.skillName && (
                                  <span className="text-xs font-semibold text-blue-600 bg-blue-50 px-2 py-0.5 rounded-md">
                                    {milestone.skillName} (Target Level {milestone.targetLevel})
                                  </span>
                                )}
                              </div>
                              <h4 className="text-base font-bold text-slate-900">{milestone.title}</h4>
                              <p className="text-xs text-slate-600">{milestone.description}</p>
                            </div>

                            <div className="flex items-center gap-4 shrink-0 sm:self-center">
                              <div className="text-right">
                                <span className="text-xs font-bold text-slate-900 block">{milestone.completionPercentage}%</span>
                                <span className="text-[11px] text-slate-500">{milestone.completedTasksCount} / {milestone.tasksCount} tasks</span>
                              </div>
                              {isMsOpen ? <ChevronUp className="w-4 h-4 text-slate-400" /> : <ChevronDown className="w-4 h-4 text-slate-400" />}
                            </div>
                          </div>

                          {/* Milestone Tasks */}
                          {isMsOpen && (
                            <div className="border-t border-slate-100 p-4 bg-slate-50/50 space-y-2.5">
                              {milestone.tasks.map(task => (
                                <div 
                                  key={task.id}
                                  className={`p-3.5 rounded-xl border transition flex items-start justify-between gap-3 ${
                                    task.status === 'COMPLETED'
                                      ? 'bg-slate-50/80 border-slate-200 opacity-80'
                                      : task.status === 'OVERDUE'
                                      ? 'bg-rose-50/40 border-rose-200'
                                      : task.status === 'OBSOLETE'
                                      ? 'bg-slate-100/60 border-slate-200 opacity-60'
                                      : task.status === 'SKIPPED'
                                      ? 'bg-slate-50/60 border-slate-200 opacity-70'
                                      : 'bg-white border-slate-200 hover:border-slate-300'
                                  }`}
                                >
                                  <div className="flex items-start gap-3">
                                    <button
                                      onClick={() => handleToggleTask(task)}
                                      disabled={isOperating || task.status === 'OBSOLETE'}
                                      className={`mt-0.5 w-5 h-5 rounded-md border flex items-center justify-center transition shrink-0 ${
                                        task.status === 'COMPLETED'
                                          ? 'bg-emerald-600 border-emerald-600 text-white'
                                          : task.status === 'OBSOLETE'
                                          ? 'bg-slate-200 border-slate-300 text-slate-400 cursor-not-allowed'
                                          : 'border-slate-300 hover:border-blue-500 bg-white'
                                      }`}
                                    >
                                      {task.status === 'COMPLETED' && <Check className="w-3.5 h-3.5 stroke-[3]" />}
                                    </button>

                                    <div className="space-y-0.5">
                                      <div className="flex flex-wrap items-center gap-1.5">
                                        {getTaskTypeBadge(task.taskType)}
                                        {getTaskStatusBadge(task.status)}
                                        <span className="text-[11px] font-bold text-slate-500">Week {task.plannedWeek}</span>
                                      </div>
                                      <p className={`text-xs font-bold ${task.status === 'COMPLETED' || task.status === 'OBSOLETE' ? 'line-through text-slate-500' : 'text-slate-900'}`}>
                                        {task.title}
                                      </p>
                                      <p className="text-[11px] text-slate-600 leading-relaxed">
                                        {task.description}
                                      </p>
                                      {task.note && (
                                        <div className="mt-1 text-[11px] bg-amber-50 text-amber-900 p-1.5 rounded border border-amber-200">
                                          <strong>Note:</strong> {task.note}
                                        </div>
                                      )}
                                    </div>
                                  </div>

                                  <div className="flex items-center gap-1.5 shrink-0 self-center">
                                    <span className="text-[11px] font-bold text-slate-600 bg-slate-100 px-2 py-0.5 rounded">
                                      ~{task.estimatedHours}h
                                    </span>
                                    <button
                                      onClick={() => setActiveResourceModal({ taskId: task.id, taskTitle: task.title })}
                                      className="px-2 py-0.5 text-[11px] font-bold text-indigo-700 bg-indigo-50 hover:bg-indigo-100 rounded border border-indigo-200 transition flex items-center gap-1 cursor-pointer"
                                      title="Recommended learning resources"
                                    >
                                      <BookOpen className="w-3 h-3" />
                                      <span>Resources</span>
                                    </button>
                                    <button
                                      onClick={() => setTaskNoteModal({ taskId: task.id, taskTitle: task.title, note: task.note || '' })}
                                      className="p-1.5 text-slate-400 hover:text-slate-700 rounded transition"
                                      title="Add learning note"
                                    >
                                      <Edit3 className="w-3.5 h-3.5" />
                                    </button>
                                    {task.status !== 'COMPLETED' && task.status !== 'OBSOLETE' && (
                                      <>
                                        <button
                                          onClick={() => {
                                            setTaskMoveModal({ taskId: task.id, taskTitle: task.title, currentWeek: task.plannedWeek });
                                            setMoveWeekInput(task.plannedWeek + 1);
                                          }}
                                          className="px-2 py-0.5 text-[11px] font-bold text-blue-700 hover:bg-blue-50 rounded border border-blue-200 transition"
                                          title="Move task"
                                        >
                                          Move
                                        </button>
                                        <button
                                          onClick={() => setTaskDeferModal({ taskId: task.id, taskTitle: task.title, currentWeek: task.plannedWeek, deferWeeks: 1, reason: '' })}
                                          className="px-2 py-0.5 text-[11px] font-bold text-amber-700 hover:bg-amber-50 rounded border border-amber-200 transition"
                                          title="Defer task"
                                        >
                                          Defer
                                        </button>
                                        <button
                                          onClick={() => setTaskSkipModal({ taskId: task.id, taskTitle: task.title, reason: '' })}
                                          className="px-2 py-0.5 text-[11px] font-bold text-slate-600 hover:bg-slate-100 rounded border border-slate-200 transition"
                                          title="Skip task"
                                        >
                                          Skip
                                        </button>
                                      </>
                                    )}
                                  </div>
                                </div>
                              ))}
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>

      {/* DEFERRED GAPS EXPLANATION CARD */}
      {roadmap.deferredGaps && roadmap.deferredGaps.length > 0 && (
        <div className="p-6 bg-slate-50 rounded-3xl border border-slate-200/90 space-y-3">
          <div className="flex items-start gap-3">
            <Info className="w-5 h-5 text-slate-600 shrink-0 mt-0.5" />
            <div className="space-y-1">
              <h4 className="text-sm font-bold text-slate-900">
                {roadmap.deferredGaps.length} Requirements Deferred Beyond This {roadmap.durationMonths}-Month Plan
              </h4>
              <p className="text-xs text-slate-600 leading-relaxed">
                To keep your plan realistic at {roadmap.weeklyHours} hours/week without burnout, lower-priority skills are scheduled for your next development cycle after completing this roadmap:
              </p>
              <div className="space-y-2 pt-2">
                {roadmap.deferredGaps.map(g => (
                  <div key={g.skillId} className="p-3 bg-white border border-slate-200 rounded-xl flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                    <div>
                      <span className="text-xs font-bold text-slate-800">
                        {g.skillName} (Target Level {g.requiredLevel})
                      </span>
                      <span className="ml-2 px-2 py-0.5 rounded-md text-[10px] font-semibold bg-amber-50 text-amber-800 border border-amber-200">
                        Not yet scheduled · {g.priority}
                      </span>
                      {g.reason && (
                        <p className="text-[11px] text-slate-500 mt-0.5">{g.reason}</p>
                      )}
                    </div>
                    {g.estimatedHours != null && (
                      <span className="text-[11px] font-semibold text-slate-600 shrink-0">
                        ~{g.estimatedHours} hrs needed
                      </span>
                    )}
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}

      {/* ROADMAP VERSION HISTORY MODAL */}
      {isHistoryOpen && (
        <div
          className="fixed inset-0 z-50 bg-slate-950/40 backdrop-blur-xs flex items-center justify-center p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="roadmap-history-title"
          onKeyDown={e => { if (e.key === 'Escape') setIsHistoryOpen(false); }}
        >
          <div className="bg-white rounded-3xl max-w-xl w-full max-h-[85vh] flex flex-col overflow-hidden shadow-xl border border-slate-200">
            <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between gap-3">
              <div>
                <h3 id="roadmap-history-title" className="text-lg font-extrabold text-slate-900">
                  Roadmap Version History
                </h3>
                <p className="text-xs text-slate-500">
                  Archived and current learning plans are preserved with their progress.
                </p>
              </div>
              <button
                onClick={() => setIsHistoryOpen(false)}
                className="p-2 text-slate-400 hover:text-slate-700 hover:bg-slate-100 rounded-xl transition cursor-pointer"
                aria-label="Close version history"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="p-6 overflow-y-auto space-y-3 flex-1">
              {isLoadingHistory ? (
                <div className="py-10 text-center space-y-2">
                  <Loader2 className="w-6 h-6 animate-spin text-blue-600 mx-auto" />
                  <p className="text-xs text-slate-500">Loading roadmap history…</p>
                </div>
              ) : historyError ? (
                <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700">
                  {historyError}
                </div>
              ) : roadmapHistory.length === 0 ? (
                <p className="py-8 text-center text-xs text-slate-500">No roadmap versions recorded yet.</p>
              ) : (
                roadmapHistory.map(item => (
                  <div
                    key={item.id || `${item.careerId}-${item.versionNumber}`}
                    className={`p-4 rounded-2xl border space-y-1.5 ${
                      item.status === 'ACTIVE'
                        ? 'bg-blue-50/50 border-blue-200'
                        : 'bg-slate-50/70 border-slate-200'
                    }`}
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="text-sm font-bold text-slate-900">
                        v{item.versionNumber || 1} — {item.careerTitle}
                      </span>
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
                        item.status === 'ACTIVE'
                          ? 'bg-blue-100 text-blue-800 border-blue-200'
                          : 'bg-slate-200/70 text-slate-700 border-slate-300'
                      }`}>
                        {item.status || 'ARCHIVED'}
                      </span>
                    </div>
                    <p className="text-xs text-slate-600">
                      {item.durationMonths} mo · {item.weeklyHours} hrs/wk · {item.completedTasksCount ?? 0}/{item.totalTasksCount ?? 0} tasks done ({item.progressPercentage ?? 0}%)
                    </p>
                    <div className="flex flex-wrap items-center gap-3 text-[11px] text-slate-500">
                      {item.startDate && <span>Started: {item.startDate}</span>}
                      {item.supersedesRoadmapId && <span>Supersedes: {item.supersedesRoadmapId.slice(0, 8)}</span>}
                      {item.sourceEvaluationId && <span>Eval: {item.sourceEvaluationId.slice(0, 8)}</span>}
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      )}

      {/* REGENERATION MODAL */}
      {isRegenModalOpen && (
        <div className="fixed inset-0 z-50 bg-slate-950/40 backdrop-blur-xs flex items-center justify-center p-4 print:hidden">
          <div className="bg-white rounded-3xl max-w-xl w-full max-h-[90vh] overflow-y-auto p-6 md:p-8 space-y-5 shadow-xl border border-slate-200">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-xl font-bold text-slate-950">Regenerate Roadmap</h3>
                <p className="text-xs text-slate-500 mt-0.5">Personalize duration, capacity, target proficiency, and study preferences</p>
              </div>
              <button
                onClick={() => setIsRegenModalOpen(false)}
                aria-label="Close regenerate modal"
                className="p-2 text-slate-400 hover:text-slate-600 rounded-full"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="space-y-4">
              <div className="space-y-2">
                <label className="text-xs font-bold uppercase tracking-wider text-slate-700 block">
                  1. Desired Proficiency Level
                </label>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                  {[
                    { id: 'BEGINNER' as const, label: 'Beginner', desc: 'Build foundational understanding and guided introductory practice.' },
                    { id: 'INTERMEDIATE' as const, label: 'Intermediate', desc: 'Develop independent working knowledge and meaningful projects.' },
                    { id: 'ADVANCED' as const, label: 'Advanced', desc: 'Handle complex problems and substantial integrated projects.' },
                    { id: 'VERY_ADVANCED' as const, label: 'Very Advanced', desc: 'Deep specialization, complex systems, and advanced problem-solving.' }
                  ].map(lvl => (
                    <button
                      key={lvl.id}
                      type="button"
                      data-testid={`regen-level-${lvl.id}`}
                      onClick={() => setSelectedDesiredLevel(lvl.id)}
                      className={`p-3 rounded-xl border text-left transition cursor-pointer ${
                        selectedDesiredLevel === lvl.id
                          ? 'border-blue-600 bg-blue-50 text-blue-900'
                          : 'border-slate-200 bg-white text-slate-700 hover:border-slate-300'
                      }`}
                    >
                      <div className="text-xs font-bold">{lvl.label}</div>
                      <div className="text-[11px] opacity-80 mt-0.5 leading-snug">{lvl.desc}</div>
                    </button>
                  ))}
                </div>
                <p className="text-[10px] text-slate-500">
                  Selecting a target level sets your learning goal; it does not certify or alter your verified skill evidence.
                </p>
              </div>

              <div className="space-y-2">
                <label className="text-xs font-bold uppercase tracking-wider text-slate-700 block">
                  2. Roadmap Duration
                </label>
                <div className="grid grid-cols-3 gap-2">
                  {[3, 6, 12].map(m => (
                    <button
                      key={m}
                      type="button"
                      data-testid={`regen-duration-${m}`}
                      onClick={() => setSelectedDuration(m as 3 | 6 | 12)}
                      className={`p-3 rounded-xl border text-center font-bold text-xs transition cursor-pointer ${
                        selectedDuration === m
                          ? 'border-blue-600 bg-blue-50 text-blue-700'
                          : 'border-slate-200 bg-white text-slate-700'
                      }`}
                    >
                      {m} Months
                    </button>
                  ))}
                </div>
              </div>

              <div className="space-y-2">
                <label className="text-xs font-bold uppercase tracking-wider text-slate-700 block">
                  3. Weekly Learning Capacity
                </label>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                  {[
                    { h: 4, label: 'Light', range: '3–5 hrs/wk' },
                    { h: 8, label: 'Steady', range: '5–10 hrs/wk' },
                    { h: 15, label: 'Intensive', range: '10–20 hrs/wk' },
                    { h: 25, label: 'Full Focus', range: '20+ hrs/wk' }
                  ].map(opt => (
                    <button
                      key={opt.h}
                      type="button"
                      data-testid={`regen-hours-${opt.h}`}
                      onClick={() => setSelectedWeeklyHours(opt.h)}
                      className={`p-2.5 rounded-xl border text-center text-xs transition cursor-pointer ${
                        selectedWeeklyHours === opt.h
                          ? 'border-blue-600 bg-blue-50 text-blue-700 font-bold'
                          : 'border-slate-200 bg-white text-slate-700'
                      }`}
                    >
                      <div className="font-bold">{opt.label}</div>
                      <div className="text-[10px] opacity-75">{opt.range}</div>
                      <div className="text-[11px] font-semibold mt-0.5">{opt.h} hrs/wk</div>
                    </button>
                  ))}
                </div>
                <div className="flex items-center gap-2 pt-1">
                  <label htmlFor="regen-custom-hours" className="text-[11px] font-semibold text-slate-600">
                    Custom (2–60 hrs/wk):
                  </label>
                  <input
                    id="regen-custom-hours"
                    type="number"
                    min={2}
                    max={60}
                    value={selectedWeeklyHours}
                    onChange={e => setSelectedWeeklyHours(Math.min(60, Math.max(2, Number(e.target.value) || 2)))}
                    className="w-20 px-2.5 py-1 text-xs rounded-lg border border-slate-300 focus:border-blue-500 focus:outline-none"
                  />
                </div>
              </div>

              <div className="space-y-2">
                <label htmlFor="regen-personal-instructions" className="text-xs font-bold uppercase tracking-wider text-slate-700 block">
                  4. Personal Instructions (Optional)
                </label>
                <textarea
                  id="regen-personal-instructions"
                  data-testid="regen-instructions-input"
                  rows={2}
                  maxLength={1000}
                  value={personalInstructions}
                  onChange={e => setPersonalInstructions(e.target.value)}
                  placeholder="e.g., I have university lectures so avoid heavy weekdays. Prefer hands-on projects and testing."
                  className="w-full px-3 py-2 text-xs rounded-xl border border-slate-300 focus:border-blue-500 focus:outline-none"
                />
              </div>

              <div className="p-3 bg-slate-50 rounded-xl border border-slate-200 text-[11px] text-slate-700 space-y-1">
                <div className="font-bold text-slate-900">Selected Requirements Summary</div>
                <div>
                  Goal: <strong>{selectedDesiredLevel.replace('_', ' ')}</strong> &middot;{' '}
                  Duration: <strong>{selectedDuration} months</strong> &middot;{' '}
                  Capacity: <strong>{selectedWeeklyHours} hrs/wk</strong>{' '}
                  (~{(Math.floor(selectedWeeklyHours * (selectedDuration === 3 ? 12 : selectedDuration === 6 ? 24 : 52) * configuredBufferRatio * 10 + 0.5 + 1e-9) / 10)} hrs buffered budget)
                </div>
                {personalInstructions.trim() && (
                  <div className="text-slate-600 italic truncate">&ldquo;{personalInstructions.trim()}&rdquo;</div>
                )}
              </div>

              <div className="p-3 bg-amber-50 rounded-xl border border-amber-200 text-xs text-amber-800">
                <strong>Notice:</strong> Your current roadmap will be archived. Historical progress activity is preserved in the database.
              </div>
            </div>

            <div className="flex items-center justify-end gap-3 pt-2">
              <button
                onClick={() => setIsRegenModalOpen(false)}
                className="px-4 py-2 text-xs font-bold text-slate-600 hover:text-slate-900"
              >
                Cancel
              </button>
              <button
                data-testid="regen-submit-btn"
                onClick={() => handleGenerate(selectedDuration, selectedWeeklyHours, selectedDesiredLevel, personalInstructions)}
                disabled={isGenerating}
                className="px-5 py-2.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-xs transition flex items-center gap-2 cursor-pointer"
              >
                {isGenerating && <Loader2 className="w-4 h-4 animate-spin" />}
                Generate New Plan
              </button>
            </div>
          </div>
        </div>
      )}

      {/* TASK NOTE MODAL */}
      {taskNoteModal && (
        <div className="fixed inset-0 z-50 bg-slate-950/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-md w-full p-6 space-y-4 shadow-xl border border-slate-200">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold text-slate-900">Add Learning Note</h3>
              <button onClick={() => setTaskNoteModal(null)} className="p-1 text-slate-400 hover:text-slate-600">
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-xs text-slate-500">{taskNoteModal.taskTitle}</p>
            <textarea
              value={taskNoteModal.note}
              onChange={e => setTaskNoteModal({ ...taskNoteModal, note: e.target.value })}
              placeholder="Record your implementation notes, code repository links, or reflections..."
              rows={4}
              className="w-full p-3 rounded-xl border border-slate-300 text-xs text-slate-900 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
            />
            <div className="flex justify-end gap-2">
              <button
                onClick={() => setTaskNoteModal(null)}
                className="px-4 py-2 text-xs font-bold text-slate-600 hover:text-slate-900"
              >
                Cancel
              </button>
              <button
                onClick={handleSaveNote}
                disabled={isOperating}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl transition"
              >
                Save Note
              </button>
            </div>
          </div>
        </div>
      )}

      {/* TASK MOVE MODAL */}
      {taskMoveModal && (
        <div className="fixed inset-0 z-50 bg-slate-950/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-sm w-full p-6 space-y-4 shadow-xl border border-slate-200">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold text-slate-900">Reschedule Task</h3>
              <button onClick={() => setTaskMoveModal(null)} className="p-1 text-slate-400 hover:text-slate-600">
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-xs text-slate-500">{taskMoveModal.taskTitle}</p>
            <div className="space-y-2">
              <label className="text-xs font-semibold text-slate-700 block">
                Target Week (1 to {roadmap.durationWeeks})
              </label>
              <input
                type="number"
                min={1}
                max={roadmap.durationWeeks}
                value={moveWeekInput}
                onChange={e => setMoveWeekInput(parseInt(e.target.value) || 1)}
                className="w-full p-3 rounded-xl border border-slate-300 text-sm font-bold text-slate-900 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                onClick={() => setTaskMoveModal(null)}
                className="px-4 py-2 text-xs font-bold text-slate-600 hover:text-slate-900"
              >
                Cancel
              </button>
              <button
                onClick={() => handleMoveTask(taskMoveModal.taskId, moveWeekInput)}
                disabled={isOperating}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl transition"
              >
                Move Task
              </button>
            </div>
          </div>
        </div>
      )}

      {/* TASK SKIP MODAL */}
      {taskSkipModal && (
        <div className="fixed inset-0 z-50 bg-slate-950/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-sm w-full p-6 space-y-4 shadow-xl border border-slate-200">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold text-slate-900">Skip Task</h3>
              <button onClick={() => setTaskSkipModal(null)} className="p-1 text-slate-400 hover:text-slate-600">
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-xs text-slate-500">{taskSkipModal.taskTitle}</p>
            <div className="p-3 bg-amber-50 rounded-xl border border-amber-200 text-xs text-amber-900">
              Skipping records this task without awarding progress or inflating completion metrics.
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-semibold text-slate-700 block">
                Reason for skipping (optional)
              </label>
              <input
                type="text"
                placeholder="e.g. Already familiar, covered at work"
                value={taskSkipModal.reason}
                onChange={e => setTaskSkipModal({ ...taskSkipModal, reason: e.target.value })}
                className="w-full p-2.5 rounded-xl border border-slate-300 text-xs text-slate-900 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                onClick={() => setTaskSkipModal(null)}
                className="px-4 py-2 text-xs font-bold text-slate-600 hover:text-slate-900"
              >
                Cancel
              </button>
              <button
                onClick={handleSkipTask}
                disabled={isOperating}
                className="px-4 py-2 bg-amber-600 hover:bg-amber-700 text-white font-bold text-xs rounded-xl transition flex items-center gap-1.5"
              >
                {isOperating && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                Confirm Skip
              </button>
            </div>
          </div>
        </div>
      )}

      {/* TASK DEFER MODAL */}
      {taskDeferModal && (
        <div className="fixed inset-0 z-50 bg-slate-950/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-sm w-full p-6 space-y-4 shadow-xl border border-slate-200">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold text-slate-900">Defer Task</h3>
              <button onClick={() => setTaskDeferModal(null)} className="p-1 text-slate-400 hover:text-slate-600">
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-xs text-slate-500">{taskDeferModal.taskTitle}</p>
            <div className="p-3 bg-blue-50 rounded-xl border border-blue-200 text-xs text-blue-900">
              Currently scheduled for <strong>Week {taskDeferModal.currentWeek}</strong>. The system will reschedule it to the next week with available capacity.
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-semibold text-slate-700 block">
                Defer by weeks (minimum 1)
              </label>
              <input
                type="number"
                min={1}
                max={Math.max(1, (roadmap?.durationWeeks || 24) - taskDeferModal.currentWeek)}
                value={taskDeferModal.deferWeeks}
                onChange={e => setTaskDeferModal({ ...taskDeferModal, deferWeeks: Math.max(1, parseInt(e.target.value) || 1) })}
                className="w-full p-2.5 rounded-xl border border-slate-300 text-xs font-bold text-slate-900 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-semibold text-slate-700 block">
                Reason (optional)
              </label>
              <input
                type="text"
                placeholder="e.g. Prioritizing current milestone first"
                value={taskDeferModal.reason}
                onChange={e => setTaskDeferModal({ ...taskDeferModal, reason: e.target.value })}
                className="w-full p-2.5 rounded-xl border border-slate-300 text-xs text-slate-900 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                onClick={() => setTaskDeferModal(null)}
                className="px-4 py-2 text-xs font-bold text-slate-600 hover:text-slate-900"
              >
                Cancel
              </button>
              <button
                onClick={handleDeferTask}
                disabled={isOperating}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl transition flex items-center gap-1.5"
              >
                {isOperating && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                Defer Task
              </button>
            </div>
          </div>
        </div>
      )}
      {/* LEARNING RESOURCES MODAL */}
      {activeResourceModal && (
        <LearningResourcesModal
          isOpen={!!activeResourceModal}
          onClose={() => setActiveResourceModal(null)}
          title={activeResourceModal.taskTitle}
          subtitle="Curated, verified learning materials to master this roadmap task"
          type="task"
          targetId={activeResourceModal.taskId}
        />
      )}

      {/* AI GROUNDED ROADMAP EXPLANATION MODAL */}
      <AiExplanationModal
        isOpen={aiModalOpen}
        onClose={() => setAiModalOpen(false)}
        isLoading={aiLoading}
        data={aiData}
        error={aiError}
        onRetry={triggerRoadmapAiExplanation}
        contextTitle={roadmap ? `Roadmap Focus: ${roadmap.careerTitle}` : 'Adaptive Roadmap Explanation'}
        contextSubtitle="Topological milestone sequencing explained using Gemini intelligence"
      />
    </div>
  );
};
