import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { adminGuidanceApi } from '../../guidance-v2/api';
import type { GuidanceConfigDto, GuidanceRuntimeSummaryDto } from '../../guidance-v2/types';
import { AlertCircle, CheckCircle2, Compass, Info, Loader2, Plus, RefreshCw, Sliders } from 'lucide-react';

interface FieldValidationResult {
  errors: string[];
  weightSum: number;
  weightSumValid: boolean;
  isValid: boolean;
}

function validateConfigDraft(draft: {
  configVersion: string;
  riasecWeight: string;
  workValuesWeight: string;
  academicWeight: string;
  riasecFloor: string;
  elevationThreshold: string;
  essentialMultiplier: string;
  rationale: string;
}): FieldValidationResult {
  const errors: string[] = [];
  const rw = Number(draft.riasecWeight);
  const wvw = Number(draft.workValuesWeight);
  const aw = Number(draft.academicWeight);
  const floor = Number(draft.riasecFloor);
  const elev = Number(draft.elevationThreshold);
  const mult = Number(draft.essentialMultiplier);

  if (!draft.configVersion.trim()) errors.push('Config version is required.');
  if (!draft.rationale.trim()) errors.push('Rationale is required.');

  if (!Number.isFinite(rw) || rw < 0 || rw > 1) errors.push('RIASEC weight must be between 0.000 and 1.000.');
  if (!Number.isFinite(wvw) || wvw < 0 || wvw > 1) errors.push('Work values weight must be between 0.000 and 1.000.');
  if (!Number.isFinite(aw) || aw < 0 || aw > 1) errors.push('Academic weight must be between 0.000 and 1.000.');

  const weightSum = (Number.isFinite(rw) ? rw : 0) + (Number.isFinite(wvw) ? wvw : 0) + (Number.isFinite(aw) ? aw : 0);
  const weightSumValid = Math.abs(weightSum - 1.0) <= 0.0001;
  if (!weightSumValid) {
    errors.push(`Suitability weights must sum strictly to 1.000 (currently ${weightSum.toFixed(3)}).`);
  }

  if (!Number.isFinite(floor) || floor < 0 || floor > 100) errors.push('RIASEC salience floor must be between 0 and 100.');
  if (!Number.isFinite(elev) || elev < 0 || elev > 100) errors.push('Elevation warning threshold must be between 0 and 100.');
  if (!Number.isFinite(mult) || mult < 1 || mult > 5) errors.push('Essential skill multiplier must be between 1.00 and 5.00.');

  return { errors, weightSum, weightSumValid, isValid: errors.length === 0 };
}

export const AdminGuidanceConfigWorkspace: React.FC = () => {
  const [configs, setConfigs] = useState<GuidanceConfigDto[]>([]);
  const [summary, setSummary] = useState<GuidanceRuntimeSummaryDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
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

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [list, runtimeSummary] = await Promise.all([
        adminGuidanceApi.listConfigs(),
        adminGuidanceApi.getSummary(),
      ]);
      setConfigs(list);
      setSummary(runtimeSummary);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load Guidance Configuration.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const active = useMemo(() => configs.find(c => c.isActive) ?? null, [configs]);

  const seedDraftFromActive = useCallback(() => {
    if (!active) return;
    setRiasecWeight(Number(active.riasecWeight).toFixed(3));
    setWorkValuesWeight(Number(active.workValuesWeight).toFixed(3));
    setAcademicWeight(Number(active.academicWeight).toFixed(3));
    setRiasecFloor(Number(active.riasecWeightFloor).toFixed(2));
    setElevationThreshold(Number(active.elevationWarningSpreadThreshold).toFixed(2));
    setEssentialMultiplier(Number(active.essentialSkillMultiplier).toFixed(2));
  }, [active]);

  const handleToggleForm = () => {
    setSuccessMessage(null);
    setError(null);
    if (!formOpen) {
      seedDraftFromActive();
      setConfigVersion('');
      setRationale('');
    }
    setFormOpen(v => !v);
  };

  const validation = useMemo(
    () =>
      validateConfigDraft({
        configVersion,
        riasecWeight,
        workValuesWeight,
        academicWeight,
        riasecFloor,
        elevationThreshold,
        essentialMultiplier,
        rationale,
      }),
    [configVersion, riasecWeight, workValuesWeight, academicWeight, riasecFloor, elevationThreshold, essentialMultiplier, rationale]
  );

  const isDirty = useMemo(() => {
    if (!active) return Boolean(configVersion || rationale);
    return (
      configVersion.trim().length > 0 ||
      rationale.trim().length > 0 ||
      Math.abs(Number(riasecWeight) - Number(active.riasecWeight)) > 0.0001 ||
      Math.abs(Number(workValuesWeight) - Number(active.workValuesWeight)) > 0.0001 ||
      Math.abs(Number(academicWeight) - Number(active.academicWeight)) > 0.0001 ||
      Math.abs(Number(riasecFloor) - Number(active.riasecWeightFloor)) > 0.001 ||
      Math.abs(Number(elevationThreshold) - Number(active.elevationWarningSpreadThreshold)) > 0.001 ||
      Math.abs(Number(essentialMultiplier) - Number(active.essentialSkillMultiplier)) > 0.001
    );
  }, [active, configVersion, rationale, riasecWeight, workValuesWeight, academicWeight, riasecFloor, elevationThreshold, essentialMultiplier]);

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSuccessMessage(null);
    if (!validation.isValid) {
      setError(validation.errors[0]);
      return;
    }
    setSaving(true);
    try {
      const created = await adminGuidanceApi.publishConfig({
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
      setSuccessMessage(`Published and activated ${created.configVersion}. Previous active version was superseded; existing evaluation snapshots remain unchanged.`);
      await loadData();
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
            <Sliders className="w-5 h-5 text-indigo-400" /> Guidance Configuration
          </h2>
          <p className="text-xs text-slate-400">
            Immutable versioned parameters consumed directly by Phase 4 Suitability &amp; Readiness engines, plus active Roadmap v7.0 backend defaults.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={loadData}
            disabled={loading}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 border border-slate-700 text-xs font-semibold text-slate-200 cursor-pointer disabled:opacity-60"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
          <button
            type="button"
            onClick={handleToggleForm}
            data-testid="toggle-publish-config-btn"
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-semibold cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" /> {formOpen ? 'Close Draft' : 'Publish New Version'}
          </button>
        </div>
      </div>

      {error && (
        <div role="alert" className="p-3 rounded-xl bg-rose-950/60 border border-rose-800 text-rose-200 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {successMessage && (
        <div role="status" className="p-3 rounded-xl bg-emerald-950/60 border border-emerald-800 text-emerald-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{successMessage}</span>
        </div>
      )}

      {/* Active Phase 4 Config Card */}
      {loading ? (
        <div className="py-10 flex justify-center">
          <Loader2 className="w-5 h-5 animate-spin text-indigo-400" />
        </div>
      ) : active ? (
        <div className="bg-slate-900 border border-emerald-800/60 rounded-2xl p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <p className="text-[10px] uppercase tracking-wider text-emerald-400 font-bold">Active Configuration (Persisted)</p>
              <h3 className="text-base font-bold text-white">{active.configVersion}</h3>
              <p className="text-[11px] text-slate-400 mt-0.5">
                Methods: <strong className="text-slate-200">{active.suitabilityVersion}</strong> · <strong className="text-slate-200">{active.readinessVersion}</strong> · Alias Dictionary: <strong className="text-slate-200">{active.academicAliasVersion}</strong>
              </p>
            </div>
            <span className="px-2.5 py-0.5 rounded-full bg-emerald-950 border border-emerald-700 text-emerald-300 text-[11px] font-semibold">
              {active.status}
            </span>
          </div>

          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3 text-xs">
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <div className="flex items-center justify-between">
                <p className="text-slate-400 font-medium">RIASEC Weight</p>
                <span className="text-[10px] font-mono text-indigo-300">Suitability</span>
              </div>
              <p className="text-base font-bold text-white font-mono">{Number(active.riasecWeight).toFixed(3)}</p>
              <p className="text-[11px] text-slate-500">Weight for interest alignment in dynamic renormalization (CareerSuitabilityEngine).</p>
            </div>

            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <div className="flex items-center justify-between">
                <p className="text-slate-400 font-medium">Work Values Weight</p>
                <span className="text-[10px] font-mono text-indigo-300">Suitability</span>
              </div>
              <p className="text-base font-bold text-white font-mono">{Number(active.workValuesWeight).toFixed(3)}</p>
              <p className="text-[11px] text-slate-500">
                {summary && summary.approvedWorkValueRowCount === 0
                  ? 'Inactive right now: 0 approved career work-value profiles exist in DB.'
                  : `Applied across ${summary?.approvedWorkValueRowCount ?? 0} approved work-value profile rows.`}
              </p>
            </div>

            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <div className="flex items-center justify-between">
                <p className="text-slate-400 font-medium">Academic Weight</p>
                <span className="text-[10px] font-mono text-indigo-300">Suitability</span>
              </div>
              <p className="text-base font-bold text-white font-mono">{Number(active.academicWeight).toFixed(3)}</p>
              <p className="text-[11px] text-slate-500">Weight for major field-of-study match (AcademicAliasDictionary).</p>
            </div>

            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <div className="flex items-center justify-between">
                <p className="text-slate-400 font-medium">RIASEC Salience Floor</p>
                <span className="text-[10px] font-mono text-indigo-300">Suitability</span>
              </div>
              <p className="text-base font-bold text-white font-mono">{Number(active.riasecWeightFloor).toFixed(2)}</p>
              <p className="text-[11px] text-slate-500">Minimum per-dimension weight floor (max(floor, careerScore)) during RIASEC comparison.</p>
            </div>

            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <div className="flex items-center justify-between">
                <p className="text-slate-400 font-medium">Elevation Warning Threshold</p>
                <span className="text-[10px] font-mono text-indigo-300">Suitability</span>
              </div>
              <p className="text-base font-bold text-white font-mono">{Number(active.elevationWarningSpreadThreshold).toFixed(2)}</p>
              <p className="text-[11px] text-slate-500">Flags flat student interest profiles when max - min spread is strictly below threshold.</p>
            </div>

            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <div className="flex items-center justify-between">
                <p className="text-slate-400 font-medium">Essential Skill Multiplier</p>
                <span className="text-[10px] font-mono text-cyan-300">Readiness</span>
              </div>
              <p className="text-base font-bold text-white font-mono">{Number(active.essentialSkillMultiplier).toFixed(2)}×</p>
              <p className="text-[11px] text-slate-500">Weights essential career skill requirements in CareerReadinessEngine scoring and gap urgency.</p>
            </div>
          </div>

          {summary && (
            <div className="pt-2 border-t border-slate-800 flex flex-wrap gap-x-6 gap-y-2 text-[11px] text-slate-400">
              <span>
                Active careers: <strong className="text-slate-200 font-mono">{summary.activeCareerCount}</strong>
              </span>
              <span>
                Approved RIASEC profiles: <strong className="text-slate-200 font-mono">{summary.approvedRiasecCareerCount}/{summary.activeCareerCount}</strong>
              </span>
              <span>
                Approved work-value rows:{' '}
                <strong className={summary.approvedWorkValueRowCount > 0 ? 'text-emerald-300 font-mono' : 'text-amber-300 font-mono'}>
                  {summary.approvedWorkValueRowCount} ({summary.totalWorkValueRowCount} total)
                </strong>
              </span>
            </div>
          )}
        </div>
      ) : (
        <div role="alert" className="p-4 rounded-2xl bg-amber-950/50 border border-amber-800 text-amber-200 text-xs">
          No active Phase 4 scoring configuration was returned by the backend. Publish a new version to enable deterministic evaluations.
        </div>
      )}

      {/* Roadmap v7.0 Global Defaults (Read-Only) */}
      {summary && (
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 space-y-3" data-testid="roadmap-global-config-card">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 className="text-sm font-bold text-white flex items-center gap-2">
                <Compass className="w-4 h-4 text-cyan-400" /> Adaptive Roadmap v7.0 — Global Defaults
              </h3>
              <p className="text-[11px] text-slate-400">
                Read-only backend configuration from <code className="text-slate-300">skillpilot.roadmap</code> (RoadmapProperties). Change via application configuration and restart.
              </p>
            </div>
            <span className="px-2 py-0.5 rounded-full bg-slate-800 border border-slate-700 text-slate-300 text-[10px] font-semibold">
              READ-ONLY
            </span>
          </div>

          <div className="grid sm:grid-cols-2 gap-3 text-xs">
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <p className="text-slate-400 font-medium">Default Capacity Buffer Ratio</p>
              <p className="text-base font-bold text-white font-mono">
                {Number(summary.roadmapCapacityBufferRatio).toFixed(2)}{' '}
                <span className="text-xs font-normal text-slate-400">
                  ({Math.round((1 - Number(summary.roadmapCapacityBufferRatio)) * 100)}% buffer reserved)
                </span>
              </p>
              <p className="text-[11px] text-slate-500">
                Allowed range: {Number(summary.roadmapMinCapacityBufferRatio).toFixed(2)}–{Number(summary.roadmapMaxCapacityBufferRatio).toFixed(2)}. Consumed by <code className="text-slate-400">RoadmapService</code> when a student does not supply a per-roadmap override.
              </p>
            </div>
            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <p className="text-slate-400 font-medium flex items-center gap-1.5">
                <Info className="w-3.5 h-3.5 text-slate-400" /> Student-Specific Parameters (Not Global)
              </p>
              <p className="text-[11px] text-slate-400 leading-relaxed">
                Duration (<strong className="text-slate-200">months</strong>), weekly commitment (<strong className="text-slate-200">hours/week</strong>), desired proficiency level (<strong className="text-slate-200">BEGINNER–VERY_ADVANCED</strong>), and personal instructions are chosen per student during roadmap generation and are intentionally excluded from global admin settings.
              </p>
            </div>
          </div>
        </div>
      )}

      {/* Publish New Version Form */}
      {formOpen && (
        <form onSubmit={handlePublish} className="bg-slate-900 border border-indigo-800/60 rounded-2xl p-5 space-y-4 text-xs">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 className="text-sm font-bold text-white">Publish Immutable Configuration Version</h3>
              <p className="text-[11px] text-slate-400 mt-0.5">
                Publishing atomically supersedes <strong className="text-slate-200">{active?.configVersion ?? 'the active version'}</strong> and applies to new evaluations only. Existing student evaluation snapshots remain immutable.
              </p>
            </div>
            <span
              className={`px-2 py-0.5 rounded-full text-[10px] font-semibold border ${
                isDirty
                  ? 'bg-amber-950 text-amber-300 border-amber-800'
                  : 'bg-slate-800 text-slate-400 border-slate-700'
              }`}
            >
              {isDirty ? 'UNSAVED CHANGES' : 'MATCHES ACTIVE'}
            </span>
          </div>

          <div className="grid sm:grid-cols-3 gap-3">
            <label className="space-y-1">
              <span className="text-slate-300 font-medium">Config Version *</span>
              <input value={configVersion} onChange={e => setConfigVersion(e.target.value)} placeholder="phase4-v1.1" className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-300 font-medium">RIASEC Weight (0–1)</span>
              <input type="number" step="0.001" min="0" max="1" value={riasecWeight} onChange={e => setRiasecWeight(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white font-mono" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-300 font-medium">Work Values Weight (0–1)</span>
              <input type="number" step="0.001" min="0" max="1" value={workValuesWeight} onChange={e => setWorkValuesWeight(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white font-mono" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-300 font-medium">Academic Weight (0–1)</span>
              <input type="number" step="0.001" min="0" max="1" value={academicWeight} onChange={e => setAcademicWeight(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white font-mono" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-300 font-medium">RIASEC Floor (0–100)</span>
              <input type="number" step="0.5" min="0" max="100" value={riasecFloor} onChange={e => setRiasecFloor(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white font-mono" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-300 font-medium">Elevation Threshold (0–100)</span>
              <input type="number" step="0.5" min="0" max="100" value={elevationThreshold} onChange={e => setElevationThreshold(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white font-mono" />
            </label>
            <label className="space-y-1">
              <span className="text-slate-300 font-medium">Essential Multiplier (1–5)</span>
              <input type="number" step="0.05" min="1" max="5" value={essentialMultiplier} onChange={e => setEssentialMultiplier(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white font-mono" />
            </label>
            <label className="space-y-1 sm:col-span-2">
              <span className="text-slate-300 font-medium">Rationale *</span>
              <input value={rationale} onChange={e => setRationale(e.target.value)} placeholder="Explain why this version is being published..." className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-white" />
            </label>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-slate-800">
            <div className="space-y-0.5">
              <span className={validation.weightSumValid ? 'text-emerald-400 font-semibold' : 'text-rose-400 font-semibold'}>
                Weight Sum: {validation.weightSum.toFixed(3)} {validation.weightSumValid ? '✓' : '(must equal 1.000)'}
              </span>
              {!validation.isValid && (
                <p className="text-[11px] text-rose-300">{validation.errors.join(' ')}</p>
              )}
            </div>
            <button
              type="submit"
              disabled={saving || !validation.isValid}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-500 disabled:bg-slate-700 disabled:text-slate-400 text-white font-semibold cursor-pointer"
            >
              {saving ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <CheckCircle2 className="w-3.5 h-3.5" />}
              Publish &amp; Activate Version
            </button>
          </div>
        </form>
      )}

      {/* Version History */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 space-y-3">
        <h3 className="text-xs font-bold text-slate-300 uppercase tracking-wider">Configuration Version History ({configs.length})</h3>
        <div className="divide-y divide-slate-800 text-xs">
          {configs.map(c => (
            <div key={c.id} className="py-3 flex flex-wrap items-start justify-between gap-2">
              <div className="space-y-0.5">
                <p className="font-bold text-white">{c.configVersion}</p>
                <p className="text-slate-400 text-[11px] font-mono">
                  R:{Number(c.riasecWeight).toFixed(3)} / WV:{Number(c.workValuesWeight).toFixed(3)} / A:{Number(c.academicWeight).toFixed(3)} · Floor:{Number(c.riasecWeightFloor).toFixed(2)} · Elev:{Number(c.elevationWarningSpreadThreshold).toFixed(2)} · Ess:{Number(c.essentialSkillMultiplier).toFixed(2)}×
                </p>
                {c.rationale && <p className="text-[11px] text-slate-500">{c.rationale}</p>}
              </div>
              <div className="text-right space-y-1">
                <span className={`inline-block px-2 py-0.5 rounded-full text-[10px] font-semibold border ${
                  c.status === 'ACTIVE'
                    ? 'bg-emerald-950 text-emerald-300 border-emerald-800'
                    : 'bg-slate-800 text-slate-400 border-slate-700'
                }`}>
                  {c.status}
                </span>
                {c.publishedAt && (
                  <p className="text-[10px] text-slate-500 font-mono">
                    {new Date(c.publishedAt).toLocaleString()}
                  </p>
                )}
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
