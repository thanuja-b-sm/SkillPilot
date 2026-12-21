import { apiClient } from './client';

export interface AiChatMessage {
  role: 'user' | 'assistant';
  content: string;
}

export interface AiStructuredResponse {
  title: string;
  summary: string;
  keyPoints: string[];
  nextStep?: string;
  limitations?: string[];
  groundedFacts?: string[];
  promptVersion?: string;
  model?: string;
  source: 'GEMINI' | 'DETERMINISTIC_FALLBACK' | string;
  providerStatus?: 'CONNECTED' | 'FALLBACK' | string;
  correlationId?: string;
  cached?: boolean;
  latencyMs?: number;
}

export interface AiTelemetryStatusResponse {
  status: 'GEMINI_CONNECTED' | 'GEMINI_AUTH_ERROR' | 'GEMINI_PROJECT_DENIED' | 'GEMINI_MODEL_ERROR' | 'GEMINI_QUOTA_ERROR' | 'GEMINI_UNAVAILABLE' | 'FALLBACK_ONLY' | string;
  connectionStatus?: 'CONNECTED' | 'NOT CONNECTED' | string;
  fallbackStatus?: 'AVAILABLE' | string;
  currentResponseSource?: 'GEMINI' | 'FALLBACK' | string;
  provider: string;
  configuredModel: string;
  enabled: boolean;
  apiKeyPresent?: boolean;
  apiKeyLength?: number;
  apiKeyStatus: string;
  timeoutMs: number;
  temperature: number;
  maxOutputTokens: number;
  cacheTtlMinutes: number;
  supportedPromptVersions: string[];
  totalRequests: number;
  successfulRequests: number;
  failureRequests: number;
  averageLatencyMs?: number | null;
  lastSuccessfulRequest?: string | null;
  lastErrorMessage?: string | null;
  lastRequestTime?: string | null;
  lastProviderTest?: string | null;
  lastProviderError?: string | null;
}

export interface AiHealthReport {
  status: 'GEMINI_CONNECTED' | 'GEMINI_AUTH_ERROR' | 'GEMINI_PROJECT_DENIED' | 'GEMINI_MODEL_ERROR' | 'GEMINI_QUOTA_ERROR' | 'GEMINI_UNAVAILABLE' | 'FALLBACK_ONLY' | string;
  connectionStatus?: 'CONNECTED' | 'NOT CONNECTED' | string;
  fallbackStatus?: 'AVAILABLE' | string;
  currentResponseSource?: 'GEMINI' | 'FALLBACK' | string;
  provider: string;
  model: string;
  message: string;
  latencyMs: number;
  enabled: boolean;
  apiKeyPresent?: boolean;
  apiKeyLength?: number;
  timestamp?: string;
}

export interface EnhanceSummaryRequest {
  careerTitle: string;
  currentMatchScore: number;
  keyStrengths: string[];
  keyGaps: string[];
  targetRoleGoal?: string;
}

export const aiApi = {
  // Authoritative Phase 11 Endpoints
  explainCareer: (careerId?: string): Promise<AiStructuredResponse> => {
    return apiClient.post<AiStructuredResponse>('/api/ai/explain/career', { careerId });
  },

  explainSkillGap: (careerId?: string, skillId?: string): Promise<AiStructuredResponse> => {
    return apiClient.post<AiStructuredResponse>('/api/ai/explain/skill-gap', { careerId, skillId });
  },

  explainRoadmap: (): Promise<AiStructuredResponse> => {
    return apiClient.post<AiStructuredResponse>('/api/ai/explain/roadmap', {});
  },

  explainMarket: (careerId: string, geography?: string): Promise<AiStructuredResponse> => {
    return apiClient.post<AiStructuredResponse>('/api/ai/explain/market', { careerId, geography });
  },

  guideResources: (taskId?: string, skillId?: string): Promise<AiStructuredResponse> => {
    return apiClient.post<AiStructuredResponse>('/api/ai/guidance/resource', { taskId, skillId });
  },

  askAssistant: (question: string, history?: AiChatMessage[]): Promise<AiStructuredResponse> => {
    return apiClient.post<AiStructuredResponse>('/api/ai/assistant/chat', { question, history });
  },

  // Admin AI Control Endpoints
  getAdminStatus: (): Promise<AiTelemetryStatusResponse> => {
    return apiClient.get<AiTelemetryStatusResponse>('/api/admin/ai/status');
  },

  testConnection: (): Promise<AiHealthReport> => {
    return apiClient.post<AiHealthReport>('/api/admin/ai/test');
  },

  toggleAi: (enabled: boolean): Promise<{ enabled: boolean; message: string }> => {
    return apiClient.post<{ enabled: boolean; message: string }>('/api/admin/ai/toggle', { enabled });
  },

  updateModel: (model: string): Promise<{ model: string; message: string }> => {
    return apiClient.post<{ model: string; message: string }>('/api/admin/ai/model', { model });
  },

  // Legacy Endpoints (Backward Compatibility)
  enhanceSummary: (payload: EnhanceSummaryRequest): Promise<{ enhancedExplanation: string }> => {
    return apiClient.post<{ enhancedExplanation: string }>('/api/ai/enhance-summary', payload);
  },

  explainCareerLegacy: (careerId: string): Promise<{ explanation: string }> => {
    return apiClient.post<{ explanation: string }>('/api/ai/explain-career', { careerId });
  },

  explainSkillGapLegacy: (careerId: string): Promise<{ explanation: string }> => {
    return apiClient.post<{ explanation: string }>('/api/ai/explain-skill-gap', { careerId });
  },

  explainRoadmapLegacy: (careerId: string): Promise<{ explanation: string }> => {
    return apiClient.post<{ explanation: string }>('/api/ai/explain-roadmap', { careerId });
  }
};

