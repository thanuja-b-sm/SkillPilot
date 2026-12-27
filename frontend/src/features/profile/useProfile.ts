import { useState, useCallback, useEffect } from 'react';
import { useApp } from '../../context/AppContext';
import { profileApi } from '../../api';
import { UserProfile } from '../../types';

export function useProfile() {
  const { userProfile, setUserProfile, token, userRole, showToast } = useApp();
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [isSaving, setIsSaving] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const fetchProfile = useCallback(async () => {
    if (userRole === 'guest' || !token) return;
    setIsLoading(true);
    setError(null);
    try {
      const data = await profileApi.get();
      setUserProfile(data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to load user profile';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token, setUserProfile]);

  const updateProfile = useCallback(async (data: Partial<UserProfile>): Promise<UserProfile> => {
    setIsSaving(true);
    setError(null);
    try {
      const updated = await profileApi.update(data);
      setUserProfile(updated);
      showToast('Profile updated successfully.', 'success');
      return updated;
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to save profile';
      setError(msg);
      showToast(msg, 'error');
      throw err;
    } finally {
      setIsSaving(false);
    }
  }, [setUserProfile, showToast]);

  useEffect(() => {
    if (token && userRole !== 'guest' && !userProfile.id) {
      fetchProfile();
    }
  }, [token, userRole, userProfile.id, fetchProfile]);

  return {
    profile: userProfile,
    isLoading,
    isSaving,
    error,
    fetchProfile,
    updateProfile
  };
}
