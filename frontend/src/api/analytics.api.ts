import { apiClient, getStoredToken } from './client';

export interface ProductEventPayload {
  eventName: string;
  eventVersion?: number;
  source?: string;
  feature?: string;
  entityType?: string;
  entityId?: string;
  properties?: Record<string, unknown>;
  idempotencyKey?: string;
  correlationId?: string;
  occurredAt?: string;
}

export interface DailyMetricPoint {
  date: string;
  eventCount?: number;
  totalEvents?: number;
  activeUsers: number;
}

export interface AnalyticsOverviewResponse {
  window: string;
  totalEvents: number;
  activeUsers: number;
  newUsers: number;
  discoveryCompletions: number;
  targetSelections: number;
  roadmapsGenerated: number;
  tasksCompleted: number;
  resourcesOpened: number;
  aiRequests: number;
  aiFallbacks: number;
  openSupportTickets?: number;
  supportTicketsCreated?: number;
  coverageStatus?: string;
  dailyActivity?: DailyMetricPoint[];
  timeline?: DailyMetricPoint[];
}

export interface FunnelStep {
  stepNumber?: number;
  stepName: string;
  eventName: string;
  userCount?: number;
  uniqueUsers?: number;
  dropoffRate?: number;
  dropOffCount?: number;
  stepConversionRate?: number;
  conversionFromPrevious?: number;
  conversionFromStart?: number;
  definition?: string;
}

export interface FunnelResponse {
  funnelName?: string;
  funnelType?: string;
  window: string;
  totalStarted?: number;
  totalCompleted?: number;
  overallConversionRate: number;
  dataCoverageStatus?: string;
  coverageStatus?: string;
  steps: FunnelStep[];
}

export interface FeatureAdoptionMetric {
  featureName: string;
  totalEvents: number;
  uniqueUsers: number;
  adoptionPercentage: number;
}

export interface FeatureAdoptionResponse {
  window: string;
  activeUsers: number;
  dataCoverageStatus: string;
  features: FeatureAdoptionMetric[];
}

export interface RankedEntityMetric {
  entityId: string;
  entityName: string;
  eventCount: number;
  uniqueUsers: number;
}

export interface CareerAnalyticsResponse {
  window: string;
  totalTargetSelections: number;
  totalCareersSaved: number;
  topTargetedCareers: RankedEntityMetric[];
  topSavedCareers: RankedEntityMetric[];
  dataCoverageStatus: string;
}

export interface RoadmapAnalyticsResponse {
  window: string;
  roadmapsGenerated: number;
  roadmapsRegenerated: number;
  tasksStarted: number;
  tasksCompleted: number;
  tasksSkipped: number;
  tasksDeferred: number;
  tasksMoved: number;
  taskCompletionRatio: number | null;
  dataCoverageStatus: string;
}

export interface ResourceAnalyticsResponse {
  window: string;
  resourcesOpened: number;
  resourcesSaved: number;
  resourcesUnsaved: number;
  resourcesRated: number;
  topOpenedResources: RankedEntityMetric[];
  topSavedResources: RankedEntityMetric[];
  dataCoverageStatus: string;
}

export interface AiProductAnalyticsResponse {
  window: string;
  totalRequests: number;
  successfulResponses: number;
  fallbackResponses: number;
  fallbackRate: number;
  averageLatencyMs: number;
  primaryProviderCount: number;
  fallbackRuleCount: number;
  requestsByUseCase: Record<string, number>;
  dataCoverageStatus: string;
}

export interface SupportAnalyticsResponse {
  window: string;
  ticketsCreated: number;
  ticketsReplied: number;
  ticketsResolved: number;
  ticketsReopened: number;
  ticketsByCategory: Record<string, number>;
  ticketsByPriority: Record<string, number>;
  resolutionRate: number;
  dataCoverageStatus: string;
}

export interface AnalyticsIntegrityReportResponse {
  status: string;
  totalEventsTracked: number;
  futureTimestampCount: number;
  prohibitedKeyDetections: number;
  duplicateIdempotencyCount: number;
  integrityWarnings: string[];
}

export const analyticsApi = {
  /**
   * Ingest a batch of events from frontend instrumentation
   */
  async ingestEvents(events: ProductEventPayload[]): Promise<{ ingestedCount: number }> {
    return apiClient.post<{ ingestedCount: number }>('/api/analytics/events', { events });
  },

  /**
   * Get overall product analytics summary & daily activity
   */
  async getOverview(window: string = '30d'): Promise<AnalyticsOverviewResponse> {
    return apiClient.get<AnalyticsOverviewResponse>(`/api/admin/analytics/overview?window=${encodeURIComponent(window)}`);
  },

  /**
   * Get funnel metrics (ACTIVATION or DISCOVERY)
   */
  async getFunnel(type: string = 'ACTIVATION', window: string = '30d'): Promise<FunnelResponse> {
    return apiClient.get<FunnelResponse>(`/api/admin/analytics/funnels?type=${encodeURIComponent(type)}&window=${encodeURIComponent(window)}`);
  },

  /**
   * Get feature adoption breakdown
   */
  async getFeatureAdoption(window: string = '30d'): Promise<FeatureAdoptionResponse> {
    return apiClient.get<FeatureAdoptionResponse>(`/api/admin/analytics/features?window=${encodeURIComponent(window)}`);
  },

  /**
   * Get career targeting & saving analytics
   */
  async getCareerAnalytics(window: string = '30d'): Promise<CareerAnalyticsResponse> {
    return apiClient.get<CareerAnalyticsResponse>(`/api/admin/analytics/careers?window=${encodeURIComponent(window)}`);
  },

  /**
   * Get roadmap execution metrics
   */
  async getRoadmapAnalytics(window: string = '30d'): Promise<RoadmapAnalyticsResponse> {
    return apiClient.get<RoadmapAnalyticsResponse>(`/api/admin/analytics/roadmap?window=${encodeURIComponent(window)}`);
  },

  /**
   * Get learning resource engagement
   */
  async getResourceAnalytics(window: string = '30d'): Promise<ResourceAnalyticsResponse> {
    return apiClient.get<ResourceAnalyticsResponse>(`/api/admin/analytics/resources?window=${encodeURIComponent(window)}`);
  },

  /**
   * Get AI response vs fallback telemetry
   */
  async getAiAnalytics(window: string = '30d'): Promise<AiProductAnalyticsResponse> {
    return apiClient.get<AiProductAnalyticsResponse>(`/api/admin/analytics/ai?window=${encodeURIComponent(window)}`);
  },

  /**
   * Get support ticket volume & resolution metrics
   */
  async getSupportAnalytics(window: string = '30d'): Promise<SupportAnalyticsResponse> {
    return apiClient.get<SupportAnalyticsResponse>(`/api/admin/analytics/support?window=${encodeURIComponent(window)}`);
  },

  /**
   * Get data hygiene & event audit integrity report
   */
  async getIntegrityReport(): Promise<AnalyticsIntegrityReportResponse> {
    return apiClient.get<AnalyticsIntegrityReportResponse>('/api/admin/analytics/integrity');
  },

  /**
   * Export summary analytics as CSV
   */
  async exportCsv(window: string = '30d'): Promise<string> {
    const token = getStoredToken();
    const res = await fetch(`/api/admin/analytics/export?window=${encodeURIComponent(window)}`, {
      headers: {
        ...(token ? { Authorization: `Bearer ${token}` } : {})
      }
    });
    if (!res.ok) {
      throw new Error(`Export failed with HTTP ${res.status}`);
    }
    return res.text();
  }
};
