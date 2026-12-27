import { useState, useCallback, useEffect } from 'react';
import { useApp } from '../../context/AppContext';
import { 
  careersApi, 
  skillsApi, 
  discoveryApi 
} from '../../api';
import { 
  CareerCategory, 
  Career, 
  RelevantSkill, 
  CareerInterestPreference, 
  QuestionItem 
} from '../../types';

export function useDiscovery() {
  const { userRole, token, showToast, setUserProfile, navigateTo } = useApp();

  const [categories, setCategories] = useState<CareerCategory[]>([]);
  const [selectedDomains, setSelectedDomains] = useState<string[]>([]);
  const [careersList, setCareersList] = useState<Career[]>([]);
  const [careerPreferences, setCareerPreferences] = useState<Record<string, CareerInterestPreference>>({});
  const [relevantSkills, setRelevantSkills] = useState<RelevantSkill[]>([]);
  const [skillRatings, setSkillRatings] = useState<Record<string, number>>({});
  const [questions, setQuestions] = useState<QuestionItem[]>([]);
  const [answers, setAnswers] = useState<Record<string, string | string[]>>({});
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  // Initial data load
  const loadInitialData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [cats, qs] = await Promise.all([
        careersApi.getCategories(),
        discoveryApi.getQuestions()
      ]);
      setCategories(cats);
      setQuestions(qs);

      if (userRole !== 'guest' && token) {
        try {
          const [savedInterests, existingSkills, userAns] = await Promise.all([
            discoveryApi.getInterests(),
            skillsApi.getUserSkills(),
            discoveryApi.getUserAnswers()
          ]);

          if (savedInterests?.domains && savedInterests.domains.length > 0) {
            setSelectedDomains(savedInterests.domains);
          }
          if (savedInterests?.careerInterests && savedInterests.careerInterests.length > 0) {
            const prefs: Record<string, CareerInterestPreference> = {};
            savedInterests.careerInterests.forEach(item => {
              prefs[item.careerId] = item.preference as CareerInterestPreference;
            });
            setCareerPreferences(prefs);
          }

          if (existingSkills && existingSkills.length > 0) {
            const ratingsMap: Record<string, number> = {};
            existingSkills.forEach(s => {
              ratingsMap[s.skillId] = s.level;
            });
            setSkillRatings(ratingsMap);
          }

          if (Array.isArray(userAns)) {
            const ansMap: Record<string, string | string[]> = {};
            userAns.forEach(a => {
              const optIds = Array.isArray(a.selectedOptionIds) ? a.selectedOptionIds : [];
              if (optIds.length > 0) {
                ansMap[a.questionId] = optIds.length === 1 ? optIds[0] : optIds;
              }
            });
            setAnswers(ansMap);
          }
        } catch (err) {
          console.warn('Failed to restore user discovery state from server:', err);
        }
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load discovery catalogue.');
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token]);

  useEffect(() => {
    loadInitialData();
  }, [loadInitialData]);

  // Load careers for selected domains
  const loadCareersForDomains = useCallback(async (domains: string[]) => {
    if (domains.length === 0) {
      setCareersList([]);
      return;
    }
    try {
      const result = await careersApi.getByCategories(domains);
      setCareersList(result);
    } catch (err) {
      console.warn('Failed to load careers by category:', err);
    }
  }, []);

  // Load relevant skills for career directions
  const loadRelevantSkills = useCallback(async (prefs: Record<string, CareerInterestPreference>) => {
    const interestedIds = Object.keys(prefs).filter(k => prefs[k] === 'INTERESTED');
    const maybeIds = Object.keys(prefs).filter(k => prefs[k] === 'MAYBE');
    const targetCareerIds = [...interestedIds, ...maybeIds];

    if (targetCareerIds.length === 0) {
      setRelevantSkills([]);
      return;
    }

    try {
      const skills = await skillsApi.getRelevant(targetCareerIds, prefs);
      setRelevantSkills(skills);
    } catch (err) {
      console.warn('Failed to load relevant skills:', err);
    }
  }, []);

  // Save skill rating
  const setSkillRating = useCallback(async (skillId: string, level: number) => {
    setSkillRatings(prev => ({ ...prev, [skillId]: level }));
    if (userRole !== 'guest' && token) {
      try {
        await skillsApi.updateUserSkill(skillId, level);
        setUserProfile(prev => {
          const idx = prev.skills.findIndex(s => s.skillId === skillId);
          const meta = relevantSkills.find(s => s.skillId === skillId);
          if (idx >= 0) {
            const nextSkills = [...prev.skills];
            nextSkills[idx] = { ...nextSkills[idx], level };
            return { ...prev, skills: nextSkills };
          } else if (meta) {
            return {
              ...prev,
              skills: [
                ...prev.skills,
                {
                  skillId,
                  name: meta.name || meta.skillName || skillId,
                  category: (meta.categoryName || meta.category || 'Technical') as any,
                  level
                }
              ]
            };
          }
          return prev;
        });
      } catch (err) {
        showToast('Failed to save skill rating.', 'error');
      }
    }
  }, [userRole, token, relevantSkills, setUserProfile, showToast]);

  // Submit assessment answers
  const submitAssessment = useCallback(async (): Promise<boolean> => {
    if (userRole === 'guest' || !token) {
      showToast('Please sign in before submitting your assessment.', 'warning');
      return false;
    }

    const payload = Object.entries(answers)
      .map(([questionId, answer]) => ({
        questionId,
        selectedOptionIds: Array.isArray(answer) ? answer : [answer]
      }))
      .filter(item => item.selectedOptionIds.length > 0 && item.selectedOptionIds.every(Boolean));

    if (payload.length !== questions.length) {
      showToast(`Please answer all ${questions.length} assessment questions.`, 'warning');
      return false;
    }

    setIsSubmitting(true);
    try {
      await discoveryApi.submitAnswers(payload);
      showToast('Assessment submitted. Career matches have been recalculated.', 'success');
      navigateTo('results');
      return true;
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Assessment submission failed.';
      showToast(msg, 'error');
      return false;
    } finally {
      setIsSubmitting(false);
    }
  }, [userRole, token, answers, questions.length, showToast, navigateTo]);

  return {
    categories,
    selectedDomains,
    setSelectedDomains,
    careersList,
    careerPreferences,
    setCareerPreferences,
    relevantSkills,
    skillRatings,
    setSkillRating,
    questions,
    answers,
    setAnswers,
    isLoading,
    isSubmitting,
    error,
    loadCareersForDomains,
    loadRelevantSkills,
    submitAssessment,
    refetch: loadInitialData
  };
}
