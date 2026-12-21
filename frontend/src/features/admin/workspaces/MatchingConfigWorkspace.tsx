import React, { useState, useEffect } from 'react';
import { 
  Sliders, 
  History, 
  CheckCircle2, 
  AlertTriangle, 
  Send, 
  Info, 
  Scale, 
  Check, 
  ShieldCheck, 
  ArrowRight
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { MatchingConfigPublishPayload } from '../types/admin.types';
import { useApp } from '../../../context/AppContext';

interface MatchingConfigWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const MatchingConfigWorkspace: React.FC<MatchingConfigWorkspaceProps> = ({ adminCenter }) => {
  const { 
    activeConfig, 
    configHistory, 
    isLoadingConfig, 
    publishConfig 
  } = adminCenter;

  const { showToast } = useApp();

  // Form State
  const [version, setVersion] = useState('config-v5.1');
  const [changeDescription, setChangeDescription] = useState('');
  const [skillWeight, setSkillWeight] = useState(0.35);
  const [interestWeight, setInterestWeight] = useState(0.20);
  const [orientationWeight, setOrientationWeight] = useState(0.15);
  const [experienceWeight, setExperienceWeight] = useState(0.15);
  const [educationWeight, setEducationWeight] = useState(0.15);

  const [strongThreshold, setStrongThreshold] = useState(80);
  const [goodThreshold, setGoodThreshold] = useState(65);
  const [possibleThreshold, setPossibleThreshold] = useState(50);

  const [isSubmitting, setIsSubmitting] = useState(false);

  // Sync form defaults with active config when loaded
  useEffect(() => {
    if (activeConfig) {
      setSkillWeight(activeConfig.skillWeight);
      setInterestWeight(activeConfig.interestWeight);
      setOrientationWeight(activeConfig.orientationWeight);
      setExperienceWeight(activeConfig.experienceWeight ?? activeConfig.demandWeight ?? 0.15);
      setEducationWeight(activeConfig.educationWeight);
      setStrongThreshold(activeConfig.thresholdStrongFit ?? activeConfig.strongThreshold ?? 80);
      setGoodThreshold(activeConfig.thresholdGoodFit ?? activeConfig.goodThreshold ?? 65);
      setPossibleThreshold(activeConfig.thresholdPossibleFit ?? activeConfig.possibleThreshold ?? 50);
    }
  }, [activeConfig]);

  const weightSum = parseFloat((skillWeight + interestWeight + orientationWeight + experienceWeight + educationWeight).toFixed(3));
  const isSumValid = Math.abs(weightSum - 1.0) < 0.001;

  const areThresholdsValid = 
    possibleThreshold >= 0 &&
    possibleThreshold < goodThreshold &&
    goodThreshold < strongThreshold &&
    strongThreshold <= 100;

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!isSumValid) {
      showToast(`Weights must sum to exactly 1.00 (Current sum: ${weightSum})`, 'error');
      return;
    }
    if (!areThresholdsValid) {
      showToast('Thresholds must satisfy: 0 <= Possible < Good < Strong <= 100', 'error');
      return;
    }
    if (!version.trim()) {
      showToast('Version identifier is required.', 'error');
      return;
    }

    setIsSubmitting(true);
    try {
      const payload: MatchingConfigPublishPayload = {
        version: version.trim(),
        changeDescription: changeDescription.trim() || 'Updated matching weights and thresholds',
        skillWeight,
        interestWeight,
        orientationWeight,
        experienceWeight,
        educationWeight,
        thresholdStrongFit: strongThreshold,
        thresholdGoodFit: goodThreshold,
        thresholdPossibleFit: possibleThreshold,
        minEvidenceThreshold: 1
      };

      await publishConfig(payload);
      setChangeDescription('');
    } catch {
      // toast in hook
    } finally {
      setIsSubmitting(false);
    }
  };

  const setPresetDefault = () => {
    setSkillWeight(0.35);
    setInterestWeight(0.20);
    setOrientationWeight(0.15);
    setExperienceWeight(0.15);
    setEducationWeight(0.15);
    setStrongThreshold(80);
    setGoodThreshold(65);
    setPossibleThreshold(50);
  };

  return (
    <div className="space-y-6">
      {/* Header Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-white flex items-center gap-2">
              <Sliders className="w-5 h-5 text-indigo-400" />
              Matching Intelligence Configuration Governance
            </h2>
            <span className="px-2 py-0.5 text-xs font-mono font-semibold rounded bg-indigo-950 text-indigo-300 border border-indigo-800">
              Active: {activeConfig?.version || 'config-v5.0'}
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Configure authoritative multi-dimensional recommendation scoring weights. Publishing supersedes the active version while immutably preserving history.
          </p>
        </div>

        <button
          onClick={setPresetDefault}
          className="px-3 py-1.5 text-xs font-medium text-slate-300 bg-slate-800 hover:bg-slate-700 rounded-lg border border-slate-700 transition shrink-0"
        >
          Reset to Baseline (35/20/15/15/15)
        </button>
      </div>

      {/* Main Grid: Publish Form on Left, Active & History on Right */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Form Column */}
        <div className="lg:col-span-7 bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-sm space-y-5">
          <div className="flex items-center justify-between pb-3 border-b border-slate-800">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Scale className="w-4 h-4 text-indigo-400" />
              Publish New Configuration Version
            </h3>

            {/* Sum indicator badge */}
            <div className={`px-2.5 py-1 rounded-md text-xs font-mono font-bold flex items-center gap-1.5 border ${
              isSumValid 
                ? 'bg-emerald-950/60 text-emerald-300 border-emerald-800' 
                : 'bg-rose-950/60 text-rose-300 border-rose-800'
            }`}>
              {isSumValid ? <Check className="w-3.5 h-3.5" /> : <AlertTriangle className="w-3.5 h-3.5" />}
              Weights Sum: {weightSum.toFixed(2)} / 1.00
            </div>
          </div>

          <form onSubmit={handlePublish} className="space-y-4 text-xs">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="block text-slate-400 mb-1">New Version Tag *</label>
                <input
                  type="text"
                  placeholder="e.g. config-v5.1"
                  value={version}
                  onChange={e => setVersion(e.target.value)}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200 font-mono"
                  required
                />
              </div>
              <div>
                <label className="block text-slate-400 mb-1">Change Rationale / Description</label>
                <input
                  type="text"
                  placeholder="e.g. Rebalance orientation vs demand factor"
                  value={changeDescription}
                  onChange={e => setChangeDescription(e.target.value)}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                />
              </div>
            </div>

            {/* Weights Sliders Strip */}
            <div className="space-y-3 pt-2">
              <div className="font-semibold text-slate-200 uppercase tracking-wider text-[11px]">
                Recommendation Dimension Weights (Sum = 1.00)
              </div>

              {/* Skill Match */}
              <div className="bg-slate-950/50 p-3 rounded-lg border border-slate-800 space-y-1.5">
                <div className="flex justify-between items-center">
                  <span className="text-slate-300 font-medium">Skill Gap Alignment Weight</span>
                  <span className="font-mono font-bold text-indigo-400 text-sm">{(skillWeight * 100).toFixed(0)}% ({skillWeight.toFixed(2)})</span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.01"
                  value={skillWeight}
                  onChange={e => setSkillWeight(parseFloat(e.target.value))}
                  className="w-full accent-indigo-500 cursor-pointer"
                />
              </div>

              {/* Assessment Interest */}
              <div className="bg-slate-950/50 p-3 rounded-lg border border-slate-800 space-y-1.5">
                <div className="flex justify-between items-center">
                  <span className="text-slate-300 font-medium">Assessment Interest Weight</span>
                  <span className="font-mono font-bold text-amber-400 text-sm">{(interestWeight * 100).toFixed(0)}% ({interestWeight.toFixed(2)})</span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.01"
                  value={interestWeight}
                  onChange={e => setInterestWeight(parseFloat(e.target.value))}
                  className="w-full accent-amber-500 cursor-pointer"
                />
              </div>

              {/* Work-Style Orientation */}
              <div className="bg-slate-950/50 p-3 rounded-lg border border-slate-800 space-y-1.5">
                <div className="flex justify-between items-center">
                  <span className="text-slate-300 font-medium">Work-Style Orientation (7D) Weight</span>
                  <span className="font-mono font-bold text-cyan-400 text-sm">{(orientationWeight * 100).toFixed(0)}% ({orientationWeight.toFixed(2)})</span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.01"
                  value={orientationWeight}
                  onChange={e => setOrientationWeight(parseFloat(e.target.value))}
                  className="w-full accent-cyan-500 cursor-pointer"
                />
              </div>

              {/* Experience / Readiness */}
              <div className="bg-slate-950/50 p-3 rounded-lg border border-slate-800 space-y-1.5">
                <div className="flex justify-between items-center">
                  <span className="text-slate-300 font-medium">Experience & Readiness Weight</span>
                  <span className="font-mono font-bold text-emerald-400 text-sm">{(experienceWeight * 100).toFixed(0)}% ({experienceWeight.toFixed(2)})</span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.01"
                  value={experienceWeight}
                  onChange={e => setExperienceWeight(parseFloat(e.target.value))}
                  className="w-full accent-emerald-500 cursor-pointer"
                />
              </div>

              {/* Education Background */}
              <div className="bg-slate-950/50 p-3 rounded-lg border border-slate-800 space-y-1.5">
                <div className="flex justify-between items-center">
                  <span className="text-slate-300 font-medium">Education Background Weight</span>
                  <span className="font-mono font-bold text-purple-400 text-sm">{(educationWeight * 100).toFixed(0)}% ({educationWeight.toFixed(2)})</span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.01"
                  value={educationWeight}
                  onChange={e => setEducationWeight(parseFloat(e.target.value))}
                  className="w-full accent-purple-500 cursor-pointer"
                />
              </div>
            </div>

            {/* Thresholds Strip */}
            <div className="space-y-3 pt-3 border-t border-slate-800">
              <div className="font-semibold text-slate-200 uppercase tracking-wider text-[11px]">
                Confidence Classification Thresholds (%)
              </div>

              <div className="grid grid-cols-3 gap-3">
                <div className="bg-slate-950/50 p-2.5 rounded-lg border border-slate-800">
                  <label className="block text-slate-400 text-[11px] mb-1">Strong Match &ge;</label>
                  <input
                    type="number"
                    min="51"
                    max="100"
                    value={strongThreshold}
                    onChange={e => setStrongThreshold(Number(e.target.value))}
                    className="w-full px-2 py-1 bg-slate-900 border border-slate-800 rounded text-slate-200 font-mono font-bold text-sm"
                  />
                </div>

                <div className="bg-slate-950/50 p-2.5 rounded-lg border border-slate-800">
                  <label className="block text-slate-400 text-[11px] mb-1">Good Match &ge;</label>
                  <input
                    type="number"
                    min="1"
                    max="99"
                    value={goodThreshold}
                    onChange={e => setGoodThreshold(Number(e.target.value))}
                    className="w-full px-2 py-1 bg-slate-900 border border-slate-800 rounded text-slate-200 font-mono font-bold text-sm"
                  />
                </div>

                <div className="bg-slate-950/50 p-2.5 rounded-lg border border-slate-800">
                  <label className="block text-slate-400 text-[11px] mb-1">Possible Match &ge;</label>
                  <input
                    type="number"
                    min="0"
                    max="98"
                    value={possibleThreshold}
                    onChange={e => setPossibleThreshold(Number(e.target.value))}
                    className="w-full px-2 py-1 bg-slate-900 border border-slate-800 rounded text-slate-200 font-mono font-bold text-sm"
                  />
                </div>
              </div>

              {!areThresholdsValid && (
                <div className="text-[11px] text-rose-400 flex items-center gap-1.5 mt-1">
                  <AlertTriangle className="w-3.5 h-3.5" />
                  Threshold ordering invalid: Ensure 0 &le; Possible &lt; Good &lt; Strong &le; 100.
                </div>
              )}
            </div>

            {/* Submit Action */}
            <div className="pt-3 border-t border-slate-800 flex justify-end">
              <button
                type="submit"
                disabled={isSubmitting || !isSumValid || !areThresholdsValid}
                className="px-5 py-2.5 bg-indigo-600 hover:bg-indigo-500 disabled:opacity-40 text-white rounded-lg text-xs font-semibold flex items-center gap-2 shadow-sm transition"
              >
                <Send className="w-3.5 h-3.5" />
                Publish & Activate Version
              </button>
            </div>
          </form>
        </div>

        {/* Right Column: Active Config & Version History */}
        <div className="lg:col-span-5 space-y-6">
          {/* Active Version Snapshot Card */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-sm space-y-3">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-bold text-white flex items-center gap-2">
                <ShieldCheck className="w-4 h-4 text-emerald-400" />
                Active Production Configuration
              </h3>
              <span className="px-2 py-0.5 rounded text-xs font-mono font-semibold bg-emerald-950 text-emerald-300 border border-emerald-800">
                ACTIVE
              </span>
            </div>

            <div className="bg-slate-950/50 p-3 rounded-lg border border-slate-800 text-xs space-y-2">
              <div className="flex justify-between">
                <span className="text-slate-400">Version:</span>
                <span className="font-mono font-bold text-white">{activeConfig?.version}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">Published By:</span>
                <span className="text-slate-300">{activeConfig?.createdBy || 'System Seed'}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">Effective Since:</span>
                <span className="font-mono text-slate-300">
                  {activeConfig?.createdAt ? new Date(activeConfig.createdAt).toLocaleString() : 'System Genesis'}
                </span>
              </div>
              {activeConfig?.changeDescription && (
                <div className="pt-2 border-t border-slate-800 text-slate-400 italic">
                  &ldquo;{activeConfig.changeDescription}&rdquo;
                </div>
              )}
            </div>

            <div className="text-[11px] text-slate-500">
              Future recommendations will compute deterministic scores according to this configuration. Past recommendation runs retain their frozen immutable weights.
            </div>
          </div>

          {/* Configuration History Table */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-sm space-y-3">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <History className="w-4 h-4 text-cyan-400" />
              Version Audit History ({configHistory.length})
            </h3>

            <div className="space-y-2 max-h-72 overflow-y-auto">
              {configHistory.map(hist => {
                const isActive = hist.status === 'ACTIVE' || hist.isActive;
                return (
                  <div key={hist.id} className="p-3 bg-slate-950/40 border border-slate-800 rounded-lg text-xs space-y-1.5">
                    <div className="flex items-center justify-between">
                      <span className="font-mono font-bold text-indigo-300">{hist.version}</span>
                      <span className={`px-1.5 py-0.2 rounded text-[10px] font-semibold ${
                        isActive ? 'bg-emerald-950 text-emerald-300' : 'bg-slate-800 text-slate-400'
                      }`}>
                        {isActive ? 'ACTIVE' : 'SUPERSEDED'}
                      </span>
                    </div>

                    <p className="text-slate-400 line-clamp-1 text-[11px]">
                      {hist.changeDescription || hist.algorithmVersion || 'Published matching configuration'}
                    </p>

                    <div className="text-[10px] text-slate-500 flex justify-between font-mono pt-1 border-t border-slate-800/60">
                      <span>Weights: {hist.skillWeight}/{hist.interestWeight}/{hist.orientationWeight}/{hist.experienceWeight}/{hist.educationWeight}</span>
                      <span>{new Date(hist.createdAt).toLocaleDateString()}</span>
                    </div>
                  </div>
                );
              })}

              {configHistory.length === 0 && (
                <div className="py-6 text-center text-slate-500 text-xs">
                  No historical versions archived.
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
