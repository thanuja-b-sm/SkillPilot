import { apiClient } from './client';
import { UserInterests, QuestionItem } from '../types';

export interface UserAnswerItem {
  questionId: string;
  selectedOptionIds: string[];
}

export const discoveryApi = {
  getInterests: (): Promise<UserInterests> => {
    return apiClient.get<UserInterests>('/api/user/interests');
  },
  get: (): Promise<UserInterests> => {
    return apiClient.get<UserInterests>('/api/user/interests');
  },

  updateInterests: (data: {
    domains?: string[];
    careerInterests?: { careerId: string; preference: string }[];
  }): Promise<UserInterests> => {
    return apiClient.put<UserInterests>('/api/user/interests', data);
  },
  update: (data: {
    domains?: string[];
    careerInterests?: { careerId: string; preference: string }[];
  }): Promise<UserInterests> => {
    return apiClient.put<UserInterests>('/api/user/interests', data);
  },


  getQuestions: (): Promise<QuestionItem[]> => {
    return apiClient.get<QuestionItem[]>('/api/questionnaire');
  },

  getUserAnswers: (): Promise<UserAnswerItem[]> => {
    return apiClient.get<UserAnswerItem[]>('/api/questionnaire/answers');
  },

  submitAnswers: (answers: UserAnswerItem[]): Promise<{ message?: string; matchCount?: number }> => {
    return apiClient.post<{ message?: string; matchCount?: number }>('/api/questionnaire/answers', { answers });
  },

  resetAnswers: (): Promise<void> => {
    return apiClient.delete<void>('/api/questionnaire/answers');
  }
};

export const interestsApi = discoveryApi;

