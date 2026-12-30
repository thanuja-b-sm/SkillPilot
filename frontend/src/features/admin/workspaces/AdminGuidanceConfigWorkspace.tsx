import React, { useCallback, useEffect, useState } from 'react';
import { adminGuidanceApi } from '../../guidance-v2/api';
import type { GuidanceConfigDto } from '../../guidance-v2/types';
import { apiClient } from '../../../api/client';
import { AlertCircle, CheckCircle2, Loader2, Plus, RefreshCw, Sliders } from 'lucide-react';

export const AdminGuidanceConfigWorkspace: React.FC = () => {
  const [configs, setConfigs] = useState<GuidanceConfigDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [formOpen, setFormOpen] = useState(false);

  const [configVersion, setConfigVersion] = useState('');
  const [riasecWeight, setRiasecWeight] = useState('0.550');
  const [workValuesWeight, setWorkValuesWeight] = useState('0.200');
  const [academicWeight, setAcademicWeight] = useState('0.250');
  const [riasecFloor, setRiasecFloor] = useState('20.00');
  const [elevationThreshold, setElevationThreshold] = useState('10.00');
  const [essentialMultiplier, setEssentialMultiplier] = useState('1.50');
  const [rationale, setRationale] = useState('');
  const [saving, setSaving] = useState(false);

  const loadConfigs = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await adminGuidanceApi.listConfigs();
      setConfigs(list);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load Phase 4 guidance configurations.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadConfigs();
  }, [loadConfigs]);

  const active = configs.find(c => c.isActive) ?? null;
  const weightSum = Number(riasecWeight) + Number(workValuesWeight) + Number(academicWeight);
  const weightSumValid = Math.abs(weightSum - 1.0) <= 0.001;

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!configVersion.trim() || !rationale.trim()) {
      setError('Version identifier and rationale are required.');
      return;
    }
    if (!weightSumValid) {
      setError(`Suitability weights must sum to 1.000 (currently ${weightSum.toFixed(3)}).`);
      return;
    }
    setSaving(true);
    try {
      await apiClient.post('/api/admin/guidance/configs', {
        configVersion: configVersion.trim(),
        riasecWeight: Number(riasecWeight),
        workValuesWeight: Number(workValuesWeight),
        academicWeight: Number(academicWeight),
        riasecWeightFloor: Number(riasecFloor),
        elevationWarningSpreadThreshold: Number(elevationThreshold),
        essentialSkillMultiplier: Number(essentialMultiplier),
        rationale: rationale.trim(),
      });
      setFormOpen(false);
      setConfigVersion('');
      setRationale('');
      await loadConfigs();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to publish configuration.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-6" data-testid="admin-guidance-config-workspace">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-white flex items-center gap-2">
            <Sliders className="w-5 h-5 text-indigo-400" /> Phase 4 Suitability &amp; Readiness Config
          </h2>
          <p className="text-xs text-slate-400">
            Versioned, immutable scoring parameters. Legacy V5 matching configuration remains separate.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={loadConfigs}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 border border-slate-700 text-xs font-semibold text-slate-200 cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5" /> Refresh
          </button>
          <button
            type="button"
            onClick={() => setFormOpen(v => !v)}
            data-testid="toggle-publish-config-btn"
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-semibold cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" /> Publish New Version
          </button>
        </div>
      </div>

      {error && (
        <div role="alert" className="p-3 rounded-xl bg-rose-950/60 border border-rose-800 text-rose-200 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Active Config Card */}
      {loading ? (
        <div className="py-10 flex justify-center">
          <Loader2 className="w-5 h-5 animate-spin text-indigo-400" />
        </div>
      ) : active ? (
        <div className="bg-slate-900 border border-emerald-800/60 rounded-2xl p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <p className="text-[10px] uppercase tracking-wider text-emerald-400 font-bold">Active Configuration</p>
              <h3 className="text-base font-bold text-white">{active.configVersion}</h3>
            </div>
            <span className="px-2.5 py-0.5 rounded-full bg-emerald-950 border border-emerald-700 text-emerald-300 text-[11px] font-semibold">
              {active.status}
            </span>
          </div>

          <div className="grid sm:grid-cols-3 lg:grid-cols-6 gap-3 text-xs">
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800">
              <p className="text-slate-400">RIASEC Weight</p>
              <p className="text-base font-bold text-white">{active.riasecWeight}</p>
            </div>
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800">
              <p className="text-slate-400">Work Values Weight</p>
              <p className="text-base font-bold text-white">{active.workValuesWeight}</p>
            </div>
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800">
              <p className="text-slate-400">Academic Weight</p>
              <p className="text-base font-bold text-white">{active.academicWeight}</p>
            </div>
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800">
              <p className="text-slate-400">RIASEC Floor</p>
              <p className="text-base font-bold text-white">{active.riasecWeightFloor}</p>
            </div>
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800">
              <p className="text-slate-400">Elevation Threshold</p>
              <p className="text-base font-bold text-white">{active.elevationWarningSpreadThreshold}</p>
            </div>
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800">
              <p className="text-slate-400">Essential Multiplier</p>
              <p className="text-base font-bold text-white">{active.essentialSkillMultiplier}×</p>
            </div>
          </div>

          <p className="text-[11px] text-slate-400">
            Alias Dictionary: <strong className="text-slate-200">{active.academicAliasVersion}</strong> ·
            Work-value career profiles: <strong className="text-amber-300">Optional (not yet curated / empty)</strong>
          </p>
        </div>
      ) : null}

      {/* Publish New Version Form */}
      {formOpen && (
        <form onSubmit={handlePublish} className="bg-slate-900 border border-slate-800 rounded-2xl p-5 space-y-4 text-xs">
          <h3 className="text-sm font-bold text-white">Publish Immutable Configuration Version</h3>
          <div className="grid sm:grid-cols-3 gap-3">
            <label className="space-y-1">
              <span className="text-slate-400">Config Version *</span>
              <input value={configVersion} onChange={e => setConfigVersion(e.target.value)} placeholder="phase4-v1.1" className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-400">RIASEC Weight</span>
              <input type="number" step="0.001" value={riasecWeight} onChange={e => setRiasecWeight(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-400">Work Values Weight</span>
              <input type="number" step="0.001" value={workValuesWeight} onChange={e => setWorkValuesWeight(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-400">Academic Weight</span>
              <input type="number" step="0.001" value={academicWeight} onChange={e => setAcademicWeight(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-400">RIASEC Floor</span>
              <input type="number" step="0.5" value={riasecFloor} onChange={e => setRiasecFloor(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-400">Elevation Threshold</span>
              <input type="number" step="0.5" value={elevationThreshold} onChange={e => setElevationThreshold(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-400">Essential Multiplier</span>
              <input type="number" step="0.05" value={essentialMultiplier} onChange={e => setEssentialMultiplier(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
            <label className="space-y-1 sm:col-span-2">
              <span className="text-slate-400">Rationale *</span>
              <input value={rationale} onChange={e => setRationale(e.target.value)} placeholder="Explain why this version is being published..." className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
          </div>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className={weightSumValid ? 'text-emerald-400 font-semibold' : 'text-rose-400 font-semibold'}>
              Weight Sum: {weightSum.toFixed(3)} {weightSumValid ? '✓' : '(must equal 1.000)'}
            </span>
            <button
              type="submit"
              disabled={saving || !weightSumValid}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-500 disabled:bg-slate-700 text-white font-semibold cursor-pointer"
            >
              <CheckCircle2 className="w-3.5 h-3.5" /> Publish Version
            </button>
          </div>
        </form>
      )}

      {/* Version History */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 space-y-3">
        <h3 className="text-xs font-bold text-slate-300 uppercase tracking-wider">Configuration Version History ({configs.length})</h3>
        <div className="divide-y divide-slate-800 text-xs">
          {configs.map(c => (
            <div key={c.id} className="py-2.5 flex flex-wrap items-center justify-between gap-2">
              <div>
                <p className="font-bold text-white">{c.configVersion}</p>
                <p className="text-slate-400 text-[11px]">
                  R:{c.riasecWeight} / WV:{c.workValuesWeight} / A:{c.academicWeight} · Floor:{c.riasecWeightFloor} · Elev:{c.elevationWarningSpreadThreshold} · Ess:{c.essentialSkillMultiplier}×
                </p>
              </div>
              <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold border ${
                c.status === 'ACTIVE'
                  ? 'bg-emerald-950 text-emerald-300 border-emerald-800'
                  : 'bg-slate-800 text-slate-400 border-slate-700'
              }`}>
                {c.status}
              </span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
