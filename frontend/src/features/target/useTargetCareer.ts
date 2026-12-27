import { useState, useCallback, useEffect, useRef } from 'react';
import { useApp } from '../../context/AppContext';
import { targetCareerApi, careersApi } from '../../api';
import { Career } from '../../types';

export function useTargetCareer() {
  const { userRole, token, showToast } = useApp();
  const [targetCareerId, setTargetCareerId] = useState<string>('');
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
        const targetData = await targetCareerApi.getTarget();
        if (targetData?.careerId) {
          setTargetCareerId(targetData.careerId);
        } else {
          setTargetCareerId('');
        }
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

  const selectTarget = useCallback(async (careerId: string): Promise<boolean> => {
    if (userRole === 'guest' || !token) {
      showToast('Please sign in before setting your career goal.', 'warning');
      return false;
    }

    const targetCareer = careers.find(c => c.id === careerId);
    if (!targetCareer) {
      showToast('Selected career not found in catalogue.', 'error');
      return false;
    }

    const seq = ++mutationSeqRef.current;
    const previousId = targetCareerId;
    setIsSaving(true);
    setError(null);

    try {
      const result = await targetCareerApi.setTarget(careerId);
      if (seq !== mutationSeqRef.current) return false;

      setTargetCareerId(result.careerId || careerId);
      showToast(`Selected "${targetCareer.title}" as target career.`, 'success');
      return true;
    } catch (err) {
      if (seq === mutationSeqRef.current) {
        setTargetCareerId(previousId);
        const msg = err instanceof Error ? err.message : 'Target career synchronization failed.';
        setError(msg);
        showToast(msg, 'error');
      }
      return false;
    } finally {
      if (seq === mutationSeqRef.current) {
        setIsSaving(false);
      }
    }
  }, [userRole, token, careers, targetCareerId, showToast]);

  const selectedTargetCareer = careers.find(c => c.id === targetCareerId) || null;

  return {
    targetCareerId,
    selectedTargetCareer,
    careers,
    isLoading,
    isSaving,
    error,
    selectTarget,
    refetch: fetchTargetAndCareers
  };
}
