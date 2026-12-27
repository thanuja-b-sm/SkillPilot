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

export function useAdminDashboard() {
  const { userRole, token, showToast } = useApp();

  const [stats, setStats] = useState<Record<string, number> | null>(null);
  const [healthData, setHealthData] = useState<SystemHealthResponse | null>(null);
  const [mailHealthData, setMailHealthData] = useState<Record<string, unknown> | null>(null);
  const [config, setConfig] = useState<SystemConfig | null>(null);

  const [careers, setCareers] = useState<Career[]>([]);
  const [skills, setSkills] = useState<SkillMeta[]>([]);
  const [questions, setQuestions] = useState<QuestionItem[]>([]);

  const [isLoadingStats, setIsLoadingStats] = useState<boolean>(false);
  const [isLoadingMasterData, setIsLoadingMasterData] = useState<boolean>(false);

  const fetchStatsAndHealth = useCallback(async () => {
    if (userRole !== 'admin' || !token) return;
    setIsLoadingStats(true);
    try {
      const [s, h, m, c] = await Promise.all([
        adminApi.getStats().catch(() => null),
        adminApi.getHealth().catch(() => null),
        adminApi.getMailHealth().catch(() => null),
        adminApi.getConfig().catch(() => null)
      ]);
      if (s) setStats(s);
      if (h) setHealthData(h);
      if (m) setMailHealthData(m);
      if (c) setConfig(c);
    } catch (err) {
      console.warn('Failed to load admin stats:', err);
    } finally {
      setIsLoadingStats(false);
    }
  }, [userRole, token]);

  const fetchMasterData = useCallback(async () => {
    if (userRole !== 'admin' || !token) return;
    setIsLoadingMasterData(true);
    try {
      const [c, sk, q] = await Promise.all([
        adminApi.getAllCareers(),
        adminApi.getAllSkills(),
        adminApi.getAllQuestions()
      ]);
      setCareers(Array.isArray(c) ? c : []);
      setSkills(Array.isArray(sk) ? sk : []);
      setQuestions(Array.isArray(q) ? q : []);
    } catch (err) {
      console.warn('Failed to load admin master data:', err);
    } finally {
      setIsLoadingMasterData(false);
    }
  }, [userRole, token]);

  useEffect(() => {
    if (userRole === 'admin' && token) {
      fetchStatsAndHealth();
      fetchMasterData();
    }
  }, [userRole, token, fetchStatsAndHealth, fetchMasterData]);

  const updateConfig = useCallback(async (newCfg: Partial<SystemConfig>): Promise<void> => {
    try {
      const updated = await adminApi.updateConfig(newCfg);
      setConfig(updated);
      showToast('System configuration updated successfully.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to update system config', 'error');
      throw err;
    }
  }, [showToast]);

  const getCareerImpact = useCallback(async (careerId: string): Promise<CareerImpactData> => {
    return adminApi.getCareerImpact(careerId);
  }, []);

  const getSkillImpact = useCallback(async (skillId: string): Promise<SkillImpactData> => {
    return adminApi.getSkillImpact(skillId);
  }, []);

  return {
    stats,
    healthData,
    mailHealthData,
    config,
    careers,
    skills,
    questions,
    isLoadingStats,
    isLoadingMasterData,
    fetchStatsAndHealth,
    fetchMasterData,
    updateConfig,
    getCareerImpact,
    getSkillImpact
  };
}
