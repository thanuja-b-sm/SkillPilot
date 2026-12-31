import { useState, useCallback, useEffect, useRef } from 'react';
import { useApp } from '../../context/AppContext';
import { targetCareerApi, careersApi } from '../../api';
import type { TargetCareerData, TargetCareerHistoryData } from '../../api/target.api';
import { Career } from '../../types';

export function useTargetCareer() {
  const { userRole, token, showToast } = useApp();
  const [targetData, setTargetData] = useState<TargetCareerData | null>(null);
  const [history, setHistory] = useState<TargetCareerHistoryData[]>([]);
  const [careers, setCareers] = useState<Career[]>([]);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isSaving, setIsSaving] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const mutationSeqRef = useRef<number>(0);

  const fetchTargetAndCareers = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const allCareers = await careersApi.getAll();
      setCareers(Array.isArray(allCareers) ? allCareers : []);

      if (userRole !== 'guest' && token) {
        try {
          const data = await targetCareerApi.getTarget();
          setTargetData(data?.careerId ? data : null);
        } catch {
          setTargetData(null);
        }
        try {
          const hist = await targetCareerApi.getHistory();
          setHistory(Array.isArray(hist) ? hist : []);
        } catch {
          setHistory([]);
        }
      } else {
        setTargetData(null);
        setHistory([]);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load target career data');
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token]);

  useEffect(() => {
    fetchTargetAndCareers();
  }, [fetchTargetAndCareers]);

  const selectTarget = useCallback(
    async (
      careerId: string,
      options?: { selectionSource?: 'GUIDANCE_V2' | 'MANUAL_CATALOGUE'; sourceEvaluationId?: string | null }
    ): Promise<boolean> => {
      if (userRole === 'guest' || !token) {
        showToast('Please sign in before setting your career goal.', 'warning');
        return false;
      }

      const targetCareer = careers.find(c => c.id === careerId);
      const seq = ++mutationSeqRef.current;
      const previous = targetData;
      setIsSaving(true);
      setError(null);

      try {
        const result = await targetCareerApi.setTarget(careerId, options);
        if (seq !== mutationSeqRef.current) return false;

        setTargetData(result);
        try {
          const hist = await targetCareerApi.getHistory();
          setHistory(Array.isArray(hist) ? hist : []);
        } catch {
          // Non-fatal history refresh error
        }
        showToast(`Selected "${result.careerName || targetCareer?.title || careerId}" as your target career.`, 'success');
        return true;
      } catch (err) {
        if (seq === mutationSeqRef.current) {
          setTargetData(previous);
          const msg = err instanceof Error ? err.message : 'Target career update failed.';
          setError(msg);
          showToast(msg, 'error');
        }
        return false;
      } finally {
        if (seq === mutationSeqRef.current) {
          setIsSaving(false);
        }
      }
    },
    [userRole, token, careers, targetData, showToast]
  );

  const targetCareerId = targetData?.careerId ?? '';
  const selectedTargetCareer = careers.find(c => c.id === targetCareerId) || null;

  return {
    targetCareerId,
    targetData,
    history,
    selectedTargetCareer,
    careers,
    isLoading,
    isSaving,
    error,
    selectTarget,
    refetch: fetchTargetAndCareers,
  };
}
