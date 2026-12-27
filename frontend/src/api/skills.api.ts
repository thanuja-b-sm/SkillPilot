import { apiClient } from './client';
import { SkillMeta, SkillCategory, UserSkill, RelevantSkill } from '../types';

export const skillsApi = {
  getAll: (): Promise<SkillMeta[]> => {
    return apiClient.get<SkillMeta[]>('/api/skills');
  },

  getCategories: (): Promise<SkillCategory[]> => {
    return apiClient.get<SkillCategory[]>('/api/skills/categories');
  },

  getUserSkills: (): Promise<UserSkill[]> => {
    return apiClient.get<UserSkill[]>('/api/user/skills');
  },

  getRelevant: (
    careerIds?: string[],
    careerPreferences?: Record<string, string>
  ): Promise<RelevantSkill[]> => {
    return apiClient.post<RelevantSkill[]>('/api/skills/relevant', {
      careerIds: careerIds || [],
      careerPreferences: careerPreferences || {}
    });
  },

  updateUserSkill: (skillId: string, level: number): Promise<UserSkill> => {
    return apiClient.put<UserSkill>('/api/user/skills', { skillId, level });
  }
};
