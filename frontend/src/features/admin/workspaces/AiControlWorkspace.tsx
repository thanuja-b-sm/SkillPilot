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
  Zap, 
  Sliders, 
  Database,
  Lock,
  Layers,
  Terminal,
  ShieldAlert
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { useApp } from '../../../context/AppContext';
import { aiApi, AiTelemetryStatusResponse, AiHealthReport } from '../../../api/ai.api';

interface AiControlWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const AiControlWorkspace: React.FC<AiControlWorkspaceProps> = () => {
  const { showToast } = useApp();

  const [status, setStatus] = useState<AiTelemetryStatusResponse | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isTesting, setIsTesting] = useState<boolean>(false);
  const [testResult, setTestResult] = useState<AiHealthReport | null>(null);

  // Model update state
  const [modelInput, setModelInput] = useState<string>('gemini-3.8-flash');
  const [isUpdatingModel, setIsUpdatingModel] = useState<boolean>(false);

  // Toggle state
  const [isToggling, setIsToggling] = useState<boolean>(false);

  const fetchStatus = async () => {
    setIsLoading(true);
    try {
      const data = await aiApi.getAdminStatus();
      setStatus(data);
      if (data.configuredModel) {
        setModelInput(data.configuredModel);
      }
    } catch (err: any) {
      showToast('Failed to fetch AI telemetry status', 'error');
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchStatus();
  }, []);

  const handleTestConnection = async () => {
    setIsTesting(true);
    setTestResult(null);
    try {
      const report = await aiApi.testConnection();
      setTestResult(report);
      if (report.status === 'CONNECTED' || report.status === 'HEALTHY') {
        showToast('AI Provider connection verified successfully', 'success');
      } else {
        showToast(`AI Provider returned: ${report.status}`, 'warning');
      }
      fetchStatus();
    } catch (err: any) {
      showToast(err?.message || 'AI connection test failed', 'error');
    } finally {
      setIsTesting(false);
    }
  };

  const handleToggleAi = async () => {
    if (!status) return;
    const targetState = !status.enabled;
    setIsToggling(true);
    try {
      const res = await aiApi.toggleAi(targetState);
      showToast(res.message, 'success');
      fetchStatus();
    } catch (err: any) {
      showToast(err?.message || 'Failed to toggle AI state', 'error');
    } finally {
      setIsToggling(false);
    }
  };

  const handleUpdateModel = async (newModel?: string) => {
    const target = (newModel || modelInput).trim();
    if (!target) return;
    setIsUpdatingModel(true);
    try {
      const res = await aiApi.updateModel(target);
      setModelInput(target);
      showToast(res.message, 'success');
      fetchStatus();
    } catch (err: any) {
      showToast(err?.message || 'Failed to update model', 'error');
    } finally {
      setIsUpdatingModel(false);
    }
  };

  const getStatusBadge = (statusStr?: string) => {
    switch (statusStr) {
      case 'GEMINI_CONNECTED':
      case 'CONNECTED':
      case 'HEALTHY':
        return {
          bg: 'bg-emerald-950/80 text-emerald-300 border-emerald-800',
          dot: 'bg-emerald-400',
          label: 'GEMINI_CONNECTED'
        };
      case 'GEMINI_QUOTA_ERROR':
        return {
          bg: 'bg-amber-950/80 text-amber-300 border-amber-800',
          dot: 'bg-amber-400',
          label: 'GEMINI_QUOTA_ERROR'
        };
      case 'GEMINI_PROJECT_DENIED':
        return {
          bg: 'bg-rose-950/80 text-rose-300 border-rose-800',
          dot: 'bg-rose-400',
          label: 'GEMINI_PROJECT_DENIED'
        };
      case 'GEMINI_AUTH_ERROR':
      case 'AUTHENTICATION_FAILED':
        return {
          bg: 'bg-rose-950/80 text-rose-300 border-rose-800',
          dot: 'bg-rose-400',
          label: 'GEMINI_AUTH_ERROR'
        };
      case 'GEMINI_MODEL_ERROR':
        return {
          bg: 'bg-amber-950/80 text-amber-300 border-amber-800',
          dot: 'bg-amber-400',
          label: 'GEMINI_MODEL_ERROR'
        };
      case 'GEMINI_UNAVAILABLE':
        return {
          bg: 'bg-rose-950/80 text-rose-300 border-rose-800',
          dot: 'bg-rose-400',
          label: 'GEMINI_UNAVAILABLE'
        };
      case 'FALLBACK_ONLY':
        return {
          bg: 'bg-slate-800 text-amber-300 border-amber-700',
          dot: 'bg-amber-500',
          label: 'FALLBACK_ONLY'
        };
      case 'DISABLED':
        return {
          bg: 'bg-slate-800 text-slate-400 border-slate-700',
          dot: 'bg-slate-500',
          label: 'DISABLED'
        };
      default:
        return {
          bg: 'bg-amber-950/80 text-amber-300 border-amber-800',
          dot: 'bg-amber-400',
          label: statusStr || 'FALLBACK_ONLY'
        };
    }
  };

  const badge = getStatusBadge(status?.status);
  const isConnectionLive = status?.connectionStatus === 'CONNECTED';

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
              AI Experience & Model Control Plane
              <span className="text-[10px] font-mono px-2 py-0.5 rounded-full bg-indigo-950 text-indigo-300 border border-indigo-700/80">
                PHASE 11.1
              </span>
            </h1>
            <p className="text-xs text-slate-400 mt-0.5">
              Gemini model governance, telemetry monitoring, failover verification, and grounding guardrails.
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={fetchStatus}
            disabled={isLoading}
            className="px-3 py-2 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-xl text-xs font-semibold flex items-center gap-1.5 transition cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin text-indigo-400' : ''}`} />
            <span>Refresh</span>
          </button>

          <button
            onClick={handleTestConnection}
            disabled={isTesting || isLoading}
            className="px-4 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl text-xs font-bold flex items-center gap-1.5 transition cursor-pointer shadow-xs"
          >
            <Activity className={`w-3.5 h-3.5 ${isTesting ? 'animate-spin' : ''}`} />
            <span>{isTesting ? 'Testing Provider...' : 'Test AI Connection'}</span>
          </button>
        </div>
      </div>

      {/* Primary Configuration & Status Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Card 1: Provider Status & Identity */}
        <div className="lg:col-span-2 p-5 rounded-2xl bg-slate-900 border border-slate-800 space-y-5">
          <div className="flex items-center justify-between flex-wrap gap-2">
            <div className="flex items-center gap-2">
              <Cpu className="w-5 h-5 text-indigo-400" />
              <h2 className="text-sm font-bold text-white">Active Provider & Live Status</h2>
            </div>
            <div className="flex items-center gap-2">
              <span className={`px-2.5 py-0.5 rounded-full text-[11px] font-mono font-bold border ${
                isConnectionLive
                  ? 'bg-emerald-950/80 text-emerald-300 border-emerald-800'
                  : 'bg-rose-950/80 text-rose-300 border-rose-800'
              }`}>
                Connection: {status?.connectionStatus || (isConnectionLive ? 'CONNECTED' : 'NOT CONNECTED')}
              </span>
              <div className={`px-2.5 py-0.5 rounded-full text-xs font-mono font-bold flex items-center gap-2 border ${badge.bg}`}>
                <span className={`w-2 h-2 rounded-full ${badge.dot}`} />
                <span>{badge.label}</span>
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
              <span className="text-[10px] uppercase font-bold text-slate-500">AI Provider</span>
              <p className="text-xs font-semibold text-slate-200">
                {status?.provider || 'Gemini'}
              </p>
            </div>

            <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
              <span className="text-[10px] uppercase font-bold text-slate-500">Configured Model</span>
              <p className="text-xs font-mono font-bold text-cyan-400">
                {status?.configuredModel || 'gemini-3.8-flash'}
              </p>
            </div>

            <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
              <span className="text-[10px] uppercase font-bold text-slate-500">Fallback Status</span>
              <p className="text-xs font-mono font-bold text-amber-300">
                {status?.fallbackStatus || 'AVAILABLE'}
              </p>
            </div>

            <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
              <span className="text-[10px] uppercase font-bold text-slate-500">Current Response Source</span>
              <p className={`text-xs font-mono font-bold ${
                status?.currentResponseSource === 'GEMINI' ? 'text-emerald-400' : 'text-amber-400'
              }`}>
                {status?.currentResponseSource || 'FALLBACK'}
              </p>
            </div>

            <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
              <span className="text-[10px] uppercase font-bold text-slate-500">API Key Masked State</span>
              <p className="text-xs font-mono text-slate-300 flex items-center gap-1.5">
                <Lock className="w-3.5 h-3.5 text-indigo-400" />
                {status?.apiKeyPresent ? `Present (${status?.apiKeyLength ?? 53} chars)` : 'Not Configured'}
              </p>
            </div>

            <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
              <span className="text-[10px] uppercase font-bold text-slate-500">Cache TTL / Timeout</span>
              <p className="text-xs font-mono text-slate-300">
                {status?.cacheTtlMinutes || 60} min / {status?.timeoutMs || 15000} ms
              </p>
            </div>
          </div>

          {/* Last Provider Test & Last Provider Error Callouts */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
            <div className="p-3 rounded-xl bg-slate-950/40 border border-slate-800 space-y-1">
              <span className="text-[10px] uppercase font-bold text-slate-500">Last Provider Test</span>
              <p className="font-mono text-slate-300">
                {status?.lastProviderTest ? new Date(status.lastProviderTest).toLocaleString() : 'Not executed in current session'}
              </p>
            </div>
            <div className="p-3 rounded-xl bg-slate-950/40 border border-slate-800 space-y-1">
              <span className="text-[10px] uppercase font-bold text-slate-500">Last Provider Error</span>
              <p className="font-mono text-rose-300 truncate" title={status?.lastProviderError || 'None'}>
                {status?.lastProviderError || 'None'}
              </p>
            </div>
          </div>

          {/* Model Switcher & Control */}
          <div className="p-4 rounded-xl bg-slate-950/40 border border-slate-800/80 space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold text-slate-300 flex items-center gap-1.5">
                <Sliders className="w-4 h-4 text-cyan-400" />
                Model Override & Configuration
              </span>
              <div className="flex items-center gap-2">
                <span className="text-xs text-slate-400">Master Switch:</span>
                <button
                  onClick={handleToggleAi}
                  disabled={isToggling}
                  className={`px-3 py-1 rounded-lg text-xs font-bold transition cursor-pointer ${
                    status?.enabled 
                      ? 'bg-emerald-600 hover:bg-emerald-500 text-white' 
                      : 'bg-rose-700 hover:bg-rose-600 text-white'
                  }`}
                >
                  {status?.enabled ? 'AI Enabled' : 'AI Disabled'}
                </button>
              </div>
            </div>

            <div className="flex flex-col sm:flex-row gap-2">
              <input
                type="text"
                value={modelInput}
                onChange={(e) => setModelInput(e.target.value)}
                placeholder="e.g., gemini-3.8-flash"
                className="flex-1 bg-slate-900 border border-slate-700 rounded-xl px-3.5 py-2 text-xs font-mono text-white focus:outline-hidden focus:border-indigo-500"
              />
              <button
                onClick={() => handleUpdateModel()}
                disabled={isUpdatingModel}
                className="px-4 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl text-xs font-semibold transition cursor-pointer"
              >
                {isUpdatingModel ? 'Updating...' : 'Set Model'}
              </button>
            </div>

            {/* Quick model presets */}
            <div className="flex items-center gap-2 text-xs">
              <span className="text-[10px] text-slate-500 uppercase font-bold">Quick Presets:</span>
              {['gemini-3.8-flash', 'gemini-2.5-flash', 'gemini-2.5-pro'].map((m) => (
                <button
                  key={m}
                  onClick={() => handleUpdateModel(m)}
                  className={`px-2 py-0.5 rounded-md font-mono text-[11px] transition cursor-pointer ${
                    status?.configuredModel === m
                      ? 'bg-indigo-600 text-white font-bold'
                      : 'bg-slate-800 text-slate-300 hover:bg-slate-700'
                  }`}
                >
                  {m}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Card 2: Live Diagnostic / Connection Probe */}
        <div className="p-5 rounded-2xl bg-slate-900 border border-slate-800 flex flex-col justify-between space-y-4">
          <div className="space-y-2">
            <div className="flex items-center gap-2">
              <Terminal className="w-5 h-5 text-cyan-400" />
              <h2 className="text-sm font-bold text-white">Live Connection Probe</h2>
            </div>
            <p className="text-xs text-slate-400">
              Direct probe to Google GenAI endpoint validating network routes and project authorizations.
            </p>
          </div>

          <div className="p-4 rounded-xl bg-slate-950 border border-slate-800 flex-1 flex flex-col justify-center space-y-3">
            {testResult ? (
              <div className="space-y-2 text-xs">
                <div className="flex items-center justify-between">
                  <span className="text-slate-400">Probe Status:</span>
                  <span className="font-mono font-bold text-white">{testResult.status}</span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-slate-400">Model Tested:</span>
                  <span className="font-mono text-cyan-400">{testResult.model}</span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-slate-400">Round-trip Latency:</span>
                  <span className="font-mono text-emerald-400">{testResult.latencyMs}ms</span>
                </div>
                <div className="pt-2 border-t border-slate-800 text-[11px] text-slate-300 leading-relaxed">
                  <span className="font-semibold text-slate-400 block mb-0.5">Response Message:</span>
                  {testResult.message}
                </div>
              </div>
            ) : (
              <div className="text-center py-4 space-y-2">
                <Activity className="w-8 h-8 text-slate-600 mx-auto" />
                <p className="text-xs text-slate-400">
                  Click <strong className="text-white">"Test AI Connection"</strong> above to run live verification.
                </p>
              </div>
            )}
          </div>

          <div className="p-3 rounded-xl bg-indigo-950/40 border border-indigo-900/60 text-[11px] text-indigo-300 space-y-1">
            <div className="flex items-center gap-1.5 font-bold text-white">
              <ShieldCheck className="w-3.5 h-3.5 text-cyan-400" />
              Deterministic Failover Guarantee
            </div>
            <p className="leading-relaxed">
              If Google Cloud denies project access or reports downtime, the deterministic rule engine automatically fulfills all career explanations with zero student disruption.
            </p>
          </div>
        </div>
      </div>

      {/* Telemetry Metrics Row */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-xl bg-slate-900 border border-slate-800 space-y-1">
          <div className="flex items-center justify-between text-slate-400">
            <span className="text-xs font-semibold">Total Requests</span>
            <Activity className="w-4 h-4 text-indigo-400" />
          </div>
          <div className="text-2xl font-black text-white font-mono">
            {status?.totalRequests ?? 0}
          </div>
          <p className="text-[10px] text-slate-500">Cumulative AI experience queries</p>
        </div>

        <div className="p-4 rounded-xl bg-slate-900 border border-slate-800 space-y-1">
          <div className="flex items-center justify-between text-slate-400">
            <span className="text-xs font-semibold">Successful Calls</span>
            <CheckCircle2 className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="text-2xl font-black text-emerald-400 font-mono">
            {status?.successfulRequests ?? 0}
          </div>
          <p className="text-[10px] text-slate-500">Grounded LLM interactions</p>
        </div>

        <div className="p-4 rounded-xl bg-slate-900 border border-slate-800 space-y-1">
          <div className="flex items-center justify-between text-slate-400">
            <span className="text-xs font-semibold">Deterministic Fallbacks</span>
            <AlertTriangle className="w-4 h-4 text-amber-400" />
          </div>
          <div className="text-2xl font-black text-amber-400 font-mono">
            {status?.failureRequests ?? 0}
          </div>
          <p className="text-[10px] text-slate-500">Rule engine failover invocations</p>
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
      </div>

      {/* Registered Versioned Prompts Table */}
      <div className="p-5 rounded-2xl bg-slate-900 border border-slate-800 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Layers className="w-5 h-5 text-indigo-400" />
            <h2 className="text-sm font-bold text-white">Versioned Prompt Registry & Surface Coverage</h2>
          </div>
          <span className="text-xs font-mono text-slate-400">
            6 Authoritative Surfaces Active
          </span>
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
                <td className="py-3 px-3 text-slate-400">Deterministic Match Score, Weights & Traits</td>
                <td className="py-3 px-3 text-slate-400">No score recalculation, No hallucinated roles</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Skill Gap Diagnostics</td>
                <td className="py-3 px-3 font-mono text-indigo-300">skill-gap-explanation-v1</td>
                <td className="py-3 px-3 text-slate-400">DAG Dependency Trees & Severity Levels</td>
                <td className="py-3 px-3 text-slate-400">Missing evidence is never negative evidence</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Adaptive Roadmap Focus</td>
                <td className="py-3 px-3 font-mono text-indigo-300">roadmap-explanation-v1</td>
                <td className="py-3 px-3 text-slate-400">Topological Milestone Sequence & Capacity</td>
                <td className="py-3 px-3 text-slate-400">Cannot modify phase deadlines or ordering</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Market Intelligence Trends</td>
                <td className="py-3 px-3 font-mono text-indigo-300">market-explanation-v1</td>
                <td className="py-3 px-3 text-slate-400">O*NET 31.1 / BLS (U.S. Reference) &amp; Historical Observations</td>
                <td className="py-3 px-3 text-slate-400">No fabricated salary ranges or external links</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Learning Resource Guidance</td>
                <td className="py-3 px-3 font-mono text-indigo-300">resource-guidance-v1</td>
                <td className="py-3 px-3 text-slate-400">Verified Catalog Links & Provider Ratings</td>
                <td className="py-3 px-3 text-slate-400">Cannot invent unverified external resource URLs</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
              <tr>
                <td className="py-3 px-3 font-semibold text-white">Career Assistant Chat</td>
                <td className="py-3 px-3 font-mono text-indigo-300">career-assistant-v1</td>
                <td className="py-3 px-3 text-slate-400">Full Authenticated User Profile Snapshot</td>
                <td className="py-3 px-3 text-slate-400">Bounded history (4 turns), Prohibited guarantees filter</td>
                <td className="py-3 px-3 text-right">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-950 text-emerald-300 border border-emerald-800">ACTIVE</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      {/* Safety & Invariant Principles Reference */}
      <div className="p-5 rounded-2xl bg-slate-900 border border-slate-800 space-y-3">
        <div className="flex items-center gap-2">
          <ShieldAlert className="w-5 h-5 text-indigo-400" />
          <h2 className="text-sm font-bold text-white">SkillPilot V3 Architectural Invariants</h2>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 text-xs text-slate-300">
          <div className="p-3 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="font-bold text-indigo-300 block">1. Read-Only Intelligence Interface</span>
            <p className="text-slate-400 leading-relaxed text-[11px]">
              Gemini NEVER computes match scores, readiness indices, skill gaps, or milestone schedules. All calculations are 100% deterministic.
            </p>
          </div>
          <div className="p-3 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="font-bold text-indigo-300 block">2. Zero Hallucination Enforcement</span>
            <p className="text-slate-400 leading-relaxed text-[11px]">
              Strict schema validators strip ungrounded statements, enforce JSON schemas, and drop external unvetted URLs before reaching clients.
            </p>
          </div>
          <div className="p-3 rounded-xl bg-slate-950/60 border border-slate-800 space-y-1">
            <span className="font-bold text-indigo-300 block">3. Missing Evidence != Negative Evidence</span>
            <p className="text-slate-400 leading-relaxed text-[11px]">
              Absence of skill assessment data is explicitly presented as an opportunity for discovery rather than a negative qualification deficit.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};
