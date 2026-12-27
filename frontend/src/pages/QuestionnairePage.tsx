import React, { useState, useEffect } from 'react';
import { useApp } from '../context/AppContext';
import { 
  HelpCircle, 
  ArrowLeft, 
  ArrowRight, 
  CheckCircle2, 
  RotateCcw, 
  BarChart2, 
  Bookmark
} from 'lucide-react';

import { discoveryApi } from '../api';
import { QuestionItem } from '../types';

export interface QuestionnairePageProps {
  onComplete?: () => void;
  onBackToPreviousStep?: () => void;
  isEmbeddedInDiscovery?: boolean;
}

export const QuestionnairePage: React.FC<QuestionnairePageProps> = ({
  onComplete,
  onBackToPreviousStep,
  isEmbeddedInDiscovery = false
}) => {
  const { navigateTo, userRole, token, showToast } = useApp();

  const [questionnaire, setQuestionnaire] = useState<QuestionItem[]>([]);
  const [questionnaireAnswers, setQuestionnaireAnswers] = useState<Record<string, string | string[]>>({});
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [currentStep, setCurrentStep] = useState(0);
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Load questions and existing answers from API
  useEffect(() => {
    let isMounted = true;
    async function loadData() {
      setIsLoading(true);
      try {
        const questions = await discoveryApi.getQuestions();
        if (!isMounted) return;
        setQuestionnaire(Array.isArray(questions) ? questions : []);

        if (userRole !== 'guest' && token) {
          try {
            const userAnswers = await discoveryApi.getUserAnswers();
            if (isMounted && Array.isArray(userAnswers)) {
              const answersMap: Record<string, string | string[]> = {};
              userAnswers.forEach(ans => {
                const optIds = Array.isArray(ans.selectedOptionIds) ? ans.selectedOptionIds : [];
                if (optIds.length > 0) {
                  answersMap[ans.questionId] = optIds.length === 1 ? optIds[0] : optIds;
                }
              });
              setQuestionnaireAnswers(answersMap);
            }
          } catch {
            // Ignore answer restoration failure
          }
        }
      } catch (err) {
        console.warn('Failed to load questionnaire:', err);
      } finally {
        if (isMounted) setIsLoading(false);
      }
    }
    loadData();
    return () => { isMounted = false; };
  }, [userRole, token]);

  const totalSteps = questionnaire.length;
  const currentQuestion = questionnaire[currentStep];

  const currentAnswer = questionnaireAnswers[currentQuestion?.id] || (currentQuestion?.type === 'multiple' ? [] : '');

  const progressPercentage = totalSteps > 0 ? Math.round(((currentStep + 1) / totalSteps) * 100) : 0;

  const handleSingleSelect = (optionId: string) => {
    setQuestionnaireAnswers(prev => ({ ...prev, [currentQuestion.id]: optionId }));
  };

  const handleMultipleToggle = (optionId: string) => {
    const list = Array.isArray(currentAnswer) ? [...currentAnswer] : [];
    if (list.includes(optionId)) {
      setQuestionnaireAnswers(prev => ({ ...prev, [currentQuestion.id]: list.filter(id => id !== optionId) }));
    } else {
      setQuestionnaireAnswers(prev => ({ ...prev, [currentQuestion.id]: [...list, optionId] }));
    }
  };

  const resetQuestionnaire = async () => {
    if (userRole === 'guest' || !token) {
      setQuestionnaireAnswers({});
      showToast('Assessment draft cleared.', 'success');
      return;
    }
    try {
      await discoveryApi.resetAnswers();
      setQuestionnaireAnswers({});
      showToast('Assessment reset. Complete it again to refresh career analysis.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'The assessment could not be reset.', 'error');
    }
  };

  const handleNext = async () => {
    const answer = questionnaireAnswers[currentQuestion.id];
    const answered = Array.isArray(answer) ? answer.length > 0 : Boolean(answer);
    if (!answered) return;

    if (currentStep < totalSteps - 1) {
      setCurrentStep(prev => prev + 1);
      return;
    }

    if (userRole === 'guest' || !token) {
      showToast('Please sign in before submitting your assessment.', 'warning');
      return;
    }

    const answersPayload = Object.entries(questionnaireAnswers)
      .map(([questionId, ans]) => ({
        questionId,
        selectedOptionIds: Array.isArray(ans) ? ans : [ans]
      }))
      .filter(item => item.selectedOptionIds.length > 0 && item.selectedOptionIds.every(Boolean));

    if (answersPayload.length !== questionnaire.length) {
      showToast(`Please answer all ${questionnaire.length} assessment questions before calculating matches.`, 'warning');
      return;
    }

    setIsSubmitting(true);
    try {
      await discoveryApi.submitAnswers(answersPayload);
      showToast('Assessment submitted. Your career matches have been recalculated.', 'success');
      if (onComplete) {
        onComplete();
      } else {
        navigateTo('results');
      }
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Assessment submission failed.', 'error');
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleBack = () => {
    if (currentStep > 0) {
      setCurrentStep(prev => prev - 1);
    } else if (currentStep === 0 && onBackToPreviousStep) {
      onBackToPreviousStep();
    }
  };


  if (!questionnaire || questionnaire.length === 0 || !currentQuestion) {
    return (
      <div className="max-w-2xl mx-auto my-12 p-8 bg-white rounded-3xl border border-slate-200 text-center space-y-4 shadow-md">
        <HelpCircle className="w-12 h-12 text-slate-400 mx-auto" />
        <h2 className="text-xl font-bold text-slate-900">Assessment unavailable</h2>
        <p className="text-xs text-slate-500">There are no active assessment questions available right now. Please try again later.</p>
        <button
          onClick={() => navigateTo('results')}
          className="px-5 py-2.5 bg-blue-600 text-white font-bold text-xs rounded-xl cursor-pointer"
        >
          View Target Career Selection
        </button>
      </div>
    );
  }

  return (
    <div className="max-w-3xl mx-auto space-y-8 text-left pb-16">
      {/* Wizard Header Card */}
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-slate-200/90 shadow-md space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-4 border-b border-slate-100">
          <div>
            <div className="flex items-center gap-2">
              <span className="text-xs font-bold text-blue-600 bg-blue-50 px-2.5 py-0.5 rounded-md border border-blue-100">
                {isEmbeddedInDiscovery ? 'Discovery Step 5 of 5' : 'Discovery Wizard'}
              </span>
              <span className="text-xs text-slate-500 font-medium">
                {isEmbeddedInDiscovery ? `Assessment Q${currentStep + 1} of ${totalSteps}` : `Step ${currentStep + 1} of ${totalSteps}`}
              </span>
            </div>
            <h1 className="text-xl font-bold text-slate-950 mt-1">Career Intelligence Questionnaire</h1>
          </div>

          <div className="flex items-center gap-2">
            <button
              onClick={resetQuestionnaire}
              className="px-3 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-semibold rounded-xl flex items-center gap-1 transition-colors"
            >
              <RotateCcw className="w-3.5 h-3.5" /> Reset
            </button>
            <span
              className="px-3 py-1.5 bg-emerald-50 text-emerald-800 border border-emerald-200 text-xs font-semibold rounded-xl flex items-center gap-1"
              title="Answers are kept as a draft until you submit the assessment"
            >
              <Bookmark className="w-3.5 h-3.5 text-emerald-600" /> Draft Saved
            </span>
          </div>
        </div>

        {/* Progress Bar */}
        <div className="space-y-1">
          <div className="flex justify-between text-xs font-semibold text-slate-600">
            <span>{currentQuestion.section}</span>
            <span>{progressPercentage}% Complete</span>
          </div>
          <div className="w-full h-2.5 bg-slate-100 rounded-full overflow-hidden">
            <div 
              className="h-full bg-blue-600 rounded-full transition-all duration-300"
              style={{ width: `${progressPercentage}%` }}
            />
          </div>
        </div>
      </div>

      {/* Main Question Card */}
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-slate-200/90 shadow-lg space-y-6">
        <div className="space-y-2">
          <span className="text-xs font-bold text-slate-400 uppercase tracking-wider">
            {currentQuestion.section}
          </span>
          <h2 className="text-lg sm:text-xl font-bold text-slate-950 leading-snug">
            {currentQuestion.question}
          </h2>
          {currentQuestion.description && (
            <p className="text-xs text-slate-500">{currentQuestion.description}</p>
          )}
        </div>

        {/* Options List */}
        <div className="space-y-3 pt-2">
          {currentQuestion.options.map(opt => {
            const isSelected = currentQuestion.type === 'multiple'
              ? Array.isArray(currentAnswer) && currentAnswer.includes(opt.id)
              : currentAnswer === opt.id;

            return (
              <div
                key={opt.id}
                onClick={() => {
                  if (currentQuestion.type === 'multiple') {
                    handleMultipleToggle(opt.id);
                  } else {
                    handleSingleSelect(opt.id);
                  }
                }}
                className={`p-4 rounded-2xl border cursor-pointer transition-all flex items-start gap-3.5 ${
                  isSelected
                    ? 'bg-blue-50/80 border-blue-500 shadow-xs ring-1 ring-blue-500/30'
                    : 'bg-slate-50/60 border-slate-200 hover:bg-slate-100/80'
                }`}
              >
                <div className={`w-5 h-5 rounded-full flex items-center justify-center shrink-0 mt-0.5 border ${
                  isSelected 
                    ? 'bg-blue-600 border-blue-600 text-white' 
                    : 'border-slate-300 bg-white'
                }`}>
                  {isSelected && <CheckCircle2 className="w-3.5 h-3.5" />}
                </div>

                <div className="flex-1 text-xs">
                  <p className={`font-semibold ${isSelected ? 'text-blue-950' : 'text-slate-800'}`}>
                    {opt.text}
                  </p>
                  {opt.associatedSkills.length > 0 && (
                    <div className="mt-2 flex flex-wrap items-center gap-1">
                      <span className="text-[10px] text-slate-400 font-medium">Impacts:</span>
                      {opt.associatedSkills.map(sk => (
                        <span key={sk.skillId} className="text-[10px] bg-slate-200/70 text-slate-700 px-1.5 py-0.5 rounded font-medium">
                          {sk.skillId} (+{sk.weight})
                        </span>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            );
          })}
        </div>

        {/* Wizard Navigation Footer */}
        <div className="pt-6 border-t border-slate-100 flex items-center justify-between gap-4">
          <button
            onClick={handleBack}
            disabled={currentStep === 0 && !onBackToPreviousStep}
            className={`px-4 py-2.5 rounded-xl font-semibold text-xs flex items-center gap-2 transition-colors ${
              currentStep === 0 && !onBackToPreviousStep
                ? 'opacity-40 cursor-not-allowed bg-slate-100 text-slate-400'
                : 'bg-slate-100 hover:bg-slate-200 text-slate-800 cursor-pointer'
            }`}
          >
            <ArrowLeft className="w-4 h-4" /> {currentStep === 0 && isEmbeddedInDiscovery ? 'Back to Skills' : 'Previous'}
          </button>

          <button
            onClick={handleNext}
            disabled={isSubmitting || !(Array.isArray(currentAnswer) ? currentAnswer.length > 0 : Boolean(currentAnswer))}
            className="px-6 py-2.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-xs transition-colors flex items-center gap-2 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            <span>{isSubmitting ? 'Calculating…' : currentStep === totalSteps - 1 ? 'Calculate Matches' : 'Next Question'}</span>
            {currentStep === totalSteps - 1 ? <BarChart2 className="w-4 h-4" /> : <ArrowRight className="w-4 h-4" />}
          </button>
        </div>
      </div>
    </div>
  );
};
