import React, { useState, useEffect, useMemo, useRef } from 'react';
import { useApp } from '../context/AppContext';
import { 
  CareerCategory, 
  Career, 
  CareerInterestPreference, 
  RelevantSkill 
} from '../types';
import { careersApi, interestsApi, skillsApi } from '../services/api';

// Discovery Flow Steps
import { InterestDiscoveryStep } from './discovery/InterestDiscoveryStep';
import { CareerDirectionStep } from './discovery/CareerDirectionStep';
import { SkillDiscoveryStep } from './discovery/SkillDiscoveryStep';
import { SkillAssessmentStep } from './discovery/SkillAssessmentStep';
import { CareerAssessmentStep } from './discovery/CareerAssessmentStep';

import { 
  Compass, 
  Sparkles, 
  AlertCircle, 
  CheckCircle2, 
  ArrowRight, 
  BarChart2, 
  Layers,
  RotateCcw
} from 'lucide-react';

export const CareerDiscoveryPage: React.FC = () => {
  const { userRole, showToast, setUserProfile, navigateTo } = useApp();

  // Wizard Navigation
  const [currentStep, setCurrentStep] = useState<number>(() => {
    const params = new URLSearchParams(window.location.search);
    if (params.get('step') === 'assessment') return 5;
    const s = parseInt(params.get('step') || '1', 10);
    return isNaN(s) ? 1 : Math.max(1, Math.min(5, s));
  });
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const isSubmittingRef = useRef<boolean>(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isJourneyComplete, setIsJourneyComplete] = useState<boolean>(false);

  useEffect(() => {
    const syncStepFromUrl = () => {
      const params = new URLSearchParams(window.location.search);
      if (params.get('step') === 'assessment') {
        setCurrentStep(5);
      }
    };
    syncStepFromUrl();
    window.addEventListener('popstate', syncStepFromUrl);
    return () => window.removeEventListener('popstate', syncStepFromUrl);
  }, []);

  // Step 1: Interest Domains
  const [categories, setCategories] = useState<CareerCategory[]>([]);
  const [selectedDomains, setSelectedDomains] = useState<string[]>([]);

  // Step 2: Career Directions
  const [careersList, setCareersList] = useState<Career[]>([]);
  const [careerPreferences, setCareerPreferences] = useState<Record<string, CareerInterestPreference>>({});

  // Step 3: Relevant Skills
  const [relevantSkills, setRelevantSkills] = useState<RelevantSkill[]>([]);

  // Step 4: Skill Self-Assessment
  const [skillRatings, setSkillRatings] = useState<Record<string, number>>({});
  const [activeSkillIndex, setActiveSkillIndex] = useState<number>(0);

  // -------------------------------------------------------------
  // Initial Data Load & State Restoration from Backend
  // -------------------------------------------------------------
  useEffect(() => {
    let isMounted = true;
    async function loadInitialData() {
      setIsLoading(true);
      setErrorMessage(null);
      try {
        const cats = await careersApi.getCategories();
        if (!isMounted) return;
        setCategories(cats);

        // Restore saved interests and user skills from server if authenticated
        if (userRole !== 'guest') {
          try {
            const [savedInterests, existingSkills] = await Promise.all([
              interestsApi.get(),
              skillsApi.getUserSkills()
            ]);

            if (isMounted) {
              if (savedInterests?.domains && savedInterests.domains.length > 0) {
                setSelectedDomains(savedInterests.domains);
              }
              if (savedInterests?.careerInterests && savedInterests.careerInterests.length > 0) {
                const prefs: Record<string, CareerInterestPreference> = {};
                savedInterests.careerInterests.forEach(item => {
                  prefs[item.careerId] = item.preference;
                });
                setCareerPreferences(prefs);
              }

              if (existingSkills && existingSkills.length > 0) {
                const ratingsMap: Record<string, number> = {};
                existingSkills.forEach(us => {
                  if (us.skillId) {
                    ratingsMap[us.skillId] = us.level;
                  }
                });
                setSkillRatings(ratingsMap);
              }
            }
          } catch {
            // New user without prior selections
          }
        }
      } catch (err: any) {
        if (!isMounted) return;
        setErrorMessage(err.message || 'Failed to load career domains.');
      } finally {
        if (isMounted) setIsLoading(false);
      }
    }

    loadInitialData();
    return () => { isMounted = false; };
  }, [userRole]);

  // -------------------------------------------------------------
  // Step 1 Handlers: Domains
  // -------------------------------------------------------------
  const toggleDomain = (domainName: string) => {
    setSelectedDomains(prev => {
      if (prev.includes(domainName)) {
        return prev.filter(d => d !== domainName);
      }
      if (prev.length >= 3) {
        showToast('You can select up to 3 interest domains at a time.', 'info');
        return prev;
      }
      return [...prev, domainName];
    });
  };

  const handleProceedToStep2 = async () => {
    if (selectedDomains.length === 0) {
      showToast('Please select at least 1 interest domain to continue.', 'warning');
      return;
    }
    if (isSubmittingRef.current || isLoading) return;
    isSubmittingRef.current = true;

    setIsLoading(true);
    setErrorMessage(null);
    try {
      if (userRole !== 'guest') {
        await interestsApi.update({ domains: selectedDomains });
      }

      const filteredCareers = await careersApi.getByCategories(selectedDomains);
      setCareersList(filteredCareers);

      // Initialize default preference for unrated careers
      setCareerPreferences(prev => {
        const next = { ...prev };
        filteredCareers.forEach(c => {
          if (!next[c.id]) {
            next[c.id] = 'INTERESTED';
          }
        });
        return next;
      });

      setCurrentStep(2);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch (err: any) {
      setErrorMessage(err.message || 'Failed to load careers for selected domains.');
    } finally {
      setIsLoading(false);
      isSubmittingRef.current = false;
    }
  };

  // -------------------------------------------------------------
  // Step 2 Handlers: Career Preferences
  // -------------------------------------------------------------
  const setPreference = (careerId: string, pref: CareerInterestPreference) => {
    setCareerPreferences(prev => ({
      ...prev,
      [careerId]: pref
    }));
  };

  const interestedCareerIds = useMemo(() => {
    return Object.entries(careerPreferences)
      .filter(([_, pref]) => pref === 'INTERESTED' || pref === 'MAYBE')
      .map(([id]) => id);
  }, [careerPreferences]);

  const handleProceedToStep3 = async () => {
    if (interestedCareerIds.length === 0) {
      showToast('Select at least one career direction as "Interested" or "Maybe".', 'warning');
      return;
    }
    if (isSubmittingRef.current || isLoading) return;
    isSubmittingRef.current = true;

    setIsLoading(true);
    setErrorMessage(null);
    try {
      // Persist preferences if authenticated
      if (userRole !== 'guest') {
        const payload = Object.entries(careerPreferences).map(([careerId, preference]) => ({
          careerId,
          preference: String(preference)
        }));
        await interestsApi.update({ 
          domains: selectedDomains, 
          careerInterests: payload 
        });
      }

      // Fetch relevant skills derived authoritatively with career weights:
      // INTERESTED = 1.0, MAYBE = 0.5, DISMISSED = exclude (0.0)
      const skills = await skillsApi.getRelevant(interestedCareerIds, careerPreferences);
      setRelevantSkills(skills);

      // Populate initial user ratings
      setSkillRatings(prev => {
        const next = { ...prev };
        skills.forEach(s => {
          if (next[s.skillId] === undefined) {
            next[s.skillId] = s.currentLevel || 0;
          }
        });
        return next;
      });

      setCurrentStep(3);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch (err: any) {
      setErrorMessage(err.message || 'Failed to analyze relevant skills.');
    } finally {
      setIsLoading(false);
      isSubmittingRef.current = false;
    }
  };

  // -------------------------------------------------------------
  // Step 3 & 4 Handlers: Skills & Self-Assessment
  // -------------------------------------------------------------
  const handleProceedToStep4 = () => {
    if (relevantSkills.length === 0) {
      showToast('No relevant skills available for selected careers.', 'info');
      return;
    }
    setActiveSkillIndex(0);
    setCurrentStep(4);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleRateSkill = async (skillId: string, level: number) => {
    setSkillRatings(prev => ({ ...prev, [skillId]: level }));

    if (userRole !== 'guest') {
      try {
        await skillsApi.updateUserSkill(skillId, level);
        setUserProfile(prev => {
          const existingIdx = prev.skills.findIndex(s => s.skillId === skillId);
          const meta = relevantSkills.find(s => s.skillId === skillId);
          if (existingIdx >= 0) {
            const nextSkills = [...prev.skills];
            nextSkills[existingIdx] = { ...nextSkills[existingIdx], level };
            return { ...prev, skills: nextSkills };
          } else if (meta) {
            return {
              ...prev,
              skills: [
                ...prev.skills,
                {
                  id: `temp-${skillId}`,
                  skillId,
                  level,
                  skill: {
                    id: skillId,
                    name: meta.name,
                    category: meta.categoryName || meta.category,
                    isActive: true
                  }
                }
              ]
            };
          }
          return prev;
        });
      } catch {
        // Optimistic update fallback
      }
    }
  };

  const handleProceedToStep5 = () => {
    setCurrentStep(5);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleAssessmentComplete = () => {
    setIsJourneyComplete(true);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  // Dynamically group relevant skills by backend-provided category
  const skillsByCategory = useMemo(() => {
    const groups: { categoryId?: string; categoryName: string; skills: RelevantSkill[] }[] = [];
    const map = new Map<string, { categoryId?: string; categoryName: string; skills: RelevantSkill[] }>();

    for (const skill of relevantSkills) {
      const catName = skill.categoryName || skill.category || 'General';
      let entry = map.get(catName);
      if (!entry) {
        entry = {
          categoryId: skill.categoryId,
          categoryName: catName,
          skills: []
        };
        map.set(catName, entry);
        groups.push(entry);
      }
      entry.skills.push(skill);
    }
    return groups;
  }, [relevantSkills]);

  // -------------------------------------------------------------
  // Loading & Error States
  // -------------------------------------------------------------
  if (isLoading && categories.length === 0) {
    return (
      <div className="max-w-4xl mx-auto py-20 px-4 text-center space-y-4">
        <div className="w-12 h-12 rounded-2xl bg-blue-600 text-white flex items-center justify-center mx-auto shadow-md animate-pulse">
          <Compass className="w-6 h-6 animate-spin" />
        </div>
        <h2 className="text-lg font-bold text-slate-900">Discovering Career Directions...</h2>
        <p className="text-xs text-slate-500">Retrieving master career categories and domain intelligence from backend...</p>
      </div>
    );
  }

  if (errorMessage && categories.length === 0) {
    return (
      <div className="max-w-xl mx-auto my-12 p-8 bg-white rounded-3xl border border-red-200 text-center space-y-4 shadow-sm">
        <AlertCircle className="w-10 h-10 text-red-500 mx-auto" />
        <h3 className="text-base font-bold text-slate-900">Career Discovery Unavailable</h3>
        <p className="text-xs text-slate-600">{errorMessage}</p>
        <button
          onClick={() => window.location.reload()}
          className="px-4 py-2 bg-slate-900 text-white rounded-xl text-xs font-semibold hover:bg-slate-800 cursor-pointer"
        >
          Try Again
        </button>
      </div>
    );
  }

  // -------------------------------------------------------------
  // Completion Screen (Post Step 5 Assessment)
  // -------------------------------------------------------------
  if (isJourneyComplete) {
    const ratedCount = Object.keys(skillRatings).filter(id => (skillRatings[id] || 0) > 0).length;

    return (
      <div className="max-w-2xl mx-auto my-12 p-8 sm:p-10 bg-white rounded-3xl border border-slate-200 text-center space-y-6 shadow-xl animate-in fade-in zoom-in-95 duration-200">
        <div className="w-16 h-16 rounded-3xl bg-emerald-500 text-white flex items-center justify-center mx-auto shadow-lg shadow-emerald-500/20">
          <CheckCircle2 className="w-9 h-9" />
        </div>

        <div className="space-y-2">
          <span className="text-xs font-bold text-emerald-700 bg-emerald-50 px-3 py-1 rounded-full border border-emerald-200">
            Journey Completed
          </span>
          <h2 className="text-2xl font-extrabold text-slate-950">
            Discovery & Assessment Complete!
          </h2>
          <p className="text-xs sm:text-sm text-slate-600 max-w-md mx-auto leading-relaxed">
            Your domain interests, prioritized career paths, self-rated skills, and questionnaire answers are calibrated.
          </p>
        </div>

        {/* Calibration Summary */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5 pt-2">
          <div className="p-3 bg-slate-50 border border-slate-200/80 rounded-2xl">
            <span className="text-[10px] font-bold text-slate-400 block uppercase">Domains</span>
            <span className="text-base font-extrabold text-slate-900">{selectedDomains.length}</span>
          </div>
          <div className="p-3 bg-slate-50 border border-slate-200/80 rounded-2xl">
            <span className="text-[10px] font-bold text-slate-400 block uppercase">Directions</span>
            <span className="text-base font-extrabold text-slate-900">{interestedCareerIds.length}</span>
          </div>
          <div className="p-3 bg-slate-50 border border-slate-200/80 rounded-2xl">
            <span className="text-[10px] font-bold text-slate-400 block uppercase">Skills Rated</span>
            <span className="text-base font-extrabold text-slate-900">{ratedCount}</span>
          </div>
          <div className="p-3 bg-slate-50 border border-slate-200/80 rounded-2xl">
            <span className="text-[10px] font-bold text-slate-400 block uppercase">Assessment</span>
            <span className="text-base font-extrabold text-emerald-600">Saved</span>
          </div>
        </div>

        {/* Primary CTA */}
        <div className="pt-4 flex flex-col sm:flex-row items-center justify-center gap-3">
          <button
            onClick={() => navigateTo('results')}
            className="w-full sm:w-auto px-8 py-3.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-sm rounded-xl shadow-md transition-all flex items-center justify-center gap-2 cursor-pointer hover:shadow-lg"
          >
            <span>View Career Matches</span>
            <BarChart2 className="w-4 h-4" />
          </button>
          <button
            onClick={() => {
              setIsJourneyComplete(false);
              setCurrentStep(1);
            }}
            className="w-full sm:w-auto px-5 py-3.5 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl transition-colors cursor-pointer flex items-center justify-center gap-1.5"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            <span>Review Discovery</span>
          </button>
        </div>
      </div>
    );
  }

  // -------------------------------------------------------------
  // Main Discovery Flow Layout
  // -------------------------------------------------------------
  const stepTitles: Record<number, string> = {
    1: 'What areas spark your curiosity?',
    2: 'Which career directions sound interesting?',
    3: 'Skills that matter for your chosen directions',
    4: 'Self-Assessment: Rate Your Comfort Level',
    5: 'Career Intelligence Questionnaire'
  };

  return (
    <div className="max-w-4xl mx-auto space-y-8 pb-24 text-left">
      {/* Progress Header */}
      <div className="bg-white rounded-3xl p-6 sm:p-7 border border-slate-200/90 shadow-xs space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-blue-50 border border-blue-200 text-blue-700 text-xs font-semibold">
              <Sparkles className="w-3.5 h-3.5" />
              <span>Career & Skill Discovery</span>
            </div>
            <h1 className="text-xl sm:text-2xl font-extrabold text-slate-950 mt-1 tracking-tight">
              {stepTitles[currentStep] || 'Career Discovery'}
            </h1>
          </div>

          <div className="flex items-center gap-2">
            <span className="text-xs font-bold text-slate-500 bg-slate-100 px-3 py-1 rounded-full">
              Step {currentStep} of 5
            </span>
          </div>
        </div>

        {/* 5-Step Visual Progress Bars */}
        <div className="grid grid-cols-5 gap-2 pt-2">
          {[
            { step: 1, label: '1. Interests' },
            { step: 2, label: '2. Directions' },
            { step: 3, label: '3. Skills' },
            { step: 4, label: '4. Self-Rate' },
            { step: 5, label: '5. Assessment' }
          ].map(s => {
            const isCurrent = currentStep === s.step;
            const isPassed = currentStep > s.step;

            return (
              <button
                key={s.step}
                type="button"
                onClick={() => {
                  if (isPassed) {
                    setCurrentStep(s.step);
                  }
                }}
                disabled={!isPassed}
                className={`space-y-1.5 text-left group ${isPassed ? 'cursor-pointer' : 'cursor-default'}`}
              >
                <div className={`h-2 rounded-full transition-all duration-300 ${
                  isPassed 
                    ? 'bg-emerald-500 group-hover:bg-emerald-600' 
                    : isCurrent 
                    ? 'bg-blue-600' 
                    : 'bg-slate-200'
                }`} />
                <span className={`text-[11px] font-semibold block truncate ${
                  isCurrent 
                    ? 'text-blue-700 font-bold' 
                    : isPassed 
                    ? 'text-emerald-700 group-hover:underline' 
                    : 'text-slate-400'
                }`}>
                  {s.label}
                </span>
              </button>
            );
          })}
        </div>
      </div>

      {/* STEP 1: Interest Domains */}
      {currentStep === 1 && (
        <InterestDiscoveryStep
          categories={categories}
          selectedDomains={selectedDomains}
          onToggleDomain={toggleDomain}
          onProceed={handleProceedToStep2}
          isLoading={isLoading}
        />
      )}

      {/* STEP 2: Career Directions */}
      {currentStep === 2 && (
        <CareerDirectionStep
          careersList={careersList}
          careerPreferences={careerPreferences}
          onSetPreference={setPreference}
          onBack={() => setCurrentStep(1)}
          onProceed={handleProceedToStep3}
          isLoading={isLoading}
        />
      )}

      {/* STEP 3: Relevant Skills */}
      {currentStep === 3 && (
        <SkillDiscoveryStep
          skillsByCategory={skillsByCategory}
          totalSkillsCount={relevantSkills.length}
          onBack={() => setCurrentStep(2)}
          onProceed={handleProceedToStep4}
        />
      )}

      {/* STEP 4: Skill Self-Assessment */}
      {currentStep === 4 && (
        <SkillAssessmentStep
          relevantSkills={relevantSkills}
          skillRatings={skillRatings}
          activeSkillIndex={activeSkillIndex}
          onRateSkill={handleRateSkill}
          onSelectSkillIndex={setActiveSkillIndex}
          onBack={() => setCurrentStep(3)}
          onProceedToCareerAssessment={handleProceedToStep5}
        />
      )}

      {/* STEP 5: Career Assessment (Authoritative QuestionnairePage) */}
      {currentStep === 5 && (
        <CareerAssessmentStep
          onBack={() => setCurrentStep(4)}
          onComplete={handleAssessmentComplete}
        />
      )}
    </div>
  );
};
