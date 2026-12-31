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
  globalAiEnabled?: boolean;
  fallbackActive?: boolean;
  firstEligibleProvider?: string;
  lastActualResponseSource?: string;
  lastSuccessfulProvider?: string | null;
  lastSuccessfulModel?: string | null;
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
  providers?: Array<{
    providerId: string;
    displayName: string;
    model: string;
    enabled: boolean;
    type: 'CLOUD' | 'LOCAL' | string;
    apiKeyConfigured: boolean;
    eligible: boolean;
  }>;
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

export interface AdminAiProviderSummary {
  providerId: string;
  displayName: string;
  type: 'CLOUD' | 'LOCAL' | string;
  enabled: boolean;
  model: string;
  baseUrl?: string | null;
  apiKeyConfigured: boolean;
  requireApiKey: boolean;
  eligible: boolean;
  orderIndex: number;
  configurationMode: 'RUNTIME_ONLY' | string;
  keySource: 'ENVIRONMENT' | 'RUNTIME_ONLY' | 'NOT_REQUIRED' | 'NOT_CONFIGURED' | string;
  connectTimeoutMs?: number | null;
  timeoutMs?: number | null;
  maxOutputTokens?: number | null;
  contextWindowTokens?: number | null;
  lastTestStatus?: string | null;
  lastTestMessage?: string | null;
  lastTestLatencyMs?: number | null;
  lastTestAt?: string | null;
}

export interface AdminAiProvidersOverviewResponse {
  globalAiEnabled: boolean;
  globalStatus: 'READY' | 'NO_PROVIDER_AVAILABLE' | 'GLOBALLY_DISABLED' | string;
  globalDisabledReason?: string | null;
  idleShutdownEnabled?: boolean;
  idleShutdownHours?: number;
  idleShutdownMinutes?: number;
  idleShutdownTimeoutMinutes?: number;
  activeRequestCount?: number;
  lastActivityAt?: string | null;
  configurationMode: 'RUNTIME_ONLY' | string;
  persistenceNotice: string;
  providerOrder: string[];
  firstEligibleProvider: string;
  lastActualResponseSource: string;
  lastSuccessfulProvider?: string | null;
  lastSuccessfulModel?: string | null;
  fallbackActive: boolean;
  providers: AdminAiProviderSummary[];
}

export interface AdminAiProviderConfigRequest {
  enabled?: boolean;
  model?: string;
  baseUrl?: string;
  apiKey?: string;
  clearApiKey?: boolean;
  connectTimeoutMs?: number;
  timeoutMs?: number;
  maxOutputTokens?: number;
  contextWindowTokens?: number;
}

export interface AdminAiProviderTestResult {
  providerId: string;
  status:
    | 'CONNECTED'
    | 'INVALID_CREDENTIALS'
    | 'MODEL_UNAVAILABLE'
    | 'RATE_LIMITED'
    | 'TIMEOUT'
    | 'PROVIDER_UNAVAILABLE'
    | 'INVALID_CONFIGURATION'
    | 'UNKNOWN_ERROR'
    | string;
  message: string;
  model: string;
  latencyMs: number;
  testedAt?: string;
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

  // Phase 9.3: Multi-Provider Runtime Management Endpoints
  getProviders: (): Promise<AdminAiProvidersOverviewResponse> => {
    return apiClient.get<AdminAiProvidersOverviewResponse>('/api/admin/ai/providers');
  },

  configureProvider: (
    providerId: string,
    payload: AdminAiProviderConfigRequest
  ): Promise<AdminAiProvidersOverviewResponse> => {
    return apiClient.post<AdminAiProvidersOverviewResponse>(
      `/api/admin/ai/providers/${encodeURIComponent(providerId)}/configure`,
      payload
    );
  },

  toggleProvider: (
    providerId: string,
    enabled: boolean
  ): Promise<AdminAiProvidersOverviewResponse> => {
    return apiClient.post<AdminAiProvidersOverviewResponse>(
      `/api/admin/ai/providers/${encodeURIComponent(providerId)}/toggle`,
      { enabled }
    );
  },

  updateProviderOrder: (
    providerOrder: string[]
  ): Promise<AdminAiProvidersOverviewResponse> => {
    return apiClient.post<AdminAiProvidersOverviewResponse>(
      '/api/admin/ai/providers/order',
      { providerOrder }
    );
  },

  testProvider: (providerId: string): Promise<AdminAiProviderTestResult> => {
    return apiClient.post<AdminAiProviderTestResult>(
      `/api/admin/ai/providers/${encodeURIComponent(providerId)}/test`
    );
  },

  updateIdleShutdown: (
    enabled: boolean,
    hours: number,
    minutes: number
  ): Promise<AdminAiProvidersOverviewResponse> => {
    return apiClient.post<AdminAiProvidersOverviewResponse>('/api/admin/ai/idle-shutdown', {
      enabled,
      hours,
      minutes
    });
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

