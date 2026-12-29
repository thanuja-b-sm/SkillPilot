import React, { useCallback, useEffect, useState } from 'react';
import { useApp } from '../../context/AppContext';
import { skillsApi } from '../../api/skills.api';
import { evidenceV2Api } from './api';
import type { EvidenceDto, SkillEvidenceSource } from './types';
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
  ClipboardCheck,
  ExternalLink,
  Loader2,
  Pencil,
  Plus,
  ShieldCheck,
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

export const SkillEvidencePage: React.FC = () => {
  const { userRole, navigateTo, showToast } = useApp();

  const [items, setItems] = useState<EvidenceDto[]>([]);
  const [skills, setSkills] = useState<SkillOption[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<EvidenceDto | null>(null);
  const [skillId, setSkillId] = useState('');
  const [proficiency, setProficiency] = useState<string>(''); // '' means NULL (unassessed)
  const [source, setSource] = useState<SkillEvidenceSource>('PROJECT');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [artifactUrl, setArtifactUrl] = useState('');
  const [issuer, setIssuer] = useState('');
  const [evidenceDate, setEvidenceDate] = useState('');
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    if (userRole === 'guest') {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [evPage, skillList] = await Promise.all([
        evidenceV2Api.list({ page: 0, size: 100 }),
        skillsApi.getAll().catch(() => []),
      ]);
      setItems(evPage.content ?? []);
      const mapped = (Array.isArray(skillList) ? skillList : [])
        .map((s: { id?: string; skillId?: string; name?: string }) => ({
          id: s.id || s.skillId || '',
          name: s.name || '',
        }))
        .filter(s => s.id && s.name);
      setSkills(mapped);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load skill evidence.');
    } finally {
      setLoading(false);
    }
  }, [userRole]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openCreate = () => {
    setEditing(null);
    setSkillId(skills[0]?.id ?? '');
    setProficiency('');
    setSource('PROJECT');
    setTitle('');
    setDescription('');
    setArtifactUrl('');
    setIssuer('');
    setEvidenceDate('');
    setFormError(null);
    setFormOpen(true);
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
    setFormOpen(true);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);
    if (!skillId) {
      setFormError('Please select a skill.');
      return;
    }
    if (!title.trim()) {
      setFormError('Please enter a short title for this evidence.');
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
      title: title.trim(),
      description: description.trim() || null,
      artifactUrl: artifactUrl.trim() || null,
      issuer: issuer.trim() || null,
      evidenceDate: evidenceDate || null,
    };

    setSaving(true);
    try {
      if (editing) {
        await evidenceV2Api.update(editing.id, payload);
        showToast('Evidence updated. Verification status reset to Unverified.', 'info');
      } else {
        await evidenceV2Api.create(payload);
        showToast('Skill evidence saved as Unverified.', 'success');
      }
      setFormOpen(false);
      await loadData();
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Could not save evidence.');
    } finally {
      setSaving(false);
    }
  };

  const handleArchive = async (id: string) => {
    try {
      await evidenceV2Api.archive(id);
      showToast('Evidence archived.', 'success');
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to archive evidence.');
    }
  };

  if (userRole === 'guest') {
    return (
      <div className="max-w-2xl mx-auto py-12 px-4 text-center space-y-4">
        <ClipboardCheck className="w-10 h-10 text-blue-600 mx-auto" />
        <h1 className="text-2xl font-bold text-slate-900">Skill Evidence Portfolio</h1>
        <p className="text-sm text-slate-600">Sign in to record and track your coursework, projects, certifications, and other skill evidence.</p>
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
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Skill Evidence Portfolio</h1>
          <p className="text-xs text-slate-600 mt-1">
            Proficiency, evidence source, and verification status are tracked separately. This portfolio does not overwrite your legacy skills list.
          </p>
        </div>
        <div className="flex items-center gap-2 self-start">
          <button
            type="button"
            onClick={() => navigateTo('assessment-v2')}
            className="px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer"
          >
            Back to Discovery
          </button>
          <button
            type="button"
            onClick={openCreate}
            data-testid="add-evidence-btn"
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
          >
            <Plus className="w-4 h-4" /> Add Evidence
          </button>
        </div>
      </div>

      {error && (
        <div role="alert" className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm flex items-start gap-2">
          <AlertCircle className="w-4 h-4 mt-0.5 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {formOpen && (
        <form onSubmit={handleSubmit} className="bg-white border border-slate-200 rounded-2xl p-6 shadow-sm space-y-4" data-testid="evidence-form">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-bold text-slate-900">
              {editing ? 'Edit Skill Evidence' : 'Add Skill Evidence'}
            </h2>
            <button type="button" onClick={() => setFormOpen(false)} className="text-slate-400 hover:text-slate-600 cursor-pointer" aria-label="Close form">
              <X className="w-5 h-5" />
            </button>
          </div>

          {editing && (
            <p className="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-lg p-2.5">
              Editing substantive fields resets verification status back to <strong>Unverified</strong> so reviewers always see the latest evidence.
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
              <span className="font-semibold text-slate-700">Evidence Source *</span>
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

            <label className="space-y-1 text-xs sm:col-span-2">
              <span className="font-semibold text-slate-700">Title *</span>
              <input
                type="text"
                value={title}
                onChange={e => setTitle(e.target.value)}
                placeholder="e.g., Database Systems Capstone Project"
                data-testid="evidence-title-input"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm"
              />
            </label>

            <label className="space-y-1 text-xs">
              <span className="font-semibold text-slate-700">Declared Proficiency (optional)</span>
              <select
                value={proficiency}
                onChange={e => setProficiency(e.target.value)}
                data-testid="evidence-proficiency-select"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm bg-white"
              >
                <option value="">Unassessed (leave blank)</option>
                {[0, 1, 2, 3, 4, 5].map(lvl => (
                  <option key={lvl} value={String(lvl)}>{PROFICIENCY_RUBRIC[lvl]}</option>
                ))}
              </select>
            </label>

            <label className="space-y-1 text-xs">
              <span className="font-semibold text-slate-700">Evidence Date</span>
              <input
                type="date"
                value={evidenceDate}
                onChange={e => setEvidenceDate(e.target.value)}
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm"
              />
            </label>

            <label className="space-y-1 text-xs">
              <span className="font-semibold text-slate-700">Issuer / Course / Organization</span>
              <input
                type="text"
                value={issuer}
                onChange={e => setIssuer(e.target.value)}
                placeholder="e.g., Department of Computing"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm"
              />
            </label>

            <label className="space-y-1 text-xs">
              <span className="font-semibold text-slate-700">Artifact Link (URL only, http/https)</span>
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
              <span className="font-semibold text-slate-700">Description</span>
              <textarea
                rows={3}
                value={description}
                onChange={e => setDescription(e.target.value)}
                placeholder="Briefly describe what you built, studied, or demonstrated..."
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
              {editing ? 'Save Changes' : 'Submit Evidence'}
            </button>
          </div>
        </form>
      )}

      {loading ? (
        <div className="py-16 flex justify-center">
          <Loader2 className="w-6 h-6 animate-spin text-blue-600" />
        </div>
      ) : items.length === 0 ? (
        <div className="bg-white border border-slate-200 rounded-2xl p-10 text-center space-y-3">
          <ShieldCheck className="w-9 h-9 text-slate-300 mx-auto" />
          <p className="text-sm font-semibold text-slate-800">No skill evidence recorded yet</p>
          <p className="text-xs text-slate-500">Add a project, coursework lab, certification, or self-assessment to start building your evidence portfolio.</p>
        </div>
      ) : (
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
                    <span className="text-sm font-bold text-slate-900">{item.title}</span>
                    <span className="text-xs font-medium text-slate-600 bg-slate-100 px-2 py-0.5 rounded-md">
                      {item.skillName}
                    </span>
                  </div>

                  {/* Explicitly separate proficiency, source, and verification badges */}
                  <div className="flex flex-wrap items-center gap-2 text-[11px] font-semibold">
                    <span className="px-2 py-0.5 rounded-full border border-slate-200 bg-slate-50 text-slate-800">
                      Proficiency: {formatProficiency(item.proficiencyLevel)}
                    </span>
                    <span className={`px-2 py-0.5 rounded-full border ${srcMeta.badgeClass}`}>
                      Source: {srcMeta.label}
                    </span>
                    <span className={`px-2 py-0.5 rounded-full border ${verMeta.badgeClass}`} data-testid="verification-badge">
                      Status: {verMeta.label}
                    </span>
                  </div>

                  {item.description && (
                    <p className="text-xs text-slate-600 leading-relaxed">{item.description}</p>
                  )}

                  <div className="flex flex-wrap items-center gap-3 text-[11px] text-slate-500">
                    {item.issuer && <span>Issuer: {item.issuer}</span>}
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

                  {item.verificationRationale && (
                    <p className="text-[11px] text-slate-600 bg-slate-50 border border-slate-100 rounded-lg px-2.5 py-1.5">
                      <strong>Reviewer note:</strong> {item.verificationRationale}
                    </p>
                  )}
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
                    <Archive className="w-3.5 h-3.5" /> Archive
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
