import type { SkillEvidenceSource, VerificationStatus } from './types';

export const RIASEC_LABELS: Record<string, { name: string; summary: string; color: string }> = {
  R: {
    name: 'Realistic',
    summary: 'Hands-on building, hardware, infrastructure, and practical troubleshooting.',
    color: 'bg-emerald-600',
  },
  I: {
    name: 'Investigative',
    summary: 'Analysis, research, data exploration, and solving complex technical problems.',
    color: 'bg-blue-600',
  },
  A: {
    name: 'Artistic',
    summary: 'Design, creative expression, user experience, and visual communication.',
    color: 'bg-violet-600',
  },
  S: {
    name: 'Social',
    summary: 'Teaching, mentoring, collaboration, and helping users or teams succeed.',
    color: 'bg-amber-500',
  },
  E: {
    name: 'Enterprising',
    summary: 'Product leadership, initiative, strategy, and influencing outcomes.',
    color: 'bg-rose-600',
  },
  C: {
    name: 'Conventional',
    summary: 'Structure, governance, quality assurance, documentation, and reliability.',
    color: 'bg-slate-600',
  },
};

export const WORK_VALUE_LABELS: Record<string, string> = {
  AUTONOMY: 'Autonomy & Independence',
  COLLABORATION: 'Collaboration & Teamwork',
  STABILITY: 'Stability & Predictability',
  IMPACT: 'Real-World Impact',
  CREATIVITY: 'Creativity & Experimentation',
  TECHNICAL_DEPTH: 'Technical Depth & Mastery',
};

export const EVIDENCE_SOURCE_META: Record<SkillEvidenceSource, { label: string; badgeClass: string }> = {
  SELF_REPORT: { label: 'Self-Report', badgeClass: 'bg-slate-100 text-slate-700 border-slate-200' },
  COURSEWORK: { label: 'Coursework', badgeClass: 'bg-sky-50 text-sky-700 border-sky-200' },
  PRACTICAL_ASSESSMENT: { label: 'Practical Assessment', badgeClass: 'bg-indigo-50 text-indigo-700 border-indigo-200' },
  PROJECT: { label: 'Project', badgeClass: 'bg-violet-50 text-violet-700 border-violet-200' },
  EMPLOYMENT: { label: 'Employment', badgeClass: 'bg-cyan-50 text-cyan-700 border-cyan-200' },
  CERTIFICATION: { label: 'Certification', badgeClass: 'bg-fuchsia-50 text-fuchsia-700 border-fuchsia-200' },
};

export const VERIFICATION_STATUS_META: Record<VerificationStatus, { label: string; badgeClass: string }> = {
  UNVERIFIED: { label: 'Unverified', badgeClass: 'bg-amber-50 text-amber-800 border-amber-200' },
  PARTIALLY_VERIFIED: { label: 'Partially Verified', badgeClass: 'bg-blue-50 text-blue-800 border-blue-200' },
  VERIFIED: { label: 'Verified', badgeClass: 'bg-emerald-50 text-emerald-800 border-emerald-200' },
};

export const PROFICIENCY_RUBRIC: Record<number, string> = {
  0: '0 — No experience yet',
  1: '1 — Awareness / Introductory',
  2: '2 — Basic (guided)',
  3: '3 — Applied (independent)',
  4: '4 — Proficient (complex tasks)',
  5: '5 — Advanced / Teaching level',
};

/**
 * Formats an exploratory interest score cleanly.
 * Explicitly distinguishes null/undefined ("Unassessed") from numeric 0 ("0").
 */
export function formatInterestScore(score: number | null | undefined): string {
  if (score === null || score === undefined || Number.isNaN(score)) {
    return 'Unassessed';
  }
  return `${Math.round(score)} / 100`;
}

/**
 * Formats a skill evidence proficiency level.
 * Explicitly distinguishes null ("Unassessed") from 0 ("0 — No experience yet").
 */
export function formatProficiency(level: number | null | undefined): string {
  if (level === null || level === undefined) {
    return 'Unassessed';
  }
  return PROFICIENCY_RUBRIC[level] ?? `${level}`;
}

/**
 * Client-side artifact URL validation mirroring backend rules:
 * allows empty/blank strings, or absolute http/https URLs only.
 */
export function validateArtifactUrl(url: string): string | null {
  const trimmed = url.trim();
  if (!trimmed) return null;
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
      return 'Only http:// or https:// links are allowed.';
    }
    return null;
  } catch {
    return 'Please enter a valid http:// or https:// URL.';
  }
}
