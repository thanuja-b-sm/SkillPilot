import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useApp } from '../../context/AppContext';
import { skillsApi } from '../../api/skills.api';
import { gapApi } from '../../api/gap.api';
import { evidenceV2Api } from './api';
import type { EvidenceDto, SkillEvidenceSource } from './types';
import type { TargetGapAnalysisDto } from '../guidance-v2/types';
import {
  EVIDENCE_SOURCE_META,
  formatProficiency,
  PROFICIENCY_RUBRIC,
  validateArtifactUrl,
  VERIFICATION_STATUS_META,
} from './helpers';
import {
  AlertCircle,
  Archive,
  ArrowRight,
  CheckCircle2,
  ClipboardCheck,
  ExternalLink,
  Loader2,
  Minus,
  Pencil,
  Plus,
  ShieldCheck,
  Target,
  X,
} from 'lucide-react';

interface SkillOption {
  id: string;
  name: string;
}

const SOURCE_OPTIONS: SkillEvidenceSource[] = [
  'SELF_REPORT',
  'COURSEWORK',
  'PRACTICAL_ASSESSMENT',
  'PROJECT',
  'EMPLOYMENT',
  'CERTIFICATION',
];

const SIMPLE_LEVEL_LABELS: Record<number, string> = {
  0: 'No experience yet',
  1: 'Just getting started',
  2: 'Basic tasks with help',
  3: 'Comfortable working independently',
  4: 'Strong practical experience',
  5: 'Expert / can guide others',
};

export const SkillEvidencePage: React.FC = () => {
  const { userRole, navigateTo, showToast } = useApp();

  const [items, setItems] = useState<EvidenceDto[]>([]);
  const [skills, setSkills] = useState<SkillOption[]>([]);
  const [targetGap, setTargetGap] = useState<TargetGapAnalysisDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<EvidenceDto | null>(null);
  const [skillId, setSkillId] = useState('');
  const [proficiency, setProficiency] = useState<string>('2'); // '' = unassessed, '0'..'5'
  const [source, setSource] = useState<SkillEvidenceSource>('SELF_REPORT');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [artifactUrl, setArtifactUrl] = useState('');
  const [issuer, setIssuer] = useState('');
  const [evidenceDate, setEvidenceDate] = useState('');
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [justSaved, setJustSaved] = useState(false);

  const loadData = useCallback(async () => {
    if (userRole === 'guest') {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [evPage, skillList, gapData] = await Promise.all([
        evidenceV2Api.list({ page: 0, size: 100 }),
        skillsApi.getAll().catch(() => []),
        gapApi.getTargetGap().catch(() => null),
      ]);
      setItems(evPage.content ?? []);
      setTargetGap(gapData);
      const mapped = (Array.isArray(skillList) ? skillList : [])
        .map((s: { id?: string; skillId?: string; name?: string }) => ({
          id: s.id || s.skillId || '',
          name: s.name || '',
        }))
        .filter(s => s.id && s.name);
      setSkills(mapped);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'We could not load your skills right now.');
    } finally {
      setLoading(false);
    }
  }, [userRole]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openForSkill = useCallback((targetSkillId: string, suggestedLevel?: number | null) => {
    setEditing(null);
    setSkillId(targetSkillId);
    setProficiency(suggestedLevel !== null && suggestedLevel !== undefined ? String(suggestedLevel) : '2');
    setSource('SELF_REPORT');
    setTitle('');
    setDescription('');
    setArtifactUrl('');
    setIssuer('');
    setEvidenceDate('');
    setFormError(null);
    setJustSaved(false);
    setFormOpen(true);
  }, []);

  // Support deep-linking from Your Progress ("Add / Update")
  useEffect(() => {
    if (loading) return;
    const focusSkillId = window.sessionStorage.getItem('sp_focus_skill_id');
    if (focusSkillId) {
      window.sessionStorage.removeItem('sp_focus_skill_id');
      openForSkill(focusSkillId, null);
    }
  }, [loading, openForSkill]);

  const openCreate = () => {
    openForSkill(skills[0]?.id ?? '', 2);
  };

  const openEdit = (item: EvidenceDto) => {
    setEditing(item);
    setSkillId(item.skillId);
    setProficiency(item.proficiencyLevel === null ? '' : String(item.proficiencyLevel));
    setSource(item.evidenceSource);
    setTitle(item.title);
    setDescription(item.description ?? '');
    setArtifactUrl(item.artifactUrl ?? '');
    setIssuer(item.issuer ?? '');
    setEvidenceDate(item.evidenceDate ?? '');
    setFormError(null);
    setJustSaved(false);
    setFormOpen(true);
  };

  const numericLevel = proficiency === '' ? null : Number(proficiency);
  const stepLevel = (delta: number) => {
    const base = numericLevel === null ? 0 : numericLevel;
    const next = Math.max(0, Math.min(5, base + delta));
    setProficiency(String(next));
  };

  const careerSkills = useMemo(() => {
    if (!targetGap || !targetGap.hasEvaluation) return [];
    const combined = [
      ...targetGap.essentialGaps.map(g => ({ ...g, met: false })),
      ...targetGap.supportingGaps.map(g => ({ ...g, met: false })),
      ...targetGap.unassessedSkills.map(g => ({ ...g, met: false })),
      ...targetGap.metSkills.map(m => ({
        skillId: m.skillId,
        skillName: m.skillName,
        requiredLevel: m.requiredLevel,
        effectiveProficiency: m.effectiveProficiency,
        isEssential: m.isEssential,
        met: true,
      })),
    ];
    const seen = new Set<string>();
    return combined.filter(row => {
      if (seen.has(row.skillId)) return false;
      seen.add(row.skillId);
      return true;
    }).sort((a, b) => Number(b.isEssential) - Number(a.isEssential) || a.skillName.localeCompare(b.skillName));
  }, [targetGap]);

  const evidenceCountBySkill = useMemo(() => {
    const map: Record<string, number> = {};
    for (const item of items) {
      map[item.skillId] = (map[item.skillId] || 0) + 1;
    }
    return map;
  }, [items]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);
    if (!skillId) {
      setFormError('Please select a skill.');
      return;
    }
    const urlErr = validateArtifactUrl(artifactUrl);
    if (urlErr) {
      setFormError(urlErr);
      return;
    }

    const payload = {
      skillId,
      proficiencyLevel: proficiency === '' ? null : Number(proficiency),
      evidenceSource: source,
      title: title.trim() || `${EVIDENCE_SOURCE_META[source].label} skill update`,
      description: description.trim() || null,
      artifactUrl: artifactUrl.trim() || null,
      issuer: issuer.trim() || null,
      evidenceDate: evidenceDate || null,
    };

    setSaving(true);
    try {
      if (editing) {
        await evidenceV2Api.update(editing.id, payload);
        showToast('Skill updated. Verification status reset to Unverified until reviewed.', 'info');
      } else {
        await evidenceV2Api.create(payload);
        showToast('Skill level saved! Your progress is ready to refresh.', 'success');
      }
      setFormOpen(false);
      setJustSaved(true);
      await loadData();
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Could not save this skill update.');
    } finally {
      setSaving(false);
    }
  };

  const handleArchive = async (id: string) => {
    try {
      await evidenceV2Api.archive(id);
      showToast('Record archived.', 'success');
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not archive this record.');
    }
  };

  if (userRole === 'guest') {
    return (
      <div className="max-w-2xl mx-auto py-12 px-4 text-center space-y-4">
        <ClipboardCheck className="w-10 h-10 text-blue-600 mx-auto" />
        <h1 className="text-2xl font-bold text-slate-900">Your Skills</h1>
        <p className="text-sm text-slate-600">Sign in to rate your skill levels and record projects, coursework, or experience.</p>
        <button
          type="button"
          onClick={() => navigateTo('login')}
          className="px-6 py-2.5 bg-blue-600 hover:bg-blue-700 text-white rounded-xl text-sm font-semibold cursor-pointer"
        >
          Sign In
        </button>
      </div>
    );
  }

  return (
    <div className="max-w-5xl mx-auto space-y-6 pb-12" data-testid="evidence-v2-page">
      {/* Header */}
      <div className="bg-white border border-slate-200 rounded-2xl p-6 shadow-xs flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-blue-50 border border-blue-200 text-blue-700 text-xs font-semibold">
            <ClipboardCheck className="w-3.5 h-3.5" /> Step 3 · Your Skills
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Your Skills &amp; Experience</h1>
          <p className="text-xs text-slate-600 mt-1 max-w-2xl">
            Rate your current level honestly using the <strong>− / +</strong> controls, and optionally add projects, coursework, or experience. Self-reported levels are always kept separate from verified evidence.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={openCreate}
            data-testid="add-evidence-btn"
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl border border-blue-200 bg-blue-50 hover:bg-blue-100 text-blue-700 text-xs font-semibold cursor-pointer"
          >
            <Plus className="w-4 h-4" /> Rate or Add a Skill
          </button>
          <button
            type="button"
            onClick={() => navigateTo(targetGap ? 'skill-gap' : 'guidance')}
            data-testid="continue-to-careers-btn"
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer shadow-xs"
          >
            {targetGap ? 'Back to Your Progress' : 'Continue to Explore Careers'}
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      {/* Just-saved return prompt */}
      {justSaved && targetGap && (
        <div className="p-4 rounded-2xl bg-sky-50 border border-sky-200 text-slate-900 flex flex-wrap items-center justify-between gap-3 text-xs">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
            <span>Your skill update is saved. Return to <strong>Your Progress</strong> to update your results for {targetGap.careerTitle}.</span>
          </div>
          <button
            type="button"
            onClick={() => navigateTo('skill-gap')}
            className="px-4 py-1.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-semibold cursor-pointer"
          >
            Go to Your Progress →
          </button>
        </div>
      )}

      {error && (
        <div role="alert" className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm flex items-start gap-2">
          <AlertCircle className="w-4 h-4 mt-0.5 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Career-Aware Skill Checklist OR Clean No-Target Empty State */}
      {!loading && !targetGap && (
        <section
          data-testid="no-target-skills-note"
          className="bg-white border border-slate-200 rounded-2xl p-5 shadow-xs flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4"
        >
          <div className="space-y-1">
            <h2 className="text-sm font-bold text-slate-900 flex items-center gap-1.5">
              <Target className="w-4 h-4 text-blue-600" />
              No career goal selected yet
            </h2>
            <p className="text-xs text-slate-600 max-w-2xl">
              You can add your own skills anytime below. Once you choose a career in <strong>Explore Careers</strong>, the skills required for that career will appear here automatically without changing anything you already added.
            </p>
          </div>
          <button
            type="button"
            onClick={() => navigateTo('guidance')}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl border border-blue-200 bg-blue-50 hover:bg-blue-100 text-blue-700 text-xs font-semibold cursor-pointer shrink-0"
          >
            Explore Careers <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </section>
      )}

      {careerSkills.length > 0 && targetGap && (
        <section className="bg-white border border-slate-200 rounded-2xl p-5 shadow-xs space-y-4" data-testid="career-skills-section">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-bold text-slate-900 flex items-center gap-1.5">
                <Target className="w-4 h-4 text-blue-600" />
                Skills for Your Career Goal: <span className="text-blue-600">{targetGap.careerTitle}</span>
              </h2>
              <p className="text-[11px] text-slate-500 mt-0.5">
                Select any skill below to record your current level or add supporting evidence.
              </p>
            </div>
          </div>

          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {careerSkills.map(cs => {
              const evCount = evidenceCountBySkill[cs.skillId] || 0;
              const assessed = cs.effectiveProficiency !== null && cs.effectiveProficiency !== undefined;
              return (
                <div
                  key={cs.skillId}
                  className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 hover:border-blue-300 transition flex flex-col justify-between gap-3"
                  data-testid={`career-skill-card-${cs.skillId}`}
                >
                  <div className="space-y-1.5">
                    <div className="flex items-start justify-between gap-2">
                      <span className="text-xs font-bold text-slate-900">{cs.skillName}</span>
                      {cs.isEssential && (
                        <span className="text-[10px] font-semibold px-1.5 py-0.5 rounded bg-blue-100 text-blue-800 shrink-0">
                          Important
                        </span>
                      )}
                    </div>
                    <p className="text-[11px] text-slate-600">
                      Target level: <strong>{cs.requiredLevel}/5</strong> · Your level:{' '}
                      <strong className={assessed ? 'text-slate-900' : 'text-slate-400 italic'}>
                        {assessed ? `${cs.effectiveProficiency}/5` : 'Not rated yet'}
                      </strong>
                    </p>
                    <p className="text-[11px] text-slate-500">
                      {evCount > 0 ? `${evCount} evidence record(s)` : 'No records yet'}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => openForSkill(cs.skillId, cs.effectiveProficiency)}
                    data-testid={`rate-skill-${cs.skillId}`}
                    className="w-full py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
                  >
                    {assessed ? 'Update Level / Add Evidence' : 'Rate This Skill'}
                  </button>
                </div>
              );
            })}
          </div>
        </section>
      )}

      {/* Skill Rating & Evidence Entry Form */}
      {formOpen && (
        <form onSubmit={handleSubmit} className="bg-white border-2 border-blue-200 rounded-2xl p-6 shadow-md space-y-5" data-testid="evidence-form">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-bold text-slate-900">
              {editing ? 'Update Skill Record' : 'Rate Your Skill & Add Evidence'}
            </h2>
            <button type="button" onClick={() => setFormOpen(false)} className="text-slate-400 hover:text-slate-600 cursor-pointer" aria-label="Close form">
              <X className="w-5 h-5" />
            </button>
          </div>

          {editing && (
            <p className="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-lg p-2.5">
              Editing details resets verification status back to <strong>Unverified</strong> so reviewers always see the latest record.
            </p>
          )}

          {formError && (
            <div role="alert" className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-800 text-xs">
              {formError}
            </div>
          )}

          <div className="grid sm:grid-cols-2 gap-4">
            <label className="space-y-1 text-xs">
              <span className="font-semibold text-slate-700">Skill *</span>
              <select
                value={skillId}
                disabled={Boolean(editing)}
                onChange={e => setSkillId(e.target.value)}
                data-testid="evidence-skill-select"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm bg-white disabled:bg-slate-100"
              >
                <option value="">Select a skill...</option>
                {skills.map(s => (
                  <option key={s.id} value={s.id}>{s.name}</option>
                ))}
              </select>
            </label>

            <label className="space-y-1 text-xs">
              <span className="font-semibold text-slate-700">Where You Used or Learned It *</span>
              <select
                value={source}
                onChange={e => setSource(e.target.value as SkillEvidenceSource)}
                data-testid="evidence-source-select"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm bg-white"
              >
                {SOURCE_OPTIONS.map(s => (
                  <option key={s} value={s}>{EVIDENCE_SOURCE_META[s].label}</option>
                ))}
              </select>
            </label>

            {/* Minus / Plus Skill-Level Stepper (0-5) */}
            <div className="sm:col-span-2 p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-2.5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs font-bold text-slate-800">Your Current Skill Level (0–5)</span>
                <button
                  type="button"
                  onClick={() => setProficiency('')}
                  className="text-[11px] text-slate-500 hover:text-blue-600 underline cursor-pointer"
                >
                  Leave unrated
                </button>
              </div>
              <div className="flex items-center gap-4">
                <button
                  type="button"
                  onClick={() => stepLevel(-1)}
                  disabled={numericLevel === 0}
                  aria-label="Decrease skill level"
                  data-testid="level-minus-btn"
                  className="w-10 h-10 rounded-xl border border-slate-300 bg-white hover:bg-blue-50 hover:border-blue-400 disabled:opacity-40 flex items-center justify-center cursor-pointer"
                >
                  <Minus className="w-4 h-4 text-slate-800" />
                </button>
                <div className="flex-1 text-center">
                  <p className="text-2xl font-extrabold text-blue-600" data-testid="selected-skill-level">
                    {numericLevel === null ? '—' : `${numericLevel} / 5`}
                  </p>
                  <p className="text-xs text-slate-600">
                    {numericLevel === null ? 'Unrated (not counted as zero)' : SIMPLE_LEVEL_LABELS[numericLevel]}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => stepLevel(1)}
                  disabled={numericLevel === 5}
                  aria-label="Increase skill level"
                  data-testid="level-plus-btn"
                  className="w-10 h-10 rounded-xl border border-slate-300 bg-white hover:bg-blue-50 hover:border-blue-400 disabled:opacity-40 flex items-center justify-center cursor-pointer"
                >
                  <Plus className="w-4 h-4 text-slate-800" />
                </button>
              </div>
              <p className="text-[11px] text-slate-500 text-center">
                {numericLevel !== null && PROFICIENCY_RUBRIC[numericLevel]}
              </p>
            </div>

            <label className="space-y-1 text-xs sm:col-span-2">
              <span className="font-semibold text-slate-700">Short Title (optional)</span>
              <input
                type="text"
                value={title}
                onChange={e => setTitle(e.target.value)}
                placeholder="e.g., Built a REST API in my Software Engineering class"
                data-testid="evidence-title-input"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm"
              />
            </label>

            <label className="space-y-1 text-xs">
              <span className="font-semibold text-slate-700">Date (optional)</span>
              <input
                type="date"
                value={evidenceDate}
                onChange={e => setEvidenceDate(e.target.value)}
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm"
              />
            </label>

            <label className="space-y-1 text-xs">
              <span className="font-semibold text-slate-700">Project or Certificate Link (optional)</span>
              <input
                type="url"
                value={artifactUrl}
                onChange={e => setArtifactUrl(e.target.value)}
                placeholder="https://github.com/..."
                data-testid="evidence-url-input"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm"
              />
            </label>

            <label className="space-y-1 text-xs sm:col-span-2">
              <span className="font-semibold text-slate-700">Short Note (optional)</span>
              <textarea
                rows={2}
                value={description}
                onChange={e => setDescription(e.target.value)}
                placeholder="Describe what you built, studied, or practiced..."
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm"
              />
            </label>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setFormOpen(false)}
              className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saving}
              data-testid="save-evidence-btn"
              className="inline-flex items-center gap-1.5 px-5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:bg-slate-300 text-white text-xs font-semibold cursor-pointer"
            >
              {saving && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
              {editing ? 'Save Changes' : 'Save Skill Update'}
            </button>
          </div>
        </form>
      )}

      {/* Recorded History */}
      {loading ? (
        <div className="py-16 flex justify-center">
          <Loader2 className="w-6 h-6 animate-spin text-blue-600" />
        </div>
      ) : items.length === 0 ? (
        <div className="bg-white border border-slate-200 rounded-2xl p-10 text-center space-y-3">
          <ShieldCheck className="w-9 h-9 text-slate-300 mx-auto" />
          <p className="text-sm font-semibold text-slate-800">No skills recorded yet</p>
          <p className="text-xs text-slate-500">Pick a skill above or click <strong>Rate or Add a Skill</strong> to get started.</p>
        </div>
      ) : (
        <div className="space-y-3">
          <h2 className="text-xs font-bold uppercase text-slate-500 tracking-wide">Your Recorded History ({items.length})</h2>
          <div className="grid gap-3">
            {items.map(item => {
              const srcMeta = EVIDENCE_SOURCE_META[item.evidenceSource];
              const verMeta = VERIFICATION_STATUS_META[item.verificationStatus];
              return (
                <div
                  key={item.id}
                  data-testid={`evidence-card-${item.id}`}
                  className="bg-white border border-slate-200 rounded-2xl p-5 shadow-xs flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4"
                >
                  <div className="space-y-2 min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-sm font-bold text-slate-900">{item.skillName}</span>
                      <span className="text-xs text-slate-500">· {item.title}</span>
                    </div>

                    <div className="flex flex-wrap items-center gap-2 text-[11px] font-semibold">
                      <span className="px-2 py-0.5 rounded-full border border-slate-200 bg-slate-50 text-slate-800">
                        Skill Level: {formatProficiency(item.proficiencyLevel)}
                      </span>
                      <span className={`px-2 py-0.5 rounded-full border ${srcMeta.badgeClass}`}>
                        Source: {srcMeta.label}
                      </span>
                      <span className={`px-2 py-0.5 rounded-full border ${verMeta.badgeClass}`} data-testid="verification-badge">
                        Evidence Status: {verMeta.label}
                      </span>
                    </div>

                    {item.description && (
                      <p className="text-xs text-slate-600 leading-relaxed">{item.description}</p>
                    )}

                    <div className="flex flex-wrap items-center gap-3 text-[11px] text-slate-500">
                      {item.evidenceDate && <span>Date: {item.evidenceDate}</span>}
                      {item.artifactUrl && (
                        <a
                          href={item.artifactUrl}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="inline-flex items-center gap-1 text-blue-600 hover:underline font-medium"
                        >
                          View Link <ExternalLink className="w-3 h-3" />
                        </a>
                      )}
                    </div>
                  </div>

                  <div className="flex items-center gap-2 shrink-0">
                    <button
                      type="button"
                      onClick={() => openEdit(item)}
                      className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
                    >
                      <Pencil className="w-3.5 h-3.5" /> Edit
                    </button>
                    <button
                      type="button"
                      onClick={() => handleArchive(item.id)}
                      className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg border border-rose-200 text-xs font-semibold text-rose-700 hover:bg-rose-50 cursor-pointer"
                    >
                      <Archive className="w-3.5 h-3.5" /> Remove
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
};
