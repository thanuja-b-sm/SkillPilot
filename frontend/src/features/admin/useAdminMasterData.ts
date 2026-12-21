import { useState, useCallback, useEffect } from 'react';
import { useApp } from '../../context/AppContext';
import { 
  adminApi, 
  CareerImpactData, 
  SkillImpactData 
} from '../../api';
import { 
  Career, 
  SkillMeta, 
  QuestionItem, 
  SystemConfig, 
  SystemHealthResponse 
} from '../../types';

const DEFAULT_SYSTEM_CONFIG: SystemConfig = {
  technicalWeight: 0.65,
  questionnaireWeight: 0.35,
  essentialSkillPenalty: 0.15,
  minimumMatchThreshold: 55
};

export function useAdminMasterData() {
  const { userRole, showToast } = useApp();

  const [careers, setCareers] = useState<Career[]>([]);
  const [skillsList, setSkillsList] = useState<SkillMeta[]>([]);
  const [questionnaire, setQuestionnaire] = useState<QuestionItem[]>([]);
  const [systemConfig, setSystemConfig] = useState<SystemConfig>(DEFAULT_SYSTEM_CONFIG);

  const [adminStats, setAdminStats] = useState<Record<string, unknown> | null>(null);
  const [healthData, setHealthData] = useState<SystemHealthResponse | null>(null);
  const [mailHealthData, setMailHealthData] = useState<Record<string, unknown> | null>(null);
  const [isLoadingStats, setIsLoadingStats] = useState<boolean>(false);

  const [careerImpactData, setCareerImpactData] = useState<CareerImpactData | null>(null);
  const [isLoadingCareerImpact, setIsLoadingCareerImpact] = useState<boolean>(false);

  const [skillImpactData, setSkillImpactData] = useState<SkillImpactData | null>(null);
  const [isLoadingSkillImpact, setIsLoadingSkillImpact] = useState<boolean>(false);

  const refreshCareers = useCallback(async () => {
    try {
      const data = await adminApi.getAllCareers();
      setCareers(Array.isArray(data) ? data : []);
    } catch (err) {
      console.warn('Failed to refresh admin careers:', err);
    }
  }, []);

  const refreshSkills = useCallback(async () => {
    try {
      const data = await adminApi.getAllSkills();
      setSkillsList(Array.isArray(data) ? data : []);
    } catch (err) {
      console.warn('Failed to refresh admin skills:', err);
    }
  }, []);

  const refreshQuestionnaire = useCallback(async () => {
    try {
      const data = await adminApi.getAllQuestions();
      setQuestionnaire(Array.isArray(data) ? data : []);
    } catch (err) {
      console.warn('Failed to refresh admin questions:', err);
    }
  }, []);

  const refreshConfig = useCallback(async () => {
    try {
      const data = await adminApi.getConfig();
      if (data) setSystemConfig(data);
    } catch (err) {
      console.warn('Failed to refresh admin config:', err);
    }
  }, []);

  const loadStatsAndHealth = useCallback(async () => {
    if (userRole !== 'admin') return;
    setIsLoadingStats(true);
    try {
      const [s, h, m] = await Promise.all([
        adminApi.getStats().catch(() => null),
        adminApi.getHealth().catch(() => null),
        adminApi.getMailHealth().catch(() => null)
      ]);
      if (s) setAdminStats(s);
      if (h) setHealthData(h);
      if (m) setMailHealthData(m);
    } finally {
      setIsLoadingStats(false);
    }
  }, [userRole]);

  useEffect(() => {
    if (userRole === 'admin') {
      refreshCareers();
      refreshSkills();
      refreshQuestionnaire();
      refreshConfig();
    }
  }, [userRole, refreshCareers, refreshSkills, refreshQuestionnaire, refreshConfig]);

  // Career operations
  const addCareer = useCallback(async (newCareer: Career) => {
    try {
      const saved = await adminApi.createCareer(newCareer);
      setCareers(prev => [saved, ...prev]);
      showToast(`Added new career: ${saved.title}`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Career could not be created.', 'error');
    }
  }, [showToast]);

  const updateCareer = useCallback(async (updated: Career) => {
    try {
      const saved = await adminApi.updateCareer(updated.id, updated);
      setCareers(prev => prev.map(c => c.id === saved.id ? saved : c));
      showToast(`Updated career details for ${saved.title}`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Career could not be updated.', 'error');
    }
  }, [showToast]);

  const deleteCareer = useCallback(async (careerId: string) => {
    try {
      await adminApi.deleteCareer(careerId);
      setCareers(prev => prev.map(c => c.id === careerId ? { ...c, isActive: false } : c));
      showToast('Career deactivated.', 'info');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Career could not be deactivated.', 'error');
    }
  }, [showToast]);

  const activateCareer = useCallback(async (careerId: string) => {
    try {
      const updated = await adminApi.activateCareer(careerId);
      setCareers(prev => prev.map(c => c.id === updated.id ? updated : c));
      showToast(`Reactivated career: ${updated.title}`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Career could not be reactivated.', 'error');
    }
  }, [showToast]);

  const addCareerRequirement = useCallback(async (careerId: string, req: { skillId: string; requiredLevel: number; isEssential?: boolean }) => {
    try {
      const updated = await adminApi.addCareerRequirement(careerId, req);
      setCareers(prev => prev.map(c => c.id === updated.id ? updated : c));
      showToast('Updated career skill requirements.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Career requirement could not be added.', 'error');
    }
  }, [showToast]);

  const deleteCareerRequirement = useCallback(async (reqId: string) => {
    try {
      await adminApi.deleteCareerRequirement(reqId);
      showToast('Removed requirement', 'info');
      refreshCareers();
    } catch (err) {
      console.error('Error deleting requirement:', err);
    }
  }, [refreshCareers, showToast]);

  // Skill operations
  const addSkill = useCallback(async (skill: { name: string; category: string; description?: string }) => {
    try {
      const saved = await adminApi.createSkill(skill);
      setSkillsList(prev => [...prev, saved]);
      showToast(`Added skill: ${saved.name}`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Skill could not be created.', 'error');
    }
  }, [showToast]);

  const updateSkill = useCallback(async (id: string, skill: { name: string; category: string; description?: string }) => {
    try {
      const saved = await adminApi.updateSkill(id, skill);
      setSkillsList(prev => prev.map(s => s.id === id ? saved : s));
      showToast(`Updated skill: ${saved.name}`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Skill could not be updated.', 'error');
    }
  }, [showToast]);

  const deleteSkill = useCallback(async (id: string) => {
    try {
      await adminApi.deleteSkill(id);
      setSkillsList(prev => prev.filter(s => s.id !== id));
      showToast('Deactivated skill', 'info');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Skill could not be deleted.', 'error');
    }
  }, [showToast]);

  const activateSkill = useCallback(async (id: string) => {
    try {
      const saved = await adminApi.activateSkill(id);
      setSkillsList(prev => prev.map(s => s.id === id ? saved : s));
      showToast(`Reactivated skill: ${saved.name}`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Skill could not be reactivated.', 'error');
    }
  }, [showToast]);

  // Question operations
  const addQuestionItem = useCallback(async (item: QuestionItem) => {
    try {
      const saved = await adminApi.createQuestion(item);
      setQuestionnaire(prev => [...prev, saved]);
      showToast('Added questionnaire item.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Question could not be created.', 'error');
    }
  }, [showToast]);

  const updateQuestionItem = useCallback(async (item: QuestionItem) => {
    try {
      const saved = await adminApi.updateQuestion(item.id, item);
      setQuestionnaire(prev => prev.map(q => q.id === saved.id ? saved : q));
      showToast('Updated question item', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Question could not be updated.', 'error');
    }
  }, [showToast]);

  const deleteQuestionItem = useCallback(async (itemId: string) => {
    try {
      await adminApi.deleteQuestion(itemId);
      setQuestionnaire(prev => prev.filter(q => q.id !== itemId));
      showToast('Removed questionnaire item.', 'info');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Question could not be removed.', 'error');
    }
  }, [showToast]);

  const addQuestionOption = useCallback(async (questionId: string, optionText: string, displayOrder: number = 1) => {
    try {
      await adminApi.addOption(questionId, optionText, displayOrder);
      showToast('Added answer option', 'success');
      refreshQuestionnaire();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to add option.', 'error');
    }
  }, [refreshQuestionnaire, showToast]);

  const updateQuestionOption = useCallback(async (optionId: string, optionText: string, displayOrder: number = 1) => {
    try {
      await adminApi.updateOption(optionId, optionText, displayOrder);
      showToast('Updated answer option', 'success');
      refreshQuestionnaire();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to update option.', 'error');
    }
  }, [refreshQuestionnaire, showToast]);

  const deleteQuestionOption = useCallback(async (optionId: string) => {
    try {
      await adminApi.deleteOption(optionId);
      showToast('Removed answer option', 'info');
      refreshQuestionnaire();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to delete option.', 'error');
    }
  }, [refreshQuestionnaire, showToast]);

  const addQuestionSkillMapping = useCallback(async (req: { optionId: string; skillId: string; weight: number }) => {
    try {
      await adminApi.addQuestionSkillMapping(req);
      showToast('Added question skill mapping', 'success');
      refreshQuestionnaire();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to add question skill mapping.', 'error');
    }
  }, [refreshQuestionnaire, showToast]);

  const deleteQuestionSkillMapping = useCallback(async (mappingId: string) => {
    try {
      await adminApi.deleteQuestionSkillMapping(mappingId);
      showToast('Removed question skill mapping', 'info');
      refreshQuestionnaire();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to delete question skill mapping.', 'error');
    }
  }, [refreshQuestionnaire, showToast]);

  const updateSystemConfig = useCallback(async (newCfg: Partial<SystemConfig>) => {
    try {
      const updated = await adminApi.updateConfig(newCfg);
      setSystemConfig(prev => ({ ...prev, ...updated }));
      showToast('Updated system calculation settings.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'System configuration could not be saved.', 'error');
    }
  }, [showToast]);

  const loadCareerImpact = useCallback(async (careerId: string) => {
    setIsLoadingCareerImpact(true);
    try {
      const data = await adminApi.getCareerImpact(careerId);
      setCareerImpactData(data);
      return data;
    } finally {
      setIsLoadingCareerImpact(false);
    }
  }, []);

  const loadSkillImpact = useCallback(async (skillId: string) => {
    setIsLoadingSkillImpact(true);
    try {
      const data = await adminApi.getSkillImpact(skillId);
      setSkillImpactData(data);
      return data;
    } finally {
      setIsLoadingSkillImpact(false);
    }
  }, []);

  return {
    careers,
    skillsList,
    questionnaire,
    systemConfig,
    adminStats,
    healthData,
    mailHealthData,
    isLoadingStats,
    careerImpactData,
    isLoadingCareerImpact,
    skillImpactData,
    isLoadingSkillImpact,
    loadStatsAndHealth,
    loadCareerImpact,
    loadSkillImpact,
    refreshCareers,
    refreshSkills,
    refreshQuestionnaire,
    addCareer,
    updateCareer,
    deleteCareer,
    activateCareer,
    addCareerRequirement,
    deleteCareerRequirement,
    addSkill,
    updateSkill,
    deleteSkill,
    activateSkill,
    addQuestionItem,
    updateQuestionItem,
    deleteQuestionItem,
    addQuestionOption,
    updateQuestionOption,
    deleteQuestionOption,
    addQuestionSkillMapping,
    deleteQuestionSkillMapping,
    updateSystemConfig
  };
}
