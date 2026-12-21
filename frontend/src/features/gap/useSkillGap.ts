import { useState, useCallback, useEffect, useMemo } from 'react';
import { useApp } from '../../context/AppContext';
import { gapApi } from '../../api';
import { SkillGapAnalysisResponse, SkillRequirementGap } from '../../types';

export function useSkillGap() {
  const { userRole, token } = useApp();
  const [skillGap, setSkillGap] = useState<SkillGapAnalysisResponse | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const fetchSkillGap = useCallback(async () => {
    if (userRole === 'guest' || !token) {
      setSkillGap(null);
      setIsLoading(false);
      return;
    }

    setIsLoading(true);
    setError(null);
    try {
      const data = await gapApi.getSkillGap();
      setSkillGap(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to fetch skill gap analysis');
      setSkillGap(null);
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token]);

  useEffect(() => {
    fetchSkillGap();
  }, [fetchSkillGap]);

  // Group requirements dynamically by category (preserves backend classification)
  const groupedRequirements = useMemo(() => {
    const requirements = skillGap?.requirements || [];
    const groups: Record<string, SkillRequirementGap[]> = {};

    requirements.forEach(req => {
      const cat = req.categoryName || req.category || 'General';
      if (!groups[cat]) {
        groups[cat] = [];
      }
      groups[cat].push(req);
    });

    return Object.entries(groups).sort(([catA], [catB]) => catA.localeCompare(catB));
  }, [skillGap?.requirements]);

  return {
    skillGap,
    groupedRequirements,
    isLoading,
    error,
    refetch: fetchSkillGap
  };
}
