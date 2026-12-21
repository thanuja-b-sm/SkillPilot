import { useState, useCallback, useEffect } from 'react';
import { useApp } from '../../context/AppContext';
import { savedCareersApi } from '../../api';
import { SavedCareer } from '../../types';

export function useSavedCareers() {
  const { userRole, token, showToast } = useApp();
  const [savedCareers, setSavedCareers] = useState<SavedCareer[]>([]);
  const [savedCareerIds, setSavedCareerIds] = useState<Set<string>>(new Set());
  const [isLoading, setIsLoading] = useState<boolean>(false);

  const fetchSavedCareers = useCallback(async () => {
    if (userRole === 'guest' || !token) {
      setSavedCareers([]);
      setSavedCareerIds(new Set());
      return;
    }

    setIsLoading(true);
    try {
      const data = await savedCareersApi.getAll();
      if (Array.isArray(data)) {
        setSavedCareers(data);
        setSavedCareerIds(new Set(data.map(sc => sc.careerId)));
      }
    } catch (err) {
      console.warn('Failed to fetch saved careers:', err);
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token]);

  useEffect(() => {
    fetchSavedCareers();
  }, [fetchSavedCareers]);

  const toggleSaveCareer = useCallback(async (careerId: string, notes?: string): Promise<boolean> => {
    if (userRole === 'guest' || !token) {
      showToast('Please log in to save careers.', 'warning');
      return false;
    }

    const isCurrentlySaved = savedCareerIds.has(careerId);
    if (isCurrentlySaved) {
      try {
        await savedCareersApi.remove(careerId);
        setSavedCareers(prev => prev.filter(sc => sc.careerId !== careerId));
        setSavedCareerIds(prev => {
          const next = new Set(prev);
          next.delete(careerId);
          return next;
        });
        showToast('Removed from saved careers.', 'info');
        return false;
      } catch (err) {
        showToast('Failed to unsave career.', 'error');
        return true;
      }
    } else {
      try {
        const newSaved = await savedCareersApi.save(careerId, notes);
        setSavedCareers(prev => [newSaved, ...prev.filter(sc => sc.careerId !== careerId)]);
        setSavedCareerIds(prev => new Set(prev).add(careerId));
        showToast('Saved career to your collection.', 'success');
        return true;
      } catch (err) {
        showToast('Failed to save career.', 'error');
        return false;
      }
    }
  }, [userRole, token, savedCareerIds, showToast]);

  return {
    savedCareers,
    savedCareerIds,
    isLoading,
    toggleSaveCareer,
    refetch: fetchSavedCareers
  };
}
