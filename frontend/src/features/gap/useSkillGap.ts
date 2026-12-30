import { useState, useCallback, useEffect } from 'react';
import { useApp } from '../../context/AppContext';
import { gapApi } from '../../api/gap.api';
import { guidanceV2Api } from '../guidance-v2/api';
import type { TargetGapAnalysisDto } from '../guidance-v2/types';

export function useSkillGap() {
  const { userRole, token, showToast } = useApp();
  const [gap, setGap] = useState<TargetGapAnalysisDto | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isRefreshing, setIsRefreshing] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const fetchGap = useCallback(async () => {
    if (userRole === 'guest' || !token) {
      setGap(null);
      setIsLoading(false);
      return;
    }

    setIsLoading(true);
    setError(null);
    try {
      const data = await gapApi.getTargetGap();
      setGap(data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to load gap analysis';
      if (msg.toLowerCase().includes('not found') || msg.toLowerCase().includes('404')) {
        setGap(null);
        setError(null);
      } else {
        setError(msg);
        setGap(null);
      }
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token]);

  /**
   * Explicit refresh calling the official Phase 4 evaluation endpoint,
   * then re-fetching the authoritative read-only gap snapshot.
   */
  const refreshEvaluation = useCallback(async () => {
    if (userRole === 'guest' || !token) return;
    setIsRefreshing(true);
    setError(null);
    try {
      await guidanceV2Api.evaluate('suitability');
      const updated = await gapApi.getTargetGap();
      setGap(updated);
      showToast('Evaluation refreshed with your latest assessment and evidence.', 'success');
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to refresh evaluation';
      setError(msg);
      showToast(msg, 'error');
    } finally {
      setIsRefreshing(false);
    }
  }, [userRole, token, showToast]);

  useEffect(() => {
    fetchGap();
  }, [fetchGap]);

  return {
    gap,
    isLoading,
    isRefreshing,
    error,
    refetch: fetchGap,
    refreshEvaluation,
  };
}
