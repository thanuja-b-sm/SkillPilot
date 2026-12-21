import React, { useState, useEffect } from 'react';
import { 
  X, 
  ExternalLink, 
  Bookmark, 
  BookmarkCheck, 
  CheckCircle2, 
  Clock, 
  ShieldCheck, 
  Loader2, 
  ThumbsUp, 
  ThumbsDown, 
  AlertCircle, 
  BookOpen, 
  Sparkles, 
  HelpCircle 
} from 'lucide-react';
import { LearningResource } from '../types';
import { learningResourceApi } from '../api';
import { aiApi, AiStructuredResponse } from '../api/ai.api';
import { AiExplanationModal } from './AiExplanationModal';

interface LearningResourcesModalProps {
  isOpen: boolean;
  onClose: () => void;
  title: string;
  subtitle?: string;
  type: 'task' | 'skill';
  targetId: string;
  statusContext?: 'UNASSESSED' | 'SIGNIFICANT_GAP' | 'AT_BENCHMARK' | 'GAP' | string;
}

export const LearningResourcesModal: React.FC<LearningResourcesModalProps> = ({
  isOpen,
  onClose,
  title,
  subtitle,
  type,
  targetId,
  statusContext
}) => {
  const [resources, setResources] = useState<LearningResource[]>([]);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [savedResourceIds, setSavedResourceIds] = useState<Set<string>>(new Set());
  const [feedbackGiven, setFeedbackGiven] = useState<Record<string, 'HELPFUL' | 'NOT_HELPFUL'>>({});

  // AI Grounded Resource Guidance State
  const [aiModalOpen, setAiModalOpen] = useState(false);
  const [aiLoading, setAiLoading] = useState(false);
  const [aiData, setAiData] = useState<AiStructuredResponse | null>(null);
  const [aiError, setAiError] = useState<string | null>(null);

  const triggerResourceAiGuidance = async () => {
    setAiModalOpen(true);
    setAiLoading(true);
    setAiError(null);
    setAiData(null);
    try {
      const res = await aiApi.guideResources(
        type === 'task' ? targetId : undefined,
        type === 'skill' ? targetId : undefined
      );
      setAiData(res);
    } catch (err: any) {
      setAiError(err?.message || 'Failed to generate learning resource guidance');
    } finally {
      setAiLoading(false);
    }
  };

  useEffect(() => {
    if (!isOpen || !targetId) return;

    let isMounted = true;
    setIsLoading(true);
    setError(null);

    const fetchResources = async () => {
      try {
        const data = type === 'task' 
          ? await learningResourceApi.getByTask(targetId)
          : await learningResourceApi.getBySkill(targetId);
        
        if (isMounted) {
          setResources(data || []);
          // Pre-populate saved status
          const savedSet = new Set<string>();
          (data || []).forEach(r => {
            if (r.isSaved) savedSet.add(r.id);
          });
          setSavedResourceIds(savedSet);
        }
      } catch (err) {
        if (isMounted) {
          setError(err instanceof Error ? err.message : 'Failed to load resources.');
        }
      } finally {
        if (isMounted) {
          setIsLoading(false);
        }
      }
    };

    fetchResources();

    return () => {
      isMounted = false;
    };
  }, [isOpen, targetId, type]);

  if (!isOpen) return null;

  const handleOpenLink = (resource: LearningResource) => {
    // Open verified URL in safe new tab
    window.open(resource.url, '_blank', 'noopener,noreferrer');
    
    // Asynchronously record interaction signal (non-blocking)
    learningResourceApi.track(
      resource.id, 
      { interactionType: 'OPENED' }, 
      type === 'task' ? targetId : undefined
    ).catch(() => {});
  };

  const handleToggleSave = async (resource: LearningResource) => {
    const isCurrentlySaved = savedResourceIds.has(resource.id);
    const newSaved = new Set(savedResourceIds);
    if (isCurrentlySaved) {
      newSaved.delete(resource.id);
    } else {
      newSaved.add(resource.id);
    }
    setSavedResourceIds(newSaved);

    try {
      await learningResourceApi.track(
        resource.id,
        { interactionType: isCurrentlySaved ? 'UNSAVED' : 'SAVED' },
        type === 'task' ? targetId : undefined
      );
    } catch {
      // Revert on failure
      setSavedResourceIds(savedResourceIds);
    }
  };

  const handleFeedback = async (resource: LearningResource, feedback: 'HELPFUL' | 'NOT_HELPFUL') => {
    if (feedbackGiven[resource.id] === feedback) return;
    setFeedbackGiven(prev => ({ ...prev, [resource.id]: feedback }));

    try {
      await learningResourceApi.track(
        resource.id,
        { interactionType: 'OPENED', feedback },
        type === 'task' ? targetId : undefined
      );
    } catch {
      // Ignore background tracking error
    }
  };

  const getDifficultyColor = (diff: string) => {
    switch (diff) {
      case 'BEGINNER': return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'INTERMEDIATE': return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'ADVANCED': return 'bg-purple-50 text-purple-700 border-purple-200';
      default: return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  };

  const getAccessBadge = (access: string, isFree?: boolean | null) => {
    if (access === 'FREE' || isFree === true) {
      return <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800">Free</span>;
    }
    if (access === 'FREEMIUM') {
      return <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-amber-100 text-amber-800">Freemium</span>;
    }
    if (access === 'PAID') {
      return <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-rose-100 text-rose-800">Paid</span>;
    }
    return <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-slate-100 text-slate-600">Access Info Pending</span>;
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div 
        className="bg-white rounded-3xl shadow-2xl border border-slate-200 w-full max-w-2xl max-h-[90vh] flex flex-col overflow-hidden animate-in zoom-in-95 duration-200"
        role="dialog"
        aria-modal="true"
      >
        {/* Modal Header */}
        <div className="px-6 py-5 border-b border-slate-100 flex items-start justify-between gap-4 bg-gradient-to-r from-slate-50 to-white">
          <div className="space-y-1 min-w-0">
            <div className="flex items-center gap-2">
              <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
                <BookOpen className="w-4 h-4" />
              </div>
              <div>
                <span className="text-[11px] font-bold uppercase tracking-wider text-blue-600">
                  {type === 'task' ? 'Task Learning Resources' : 'Skill Learning Resources'}
                </span>
                <h3 className="text-lg font-bold text-slate-900 truncate">
                  {title}
                </h3>
              </div>
            </div>
            {subtitle && (
              <p className="text-xs text-slate-500 pl-10">
                {subtitle}
              </p>
            )}
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              onClick={triggerResourceAiGuidance}
              className="px-3 py-1.5 bg-gradient-to-r from-indigo-600 to-cyan-600 hover:from-indigo-500 hover:to-cyan-500 text-white text-xs font-bold rounded-xl flex items-center gap-1.5 transition shadow-xs cursor-pointer"
              title="Get AI learning guidance for this topic"
            >
              <Sparkles className="w-3.5 h-3.5 text-cyan-200" />
              <span>AI Guidance</span>
            </button>
            <button
              onClick={onClose}
              className="p-2 text-slate-400 hover:text-slate-700 hover:bg-slate-100 rounded-xl transition cursor-pointer"
              aria-label="Close dialog"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {/* Diagnostic Context Alert (if applicable) */}
        {statusContext === 'UNASSESSED' && (
          <div className="mx-6 mt-4 p-3 rounded-xl bg-slate-50 border border-slate-200 flex items-start gap-2.5 text-xs text-slate-700">
            <HelpCircle className="w-4 h-4 text-slate-500 shrink-0 mt-0.5" />
            <div>
              <span className="font-bold text-slate-900">Unassessed Skill: </span>
              These curated resources introduce foundational concepts. You can explore them before taking your diagnostic self-assessment.
            </div>
          </div>
        )}
        {statusContext === 'AT_BENCHMARK' && (
          <div className="mx-6 mt-4 p-3 rounded-xl bg-emerald-50 border border-emerald-200 flex items-start gap-2.5 text-xs text-emerald-900">
            <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
            <div>
              <span className="font-bold">Benchmark Already Met: </span>
              These advanced references and guides are provided for ongoing mastery and architectural deep dives.
            </div>
          </div>
        )}

        {/* Modal Body / Resources List */}
        <div className="p-6 overflow-y-auto space-y-4 flex-1">
          {isLoading ? (
            <div className="py-16 text-center space-y-3">
              <Loader2 className="w-8 h-8 animate-spin text-blue-600 mx-auto" />
              <p className="text-xs text-slate-500 font-medium">
                Resolving trustworthy learning resources…
              </p>
            </div>
          ) : error ? (
            <div className="py-12 text-center space-y-2">
              <AlertCircle className="w-8 h-8 text-rose-500 mx-auto" />
              <p className="text-xs text-rose-600 font-semibold">{error}</p>
            </div>
          ) : resources.length === 0 ? (
            <div className="py-14 text-center space-y-3 bg-slate-50 rounded-2xl border border-dashed border-slate-200 p-6">
              <BookOpen className="w-8 h-8 text-slate-400 mx-auto" />
              <p className="text-sm font-bold text-slate-700">No resources linked yet</p>
              <p className="text-xs text-slate-500 max-w-sm mx-auto">
                No verified learning materials are currently attached to this item in the catalog.
              </p>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="flex items-center justify-between text-xs text-slate-500 px-1">
                <span className="font-medium">
                  {resources.length} verified {resources.length === 1 ? 'material' : 'materials'} available
                </span>
                <span className="text-[11px] text-slate-400">
                  Ranked by relevance & trust
                </span>
              </div>

              {resources.map((resource) => {
                const isSaved = savedResourceIds.has(resource.id);
                const feedback = feedbackGiven[resource.id];

                return (
                  <div 
                    key={resource.id}
                    className="p-4 rounded-2xl border border-slate-200 bg-white hover:border-blue-300 transition-all shadow-xs space-y-3"
                  >
                    {/* Top Row: Provider, Badges */}
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="text-[11px] font-bold text-slate-700 bg-slate-100 px-2 py-0.5 rounded-md">
                          {resource.provider}
                        </span>
                        <span className="text-[10px] font-bold uppercase tracking-wider px-2 py-0.5 rounded-md bg-blue-50 text-blue-700 border border-blue-100">
                          {resource.resourceType}
                        </span>
                        <span className={`text-[10px] font-semibold px-2 py-0.5 rounded-md border ${getDifficultyColor(resource.difficulty)}`}>
                          {resource.difficulty.replace('_', ' ')}
                        </span>
                        {getAccessBadge(resource.accessType, resource.isFree)}
                      </div>

                      <div className="flex items-center gap-2 text-xs text-slate-500">
                        {resource.estimatedMinutes && (
                          <span className="flex items-center gap-1 text-[11px]">
                            <Clock className="w-3 h-3 text-slate-400" />
                            ~{resource.estimatedMinutes} min
                          </span>
                        )}
                        {resource.lastVerifiedAt && (
                          <span className="flex items-center gap-1 text-[11px] text-emerald-600 font-medium" title="Verified active source">
                            <ShieldCheck className="w-3.5 h-3.5" />
                            Verified
                          </span>
                        )}
                      </div>
                    </div>

                    {/* Middle: Title & Description */}
                    <div>
                      <h4 className="text-sm font-bold text-slate-900 leading-snug">
                        {resource.title}
                      </h4>
                      {resource.description && (
                        <p className="text-xs text-slate-600 mt-1 line-clamp-2 leading-relaxed">
                          {resource.description}
                        </p>
                      )}
                    </div>

                    {/* Why Recommended Callout */}
                    {resource.whyRecommended && (
                      <div className="p-2.5 rounded-xl bg-amber-50/70 border border-amber-200/80 flex items-start gap-2 text-xs text-amber-900">
                        <Sparkles className="w-3.5 h-3.5 text-amber-600 shrink-0 mt-0.5" />
                        <div>
                          <strong className="font-semibold text-amber-950">Why this resource: </strong>
                          <span className="text-amber-900">{resource.whyRecommended}</span>
                        </div>
                      </div>
                    )}

                    {/* Bottom Actions: Open Link, Save, Feedback */}
                    <div className="pt-2 border-t border-slate-100 flex items-center justify-between gap-3">
                      <div className="flex items-center gap-2">
                        <button
                          onClick={() => handleOpenLink(resource)}
                          className="px-3 py-1.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-xs transition flex items-center gap-1.5 cursor-pointer"
                        >
                          <span>Open Resource</span>
                          <ExternalLink className="w-3.5 h-3.5" />
                        </button>

                        <button
                          onClick={() => handleToggleSave(resource)}
                          className={`px-3 py-1.5 rounded-xl text-xs font-semibold border transition flex items-center gap-1.5 cursor-pointer ${
                            isSaved 
                              ? 'bg-blue-50 border-blue-200 text-blue-700' 
                              : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-50'
                          }`}
                          title={isSaved ? 'Remove from saved' : 'Save for later'}
                        >
                          {isSaved ? (
                            <>
                              <BookmarkCheck className="w-3.5 h-3.5 text-blue-600" />
                              <span>Saved</span>
                            </>
                          ) : (
                            <>
                              <Bookmark className="w-3.5 h-3.5 text-slate-500" />
                              <span>Save</span>
                            </>
                          )}
                        </button>
                      </div>

                      {/* Helpful / Not Helpful Feedback */}
                      <div className="flex items-center gap-1">
                        <button
                          onClick={() => handleFeedback(resource, 'HELPFUL')}
                          className={`p-1.5 rounded-lg text-slate-400 hover:text-slate-700 transition cursor-pointer ${
                            feedback === 'HELPFUL' ? 'text-emerald-600 bg-emerald-50' : 'hover:bg-slate-100'
                          }`}
                          title="Helpful resource"
                        >
                          <ThumbsUp className="w-3.5 h-3.5" />
                        </button>
                        <button
                          onClick={() => handleFeedback(resource, 'NOT_HELPFUL')}
                          className={`p-1.5 rounded-lg text-slate-400 hover:text-slate-700 transition cursor-pointer ${
                            feedback === 'NOT_HELPFUL' ? 'text-rose-600 bg-rose-50' : 'hover:bg-slate-100'
                          }`}
                          title="Not helpful"
                        >
                          <ThumbsDown className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Footer: Evidence & Proficiency Boundary Callout */}
        <div className="px-6 py-3.5 bg-slate-50 border-t border-slate-200 text-[11px] text-slate-500 flex items-start gap-2">
          <ShieldCheck className="w-4 h-4 text-blue-600 shrink-0 mt-0.5" />
          <p className="leading-relaxed">
            <strong className="text-slate-700 font-semibold">Evidence Integrity Boundary: </strong>
            Learning materials are intended to help you study. External resource consumption does not automatically grant certified skill proficiency levels or alter roadmap task completion without evidence.
          </p>
        </div>
      </div>

      {/* AI GROUNDED RESOURCE GUIDANCE MODAL */}
      <AiExplanationModal
        isOpen={aiModalOpen}
        onClose={() => setAiModalOpen(false)}
        isLoading={aiLoading}
        data={aiData}
        error={aiError}
        onRetry={triggerResourceAiGuidance}
        contextTitle={`Curriculum Guidance: ${title}`}
        contextSubtitle="Curriculum recommendations & study strategy contextualized by Gemini"
      />
    </div>
  );
};
