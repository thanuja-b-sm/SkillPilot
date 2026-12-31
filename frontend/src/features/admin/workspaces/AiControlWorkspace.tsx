import React, { useState, useEffect } from 'react';
import {
  Sparkles,
  Cpu,
  ShieldCheck,
  Activity,
  RefreshCw,
  CheckCircle2,
  AlertTriangle,
  Clock,
  Layers,
  ShieldAlert,
  ArrowUp,
  ArrowDown,
  Settings2,
  X,
  Server,
  Cloud,
  Power
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { useApp } from '../../../context/AppContext';
import {
  aiApi,
  AiTelemetryStatusResponse,
  AdminAiProvidersOverviewResponse,
  AdminAiProviderSummary,
  AdminAiProviderTestResult
} from '../../../api/ai.api';

interface AiControlWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const AiControlWorkspace: React.FC<AiControlWorkspaceProps> = () => {
  const { showToast } = useApp();

  const [status, setStatus] = useState<AiTelemetryStatusResponse | null>(null);
  const [providersOverview, setProvidersOverview] = useState<AdminAiProvidersOverviewResponse | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isTogglingGlobal, setIsTogglingGlobal] = useState<boolean>(false);

  // Per-provider action states
  const [testingProviderId, setTestingProviderId] = useState<string | null>(null);
  const [providerTestFeedback, setProviderTestFeedback] = useState<Record<string, AdminAiProviderTestResult>>({});
  const [togglingProviderId, setTogglingProviderId] = useState<string | null>(null);
  const [isReordering, setIsReordering] = useState<boolean>(false);

  // Configure modal state (API key kept strictly ephemeral in component state; cleared on open/close/save)
  const [editingProvider, setEditingProvider] = useState<AdminAiProviderSummary | null>(null);
  const [cfgModel, setCfgModel] = useState<string>('');
  const [cfgBaseUrl, setCfgBaseUrl] = useState<string>('');
  const [cfgApiKey, setCfgApiKey] = useState<string>('');
  const [cfgClearKey, setCfgClearKey] = useState<boolean>(false);
  const [cfgEnabled, setCfgEnabled] = useState<boolean>(false);
  const [cfgTimeoutSeconds, setCfgTimeoutSeconds] = useState<string>('30');
  const [cfgMaxTokens, setCfgMaxTokens] = useState<string>('1500');
  const [cfgContextWindow, setCfgContextWindow] = useState<string>('8192');
  const [cfgError, setCfgError] = useState<string | null>(null);
  const [isSavingConfig, setIsSavingConfig] = useState<boolean>(false);

  // Idle auto-shutdown state (hours + minutes UX)
  const [idleEnabled, setIdleEnabled] = useState<boolean>(false);
  const [idleHours, setIdleHours] = useState<string>('1');
  const [idleMinutes, setIdleMinutes] = useState<string>('0');
  const [isSavingIdle, setIsSavingIdle] = useState<boolean>(false);

  const fetchAll = async () => {
    setIsLoading(true);
    try {
      const [telemetry, overview] = await Promise.all([
        aiApi.getAdminStatus(),
        aiApi.getProviders()
      ]);
      setStatus(telemetry);
      setProvidersOverview(overview);
      setIdleEnabled(Boolean(overview.idleShutdownEnabled));
      setIdleHours(String(overview.idleShutdownHours ?? 1));
      setIdleMinutes(String(overview.idleShutdownMinutes ?? 0));
    } catch {
      showToast('Failed to load AI control plane state', 'error');
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchAll();
  }, []);

  const formatIdleSummary = (hoursVal: number, minsVal: number) => {
    const parts: string[] = [];
    if (hoursVal > 0) parts.push(`${hoursVal} ${hoursVal === 1 ? 'hour' : 'hours'}`);
    if (minsVal > 0) parts.push(`${minsVal} ${minsVal === 1 ? 'minute' : 'minutes'}`);
    return parts.length > 0 ? parts.join(' and ') : '0 minutes';
  };

  const handleSaveIdleShutdown = async () => {
    const h = Math.max(0, Math.min(24, Number(idleHours) || 0));
    const m = Math.max(0, Math.min(59, Number(idleMinutes) || 0));
    if (idleEnabled && h === 0 && m === 0) {
      showToast('Set at least 1 minute for automatic idle shutdown', 'error');
      return;
    }
    if (idleEnabled && (h * 60 + m) > 24 * 60) {
      showToast('Maximum idle shutdown duration is 24 hours', 'error');
      return;
    }
    setIsSavingIdle(true);
    try {
      const updated = await aiApi.updateIdleShutdown(idleEnabled, h, m);
      setProvidersOverview(updated);
      setIdleEnabled(Boolean(updated.idleShutdownEnabled));
      setIdleHours(String(updated.idleShutdownHours ?? h));
      setIdleMinutes(String(updated.idleShutdownMinutes ?? m));
      showToast(
        idleEnabled
          ? `Idle auto-shutdown set to ${formatIdleSummary(h, m)}`
          : 'Idle auto-shutdown disabled',
        'success'
      );
    } catch (err: any) {
      const msg = err?.response?.data?.error || err?.message || 'Failed to update idle shutdown';
      showToast(msg, 'error');
    } finally {
      setIsSavingIdle(false);
    }
  };

  const globalAiEnabled = providersOverview?.globalAiEnabled ?? status?.globalAiEnabled ?? status?.enabled ?? true;
  const fallbackActive = providersOverview?.fallbackActive ?? status?.fallbackActive ?? !globalAiEnabled;
  const firstEligible = providersOverview?.firstEligibleProvider ?? status?.firstEligibleProvider ?? 'DETERMINISTIC_FALLBACK';
  const lastActualSource = providersOverview?.lastActualResponseSource ?? status?.lastActualResponseSource ?? 'NONE';
  const lastSuccessfulProvider = providersOverview?.lastSuccessfulProvider ?? status?.lastSuccessfulProvider ?? null;
  const lastSuccessfulModel = providersOverview?.lastSuccessfulModel ?? status?.lastSuccessfulModel ?? null;

  const handleToggleGlobalAi = async () => {
    const target = !globalAiEnabled;
    setIsTogglingGlobal(true);
    try {
      const res = await aiApi.toggleAi(target);
      showToast(res.message, target ? 'success' : 'warning');
      await fetchAll();
    } catch (err: any) {
      showToast(err?.message || 'Failed to update global AI switch', 'error');
    } finally {
      setIsTogglingGlobal(false);
    }
  };

  const openConfigureModal = (provider: AdminAiProviderSummary) => {
    setEditingProvider(provider);
    setCfgModel(provider.model || '');
    setCfgBaseUrl(provider.baseUrl || '');
    setCfgApiKey('');
    setCfgClearKey(false);
    setCfgEnabled(provider.enabled);
    setCfgTimeoutSeconds(String(Math.round((provider.timeoutMs ?? (provider.type === 'LOCAL' ? 120000 : 30000)) / 1000)));
    setCfgMaxTokens(String(provider.maxOutputTokens ?? (provider.type === 'LOCAL' ? 2048 : 1500)));
    setCfgContextWindow(String(provider.contextWindowTokens ?? 8192));
    setCfgError(null);
  };

  const closeConfigureModal = () => {
    setEditingProvider(null);
    setCfgApiKey('');
    setCfgClearKey(false);
    setCfgError(null);
  };

  const handleSaveProviderConfig = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingProvider) return;
    setIsSavingConfig(true);
    setCfgError(null);
    try {
      const isGemini = editingProvider.providerId.toUpperCase() === 'GEMINI';
      const payload: Record<string, unknown> = {
        enabled: cfgEnabled,
        model: cfgModel.trim(),
      };
      if (!isGemini) {
        payload.baseUrl = cfgBaseUrl.trim();
        if (cfgApiKey.trim()) {
          payload.apiKey = cfgApiKey.trim();
        }
        if (cfgClearKey) {
          payload.clearApiKey = true;
        }
        const parsedSeconds = Number(cfgTimeoutSeconds);
        if (Number.isFinite(parsedSeconds) && parsedSeconds >= 1) {
          payload.timeoutMs = Math.round(parsedSeconds * 1000);
        }
        const parsedTokens = Number(cfgMaxTokens);
        if (Number.isFinite(parsedTokens) && parsedTokens >= 256) {
          payload.maxOutputTokens = Math.round(parsedTokens);
        }
        if (editingProvider.type === 'LOCAL') {
          const parsedCtx = Number(cfgContextWindow);
          if (Number.isFinite(parsedCtx) && parsedCtx >= 1024) {
            payload.contextWindowTokens = Math.round(parsedCtx);
          }
        }
      }

      const updated = await aiApi.configureProvider(editingProvider.providerId, payload);
      setProvidersOverview(updated);
      setProviderTestFeedback((prev) => {
        const next = { ...prev };
        delete next[editingProvider.providerId];
        return next;
      });
      setCfgApiKey('');
      showToast(`${editingProvider.displayName} updated in memory (RUNTIME_ONLY)`, 'success');
      closeConfigureModal();
      const telemetry = await aiApi.getAdminStatus();
      setStatus(telemetry);
    } catch (err: any) {
      const msg = err?.response?.data?.error || err?.message || 'Failed to update provider configuration';
      setCfgError(msg);
      showToast(msg, 'error');
    } finally {
      setIsSavingConfig(false);
    }
  };

  const handleToggleProvider = async (provider: AdminAiProviderSummary) => {
    setTogglingProviderId(provider.providerId);
    try {
      const updated = await aiApi.toggleProvider(provider.providerId, !provider.enabled);
      setProvidersOverview(updated);
      showToast(
        `${provider.displayName} ${!provider.enabled ? 'enabled' : 'disabled'}`,
        'success'
      );
      const telemetry = await aiApi.getAdminStatus();
      setStatus(telemetry);
    } catch (err: any) {
      const msg = err?.response?.data?.error || err?.message || 'Failed to toggle provider';
      showToast(msg, 'error');
    } finally {
      setTogglingProviderId(null);
    }
  };

  const handleMoveProvider = async (index: number, direction: -1 | 1) => {
    if (!providersOverview) return;
    const currentOrder = [...providersOverview.providerOrder];
    const targetIndex = index + direction;
    if (targetIndex < 0 || targetIndex >= currentOrder.length) return;
    const temp = currentOrder[index];
    currentOrder[index] = currentOrder[targetIndex];
    currentOrder[targetIndex] = temp;

    setIsReordering(true);
    try {
      const updated = await aiApi.updateProviderOrder(currentOrder);
      setProvidersOverview(updated);
      showToast(`Priority updated: ${updated.providerOrder.map((p) => p.toUpperCase()).join(' -> ')}`, 'success');
      const telemetry = await aiApi.getAdminStatus();
      setStatus(telemetry);
    } catch (err: any) {
      const msg = err?.response?.data?.error || err?.message || 'Failed to update provider order';
      showToast(msg, 'error');
    } finally {
      setIsReordering(false);
    }
  };

  const handleTestProvider = async (provider: AdminAiProviderSummary) => {
    setTestingProviderId(provider.providerId);
    try {
      const result = await aiApi.testProvider(provider.providerId);
      setProviderTestFeedback((prev) => ({ ...prev, [provider.providerId]: result }));
      const updated = await aiApi.getProviders();
      setProvidersOverview(updated);
      if (result.status === 'CONNECTED') {
        showToast(`${provider.displayName} connected (${result.latencyMs}ms)`, 'success');
      } else {
        showToast(`${provider.displayName}: ${result.status}`, 'warning');
      }
    } catch (err: any) {
      const msg = err?.response?.data?.error || err?.message || 'Connection test failed';
      showToast(msg, 'error');
    } finally {
      setTestingProviderId(null);
    }
  };

  const getTestBadgeClass = (testStatus?: string | null) => {
    switch (testStatus) {
      case 'CONNECTED':
        return 'bg-emerald-950/80 text-emerald-300 border-emerald-800';
      case 'RATE_LIMITED':
      case 'MODEL_UNAVAILABLE':
      case 'TIMEOUT':
        return 'bg-amber-950/80 text-amber-300 border-amber-800';
      case 'INVALID_CREDENTIALS':
      case 'PROVIDER_UNAVAILABLE':
      case 'INVALID_CONFIGURATION':
      case 'UNKNOWN_ERROR':
        return 'bg-rose-950/80 text-rose-300 border-rose-800';
      default:
        return 'bg-slate-800 text-slate-400 border-slate-700';
    }
  };

  const globalBadge = !globalAiEnabled
    ? { label: 'LLM EXECUTION DISABLED', cls: 'bg-rose-950/80 text-rose-300 border-rose-800' }
    : fallbackActive
      ? { label: 'NO LLM PROVIDER AVAILABLE', cls: 'bg-amber-950/80 text-amber-300 border-amber-800' }
      : { label: 'READY', cls: 'bg-emerald-950/80 text-emerald-300 border-emerald-800' };

  return (
    <div className="space-y-6 text-slate-100">
      {/* Workspace Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-800">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-indigo-600 to-cyan-500 flex items-center justify-center text-white shadow-lg shadow-indigo-500/20">
            <Sparkles className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-xl font-black text-white tracking-tight flex items-center gap-2">
              AI Control Plane
              <span className="text-[10px] font-mono px-2 py-0.5 rounded-full bg-amber-950/80 text-amber-300 border border-amber-700/80">
                RUNTIME_ONLY
              </span>
            </h1>
            <p className="text-xs text-slate-400 mt-0.5">
              Single source of truth for global LLM execution, provider registry, failover priority, and telemetry.
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={fetchAll}
          disabled={isLoading}
          className="px-3.5 py-2 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-xl text-xs font-semibold flex items-center gap-1.5 transition cursor-pointer self-start sm:self-auto"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin text-indigo-400' : ''}`} />
          <span>Refresh</span>
        </button>
      </div>

      {/* SECTION A — Global AI Control */}
      <section className="p-5 rounded-2xl bg-slate-900 border border-slate-800 space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="space-y-1.5">
            <div className="flex items-center gap-2 flex-wrap">
              <Power className={`w-4 h-4 ${globalAiEnabled ? 'text-emerald-400' : 'text-rose-400'}`} />
              <h2 className="text-sm font-bold text-white">Global AI Master Switch</h2>
              <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-mono font-bold border ${globalBadge.cls}`}>
                {globalBadge.label}
              </span>
            </div>
            <p className="text-xs text-slate-400 max-w-2xl">
              {globalAiEnabled
                ? 'Eligible providers in the registry below can execute according to priority order. Deterministic fallback remains available if all providers fail.'
                : 'All LLM provider calls are globally blocked regardless of individual provider settings. Supported workflows are handled by the deterministic fallback engine.'}
            </p>
            {!globalAiEnabled && providersOverview?.globalDisabledReason && (
              <p className="text-[11px] font-mono text-amber-300">
                Reason: {providersOverview.globalDisabledReason}
              </p>
            )}
          </div>

          <button
            type="button"
            onClick={handleToggleGlobalAi}
            disabled={isTogglingGlobal || isLoading}
            className={`px-5 py-2.5 rounded-xl text-xs font-bold transition cursor-pointer shrink-0 shadow-xs ${
              globalAiEnabled
                ? 'bg-emerald-600 hover:bg-emerald-500 text-white'
                : 'bg-rose-700 hover:bg-rose-600 text-white'
            }`}
          >
            {isTogglingGlobal ? 'Updating...' : globalAiEnabled ? 'Global AI: ON' : 'Global AI: OFF'}
          </button>
        </div>

        {/* AI Automatic Idle Shutdown (hours & minutes, separate from request timeouts) */}
        <div className="pt-4 border-t border-slate-800 flex flex-col lg:flex-row lg:items-end justify-between gap-4">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <Clock className="w-4 h-4 text-cyan-400" />
              <h3 className="text-xs font-bold text-white">AI Automatic Idle Shutdown</h3>
              <span className={`text-[10px] font-mono px-1.5 py-0.5 rounded border ${
                idleEnabled
                  ? 'bg-cyan-950/70 text-cyan-300 border-cyan-800'
                  : 'bg-slate-800 text-slate-400 border-slate-700'
              }`}>
                {idleEnabled ? 'ENABLED' : 'OFF'}
              </span>
            </div>
            <p className="text-[11px] text-slate-400">
              {idleEnabled
                ? `AI automatically disables after ${formatIdleSummary(Number(idleHours) || 0, Number(idleMinutes) || 0)} of inactivity. Never interrupts active requests.`
                : 'Inactivity auto-shutdown is off. Separate from per-provider request timeouts and token generation budgets.'}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5 text-xs">
            <label className="flex items-center gap-1.5 text-[11px] text-slate-300 cursor-pointer mr-1">
              <input
                type="checkbox"
                checked={idleEnabled}
                onChange={(e) => setIdleEnabled(e.target.checked)}
                className="w-3.5 h-3.5 accent-cyan-500"
              />
              Enable
            </label>
            <label className="flex items-center gap-1.5 text-[11px] text-slate-400">
              <span>Hours</span>
              <input
                type="number"
                min={0}
                max={24}
                value={idleHours}
                onChange={(e) => setIdleHours(e.target.value)}
                aria-label="Idle shutdown hours"
                className="w-16 bg-slate-950 border border-slate-700 rounded-lg px-2 py-1.5 text-xs font-mono text-white"
              />
            </label>
            <label className="flex items-center gap-1.5 text-[11px] text-slate-400">
              <span>Minutes</span>
              <input
                type="number"
                min={0}
                max={59}
                value={idleMinutes}
                onChange={(e) => setIdleMinutes(e.target.value)}
                aria-label="Idle shutdown minutes"
                className="w-16 bg-slate-950 border border-slate-700 rounded-lg px-2 py-1.5 text-xs font-mono text-white"
              />
            </label>
            <button
              type="button"
              onClick={handleSaveIdleShutdown}
              disabled={isSavingIdle}
              className="px-3.5 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 disabled:opacity-60 text-white text-xs font-semibold cursor-pointer"
            >
              {isSavingIdle ? 'Saving...' : 'Save Timer'}
            </button>
          </div>
        </div>
      </section>

      {/* SECTION B — Provider Registry & Failover */}
      <section className="p-5 rounded-2xl bg-slate-900 border border-slate-800 space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <Layers className="w-5 h-5 text-cyan-400" />
              <h2 className="text-sm font-bold text-white">Provider Registry &amp; Failover Order</h2>
            </div>
            <p className="text-xs text-slate-400 mt-1">
              Authoritative configuration for each provider. Runtime changes apply in memory only and reset to environment defaults on backend restart.
            </p>
          </div>
        </div>

        {/* Clear Visual Failover Sequence */}
        {providersOverview && (
          <div className="p-3 rounded-xl bg-slate-950/60 border border-slate-800 flex flex-wrap items-center gap-2 text-[11px] font-mono">
            <span className="text-slate-500 uppercase font-bold mr-1">Priority:</span>
            {providersOverview.providers.map((p, idx) => (
              <React.Fragment key={p.providerId}>
                <span
                  className={`px-2 py-0.5 rounded-md border ${
                    !globalAiEnabled
                      ? 'bg-slate-900 text-slate-500 border-slate-800 line-through'
                      : p.eligible
                        ? 'bg-emerald-950/70 text-emerald-300 border-emerald-800'
                        : 'bg-slate-800 text-slate-400 border-slate-700'
                  }`}
                >
                  {idx + 1}. {p.displayName}
                </span>
                <span className="text-slate-600">-&gt;</span>
              </React.Fragment>
            ))}
            <span className="px-2 py-0.5 rounded-md border bg-indigo-950/70 text-indigo-300 border-indigo-800">
              Deterministic fallback
            </span>
          </div>
        )}

        {/* Provider Cards */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {(providersOverview?.providers || []).map((provider, idx, arr) => {
            const liveFeedback = providerTestFeedback[provider.providerId];
            const testStatus = liveFeedback?.status || provider.lastTestStatus;
            const testMsg = liveFeedback?.message || provider.lastTestMessage;
            const testLatency = liveFeedback?.latencyMs ?? provider.lastTestLatencyMs;
            const isLocal = provider.type === 'LOCAL';
            const isBusyTesting = testingProviderId === provider.providerId;
            const isBusyToggling = togglingProviderId === provider.providerId;

            return (
              <div
                key={provider.providerId}
                className="p-4 rounded-xl bg-slate-950/70 border border-slate-800 flex flex-col justify-between gap-3"
              >
                <div className="space-y-2.5">
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-2 min-w-0">
                      <div className="w-8 h-8 rounded-lg bg-slate-900 border border-slate-700 flex items-center justify-center shrink-0">
                        {isLocal ? (
                          <Server className="w-4 h-4 text-cyan-400" />
                        ) : (
                          <Cloud className="w-4 h-4 text-indigo-400" />
                        )}
                      </div>
                      <div className="min-w-0">
                        <h3 className="text-xs font-bold text-white truncate">{provider.displayName}</h3>
                        <div className="flex items-center gap-1.5 mt-0.5 flex-wrap">
                          <span className="text-[10px] font-mono text-slate-400">#{idx + 1}</span>
                          <span className="text-[10px] font-mono px-1.5 rounded bg-slate-800 text-slate-300">
                            {isLocal ? 'Local' : 'Cloud'}
                          </span>
                          <span
                            className={`text-[10px] font-mono px-1.5 rounded border ${
                              provider.enabled
                                ? 'bg-slate-800 text-slate-200 border-slate-600'
                                : 'bg-slate-900 text-slate-500 border-slate-800'
                            }`}
                          >
                            {provider.enabled ? 'Enabled' : 'Disabled'}
                          </span>
                          <span
                            className={`text-[10px] font-mono px-1.5 rounded border ${
                              provider.eligible
                                ? 'bg-emerald-950/70 text-emerald-300 border-emerald-800'
                                : 'bg-slate-900 text-slate-500 border-slate-800'
                            }`}
                          >
                            {provider.eligible ? 'Eligible' : 'Ineligible'}
                          </span>
                        </div>
                      </div>
                    </div>

                    <div className="flex items-center gap-1 shrink-0">
                      <button
                        type="button"
                        onClick={() => handleMoveProvider(idx, -1)}
                        disabled={idx === 0 || isReordering}
                        title="Move Up"
                        aria-label={`Move ${provider.displayName} up`}
                        className="p-1 rounded-md bg-slate-800 hover:bg-slate-700 disabled:opacity-40 text-slate-300 cursor-pointer"
                      >
                        <ArrowUp className="w-3.5 h-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => handleMoveProvider(idx, 1)}
                        disabled={idx === arr.length - 1 || isReordering}
                        title="Move Down"
                        aria-label={`Move ${provider.displayName} down`}
                        className="p-1 rounded-md bg-slate-800 hover:bg-slate-700 disabled:opacity-40 text-slate-300 cursor-pointer"
                      >
                        <ArrowDown className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>

                  <div className="space-y-1.5 text-[11px] bg-slate-900/70 p-2.5 rounded-lg border border-slate-800/80">
                    <div className="flex justify-between gap-2">
                      <span className="text-slate-500">Model:</span>
                      <span className="font-mono text-cyan-300 truncate max-w-[165px]" title={provider.model || 'Not configured'}>
                        {provider.model || 'Not configured'}
                      </span>
                    </div>
                    <div className="flex justify-between gap-2">
                      <span className="text-slate-500">Credentials:</span>
                      <span className="font-mono text-slate-300">
                        {provider.apiKeyConfigured
                          ? `Configured (${provider.keySource})`
                          : provider.requireApiKey
                            ? 'Missing'
                            : 'Not Required'}
                      </span>
                    </div>
                    {provider.baseUrl && (
                      <div className="flex justify-between gap-2">
                        <span className="text-slate-500">Endpoint:</span>
                        <span className="font-mono text-slate-400 truncate max-w-[165px]" title={provider.baseUrl}>
                          {provider.baseUrl}
                        </span>
                      </div>
                    )}
                    <div className="flex justify-between gap-2">
                      <span className="text-slate-500">Last Test:</span>
                      <span className="font-mono text-slate-300">
                        {testStatus ? `${testStatus}${testLatency != null ? ` (${testLatency}ms)` : ''}` : 'Not Yet Tested'}
                      </span>
                    </div>
                    {(provider.maxOutputTokens != null || provider.timeoutMs != null) && (
                      <div className="flex justify-between gap-2 pt-1 border-t border-slate-800/60 text-[10px]">
                        <span className="text-slate-500">
                          Budget: <strong className="font-mono text-slate-300">{provider.maxOutputTokens ?? '—'} tok</strong>
                        </span>
                        <span className="text-slate-500">
                          Timeout: <strong className="font-mono text-slate-300">{provider.timeoutMs ? `${Math.round(provider.timeoutMs / 1000)}s` : '—'}</strong>
                        </span>
                      </div>
                    )}
                  </div>

                  {testStatus && testMsg && (
                    <div className={`p-2 rounded-lg border text-[10px] leading-snug break-words ${getTestBadgeClass(testStatus)}`}>
                      {testMsg}
                    </div>
                  )}
                </div>

                <div className="flex items-center gap-1.5 pt-1 border-t border-slate-800/80">
                  <button
                    type="button"
                    onClick={() => openConfigureModal(provider)}
                    className="flex-1 px-2.5 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-[11px] font-semibold flex items-center justify-center gap-1 cursor-pointer"
                  >
                    <Settings2 className="w-3.5 h-3.5" />
                    Configure
                  </button>
                  <button
                    type="button"
                    onClick={() => handleTestProvider(provider)}
                    disabled={isBusyTesting || !globalAiEnabled}
                    title={!globalAiEnabled ? 'Enable Global AI first to run tests' : 'Test provider connection'}
                    className="flex-1 px-2.5 py-1.5 rounded-lg bg-indigo-600/90 hover:bg-indigo-500 disabled:opacity-50 text-white text-[11px] font-semibold flex items-center justify-center gap-1 cursor-pointer"
                  >
                    <Activity className={`w-3.5 h-3.5 ${isBusyTesting ? 'animate-spin' : ''}`} />
                    {isBusyTesting ? 'Testing...' : 'Test'}
                  </button>
                  <button
                    type="button"
                    onClick={() => handleToggleProvider(provider)}
                    disabled={isBusyToggling}
                    className={`px-2.5 py-1.5 rounded-lg text-[11px] font-bold cursor-pointer ${
                      provider.enabled
                        ? 'bg-emerald-700/80 hover:bg-emerald-600 text-white'
                        : 'bg-slate-800 hover:bg-slate-700 text-slate-300'
                    }`}
                  >
                    {provider.enabled ? 'On' : 'Off'}
                  </button>
                </div>
              </div>
            );
          })}
        </div>

        {!providersOverview && (
          <p className="text-xs text-slate-500 italic">Loading provider registry...</p>
        )}
      </section>

      {/* SECTION C — Active Provider & Live Status (Read-Only) */}
      <section className="p-5 rounded-2xl bg-slate-900 border border-slate-800 space-y-4">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div className="flex items-center gap-2">
            <Cpu className="w-5 h-5 text-indigo-400" />
            <h2 className="text-sm font-bold text-white">Active Provider &amp; Live Status</h2>
          </div>
          <span className="text-[11px] text-slate-400">
            Read-only runtime state. Eligible providers are not necessarily the last provider that answered.
          </span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
          <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-500">Global AI State</span>
            <p className={`text-xs font-mono font-bold ${globalAiEnabled ? 'text-emerald-400' : 'text-rose-400'}`}>
              {globalAiEnabled ? 'ON' : 'OFF (LLM Calls Blocked)'}
            </p>
          </div>

          <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-500">First Eligible Provider</span>
            <p className={`text-xs font-mono font-bold ${fallbackActive ? 'text-amber-300' : 'text-cyan-300'}`}>
              {!globalAiEnabled ? 'None (Globally Disabled)' : firstEligible}
            </p>
          </div>

          <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-500">Last Response Source</span>
            <p className={`text-xs font-mono font-bold ${
              lastActualSource === 'DETERMINISTIC_FALLBACK'
                ? 'text-amber-300'
                : lastActualSource === 'NONE'
                  ? 'text-slate-400'
                  : 'text-emerald-300'
            }`}>
              {lastActualSource === 'NONE' ? 'No requests recorded' : lastActualSource}
            </p>
          </div>

          <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-500">Last Successful Provider / Model</span>
            <p className="text-xs font-mono text-slate-200 truncate" title={lastSuccessfulProvider ? `${lastSuccessfulProvider} / ${lastSuccessfulModel || 'Unknown'}` : 'None yet'}>
              {lastSuccessfulProvider
                ? `${lastSuccessfulProvider}${lastSuccessfulModel ? ` (${lastSuccessfulModel})` : ''}`
                : 'None recorded'}
            </p>
          </div>

          <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-500">Deterministic Fallback</span>
            <p className="text-xs font-mono font-bold text-indigo-300">
              AVAILABLE {fallbackActive ? '(Active)' : '(Standby)'}
            </p>
          </div>

          <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="text-[10px] uppercase font-bold text-slate-500">Last Provider Error</span>
            <p className="text-xs font-mono text-rose-300 truncate" title={status?.lastProviderError || 'None'}>
              {status?.lastProviderError || 'None'}
            </p>
          </div>
        </div>
      </section>

      {/* SECTION D — Usage & Telemetry */}
      <section className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-xl bg-slate-900 border border-slate-800 space-y-1">
          <div className="flex items-center justify-between text-slate-400">
            <span className="text-xs font-semibold">Total Requests</span>
            <Activity className="w-4 h-4 text-indigo-400" />
          </div>
          <div className="text-2xl font-black text-white font-mono">
            {status?.totalRequests ?? 0}
          </div>
          <p className="text-[10px] text-slate-500">Cumulative AI queries</p>
        </div>

        <div className="p-4 rounded-xl bg-slate-900 border border-slate-800 space-y-1">
          <div className="flex items-center justify-between text-slate-400">
            <span className="text-xs font-semibold">Successful LLM Calls</span>
            <CheckCircle2 className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="text-2xl font-black text-emerald-400 font-mono">
            {status?.successfulRequests ?? 0}
          </div>
          <p className="text-[10px] text-slate-500">Grounded provider responses</p>
        </div>

        <div className="p-4 rounded-xl bg-slate-900 border border-slate-800 space-y-1">
          <div className="flex items-center justify-between text-slate-400">
            <span className="text-xs font-semibold">Deterministic Fallbacks</span>
            <AlertTriangle className="w-4 h-4 text-amber-400" />
          </div>
          <div className="text-2xl font-black text-amber-400 font-mono">
            {status?.failureRequests ?? 0}
          </div>
          <p className="text-[10px] text-slate-500">Rule engine responses</p>
        </div>

        <div className="p-4 rounded-xl bg-slate-900 border border-slate-800 space-y-1">
          <div className="flex items-center justify-between text-slate-400">
            <span className="text-xs font-semibold">Average Latency</span>
            <Clock className="w-4 h-4 text-cyan-400" />
          </div>
          <div className="text-2xl font-black text-cyan-400 font-mono">
            {status?.averageLatencyMs ? `${status.averageLatencyMs.toFixed(0)}ms` : '—'}
          </div>
          <p className="text-[10px] text-slate-500">End-to-end response time</p>
        </div>
      </section>

      {/* SECTION E — Prompt Registry & Grounding Guardrails */}
      <section className="p-5 rounded-2xl bg-slate-900 border border-slate-800 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <ShieldAlert className="w-5 h-5 text-indigo-400" />
            <h2 className="text-sm font-bold text-white">Prompt Registry &amp; Grounding Guardrails</h2>
          </div>
          <span className="text-xs font-mono text-slate-400">6 Authoritative Surfaces</span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-800 text-slate-500 uppercase tracking-wider text-[10px]">
                <th className="py-2.5 px-3">Surface</th>
                <th className="py-2.5 px-3">Prompt Version</th>
                <th className="py-2.5 px-3">Grounding Source</th>
                <th className="py-2.5 px-3">Invariant Protection</th>
                <th className="py-2.5 px-3 text-right">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 font-sans">
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Career Recommendation</td>
                <td className="py-3 px-3 font-mono text-indigo-300">career-explanation-v1</td>
                <td className="py-3 px-3 text-slate-400">Phase 4 Suitability &amp; Confidence</td>
                <td className="py-3 px-3 text-slate-400">No score recalculation, no hallucinated roles</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Skill Gap Diagnostics</td>
                <td className="py-3 px-3 font-mono text-indigo-300">skill-gap-explanation-v1</td>
                <td className="py-3 px-3 text-slate-400">Phase 4 Readiness Gaps &amp; Prerequisites</td>
                <td className="py-3 px-3 text-slate-400">Missing evidence is never negative evidence</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Adaptive Roadmap Focus</td>
                <td className="py-3 px-3 font-mono text-indigo-300">roadmap-explanation-v1</td>
                <td className="py-3 px-3 text-slate-400">Roadmap v7.0 Sequence &amp; Feasibility</td>
                <td className="py-3 px-3 text-slate-400">Cannot modify phase deadlines or ordering</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Market Intelligence Trends</td>
                <td className="py-3 px-3 font-mono text-indigo-300">market-explanation-v1</td>
                <td className="py-3 px-3 text-slate-400">O*NET 31.1 / BLS Reference Observations</td>
                <td className="py-3 px-3 text-slate-400">No fabricated salary ranges or external links</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Learning Resource Guidance</td>
                <td className="py-3 px-3 font-mono text-indigo-300">resource-guidance-v1</td>
                <td className="py-3 px-3 text-slate-400">Verified Catalog Links &amp; Ratings</td>
                <td className="py-3 px-3 text-slate-400">Cannot invent unverified external URLs</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Career Assistant Chat</td>
                <td className="py-3 px-3 font-mono text-indigo-300">career-assistant-v1</td>
                <td className="py-3 px-3 text-slate-400">Authenticated Student Profile Snapshot</td>
                <td className="py-3 px-3 text-slate-400">Bounded history, prohibited guarantees filter</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 text-xs text-slate-300 pt-2">
          <div className="p-3 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="font-bold text-indigo-300 flex items-center gap-1.5">
              <ShieldCheck className="w-3.5 h-3.5" /> Read-Only Intelligence Layer
            </span>
            <p className="text-slate-400 leading-relaxed text-[11px]">
              LLMs never compute suitability, readiness, skill gaps, or roadmap schedules. All scoring stays deterministic.
            </p>
          </div>
          <div className="p-3 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="font-bold text-indigo-300 block">Zero Hallucination Enforcement</span>
            <p className="text-slate-400 leading-relaxed text-[11px]">
              Schema validators enforce JSON structure and drop unvetted URLs before responses reach students.
            </p>
          </div>
          <div className="p-3 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="font-bold text-indigo-300 block">Unassessed != Zero</span>
            <p className="text-slate-400 leading-relaxed text-[11px]">
              Missing evidence stays NULL/unassessed rather than being treated as zero proficiency.
            </p>
          </div>
        </div>
      </section>

      {/* Single Authoritative Configure Provider Modal */}
      {editingProvider && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4" role="dialog" aria-modal="true" aria-labelledby="cfg-modal-title">
          <div className="w-full max-w-md rounded-2xl bg-slate-900 border border-slate-700 shadow-2xl overflow-hidden">
            <div className="flex items-center justify-between px-5 py-4 border-b border-slate-800">
              <div>
                <h3 id="cfg-modal-title" className="text-sm font-bold text-white">
                  Configure {editingProvider.displayName}
                </h3>
                <p className="text-[11px] text-slate-400 mt-0.5">
                  RUNTIME_ONLY: stored in backend memory and reset on restart.
                </p>
              </div>
              <button
                type="button"
                onClick={closeConfigureModal}
                aria-label="Close modal"
                className="p-1.5 rounded-lg hover:bg-slate-800 text-slate-400 hover:text-white cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveProviderConfig} className="p-5 space-y-4 text-xs">
              {cfgError && (
                <div className="p-2.5 rounded-lg bg-rose-950/70 border border-rose-800 text-rose-300 text-[11px]">
                  {cfgError}
                </div>
              )}

              <label className="flex items-center justify-between p-3 rounded-xl bg-slate-950 border border-slate-800 cursor-pointer">
                <span className="font-semibold text-slate-200">Enable Provider</span>
                <input
                  type="checkbox"
                  checked={cfgEnabled}
                  onChange={(e) => setCfgEnabled(e.target.checked)}
                  className="w-4 h-4 accent-indigo-500"
                />
              </label>

              <div className="space-y-1.5">
                <label className="text-[11px] font-semibold text-slate-300 block">Model Identifier</label>
                <input
                  type="text"
                  value={cfgModel}
                  onChange={(e) => setCfgModel(e.target.value)}
                  placeholder={editingProvider.providerId === 'OLLAMA' ? 'e.g., llama3.2:3b' : editingProvider.providerId === 'OPENROUTER' ? 'e.g., z-ai/glm-5.3:free' : 'e.g., gemini-2.5-flash'}
                  className="w-full bg-slate-950 border border-slate-700 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-hidden focus:border-indigo-500"
                />
              </div>

              {editingProvider.providerId.toUpperCase() !== 'GEMINI' ? (
                <>
                  <div className="space-y-1.5">
                    <label className="text-[11px] font-semibold text-slate-300 block">
                      Base URL {editingProvider.type === 'LOCAL' ? '(Loopback only)' : '(Public HTTPS only)'}
                    </label>
                    <input
                      type="text"
                      value={cfgBaseUrl}
                      onChange={(e) => setCfgBaseUrl(e.target.value)}
                      placeholder={editingProvider.type === 'LOCAL' ? 'http://localhost:11434/v1' : 'https://openrouter.ai/api/v1'}
                      className="w-full bg-slate-950 border border-slate-700 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-hidden focus:border-indigo-500"
                    />
                  </div>

                  {editingProvider.requireApiKey && (
                    <div className="space-y-1.5">
                      <label className="text-[11px] font-semibold text-slate-300 block">
                        API Key (write-only, never returned or stored in DB)
                      </label>
                      <input
                        type="password"
                        value={cfgApiKey}
                        onChange={(e) => {
                          setCfgApiKey(e.target.value);
                          if (e.target.value) setCfgClearKey(false);
                        }}
                        autoComplete="new-password"
                        placeholder={editingProvider.apiKeyConfigured ? 'Configured - leave blank to keep current key' : 'Enter API key...'}
                        className="w-full bg-slate-950 border border-slate-700 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-hidden focus:border-indigo-500"
                      />
                      {editingProvider.apiKeyConfigured && (
                        <label className="flex items-center gap-2 text-[11px] text-slate-400 pt-1 cursor-pointer">
                          <input
                            type="checkbox"
                            checked={cfgClearKey}
                            onChange={(e) => {
                              setCfgClearKey(e.target.checked);
                              if (e.target.checked) setCfgApiKey('');
                            }}
                            className="accent-rose-500"
                          />
                          Clear in-memory API key
                        </label>
                      )}
                    </div>
                  )}

                  <div className="grid grid-cols-2 gap-3">
                    <div className="space-y-1.5">
                      <label className="text-[11px] font-semibold text-slate-300 block">
                        Generation Budget (tokens)
                      </label>
                      <input
                        type="number"
                        min={256}
                        max={3072}
                        step={128}
                        value={cfgMaxTokens}
                        onChange={(e) => setCfgMaxTokens(e.target.value)}
                        className="w-full bg-slate-950 border border-slate-700 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-hidden focus:border-indigo-500"
                      />
                      <span className="text-[10px] text-slate-500 block">Max output incl. reasoning</span>
                    </div>

                    <div className="space-y-1.5">
                      <label className="text-[11px] font-semibold text-slate-300 block">
                        Request Timeout (seconds)
                      </label>
                      <input
                        type="number"
                        min={1}
                        max={180}
                        step={5}
                        value={cfgTimeoutSeconds}
                        onChange={(e) => setCfgTimeoutSeconds(e.target.value)}
                        className="w-full bg-slate-950 border border-slate-700 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-hidden focus:border-indigo-500"
                      />
                      <span className="text-[10px] text-slate-500 block">Per-request limit (not idle)</span>
                    </div>
                  </div>

                  {editingProvider.type === 'LOCAL' && (
                    <div className="space-y-1.5">
                      <label className="text-[11px] font-semibold text-slate-300 block">
                        Context Window (tokens, local Ollama)
                      </label>
                      <input
                        type="number"
                        min={1024}
                        max={32768}
                        step={1024}
                        value={cfgContextWindow}
                        onChange={(e) => setCfgContextWindow(e.target.value)}
                        className="w-full bg-slate-950 border border-slate-700 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-hidden focus:border-indigo-500"
                      />
                      <span className="text-[10px] text-slate-500 block">Passed to Ollama as num_ctx (default 8192)</span>
                    </div>
                  )}
                </>
              ) : (
                <div className="p-3 rounded-xl bg-slate-950/60 border border-slate-800 text-[11px] text-slate-400">
                  Gemini credentials are managed via <span className="font-mono text-slate-300">GEMINI_API_KEY</span> in the server environment and are preserved automatically.
                </div>
              )}

              <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-800">
                <button
                  type="button"
                  onClick={closeConfigureModal}
                  className="px-3.5 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-300 font-semibold cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={isSavingConfig}
                  className="px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-500 disabled:opacity-60 text-white font-bold cursor-pointer"
                >
                  {isSavingConfig ? 'Saving...' : 'Save Runtime Config'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
