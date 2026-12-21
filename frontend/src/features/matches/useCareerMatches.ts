import { useState, useCallback, useEffect, useMemo } from 'react';
import { useApp } from '../../context/AppContext';
import { matchesApi } from '../../api';
import { CareerMatchResult } from '../../types';

export function useCareerMatches() {
  const { userRole, token, showToast } = useApp();
  const [matches, setMatches] = useState<CareerMatchResult[]>([]);
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const fetchMatches = useCallback(async () => {
    if (userRole === 'guest' || !token) {
      setMatches([]);
      return;
    }
    setIsLoading(true);
    setError(null);
    try {
      const data = await matchesApi.getMatches();
      setMatches(Array.isArray(data) ? data : []);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to fetch career recommendations';
      setError(msg);
      setMatches([]);
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token]);

  const recalculate = useCallback(async () => {
    if (userRole === 'guest' || !token) {
      showToast('Please sign in before running career analysis.', 'warning');
      return;
    }
    setIsLoading(true);
    setError(null);
    try {
      const data = await matchesApi.recalculateMatches();
      setMatches(Array.isArray(data) ? data : []);
      showToast('Career analysis refreshed from your current profile.', 'success');
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Career analysis failed';
      setError(msg);
      showToast(msg, 'error');
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token, showToast]);

  useEffect(() => {
    fetchMatches();
  }, [fetchMatches]);

  // Deterministic sorting & exclusion partitioning
  const { recommendedList, excludedList } = useMemo(() => {
    const recommended: CareerMatchResult[] = [];
    const excluded: CareerMatchResult[] = [];

    const sorted = [...matches].sort((a, b) => {
      const scoreA = a.fitScore ?? a.matchScore ?? 0;
      const scoreB = b.fitScore ?? b.matchScore ?? 0;
      if (scoreB !== scoreA) {
        return scoreB - scoreA;
      }
      return a.career.title.localeCompare(b.career.title);
    });

    for (const match of sorted) {
      if (match.isExcluded || match.userPreference === 'DISMISSED' || match.userPreference === 'NOT_FOR_ME') {
        excluded.push(match);
      } else {
        recommended.push(match);
      }
    }
    return { recommendedList: recommended, excludedList: excluded };
  }, [matches]);

  return {
    matches,
    recommendedList,
    excludedList,
    isLoading,
    error,
    refetch: fetchMatches,
    recalculate
  };
}
