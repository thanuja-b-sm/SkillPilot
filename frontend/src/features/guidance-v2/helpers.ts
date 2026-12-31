import type { GuidanceEvaluationDto, GuidanceSortBy, ReadinessBand } from './types';

export const READINESS_BAND_META: Record<ReadinessBand, { label: string; badgeClass: string }> = {
  UNAVAILABLE_NO_REQUIREMENTS: { label: 'No Requirements Defined', badgeClass: 'bg-slate-100 text-slate-600 border-slate-200' },
  NO_SKILL_EVIDENCE: { label: 'No Skill Evidence', badgeClass: 'bg-slate-100 text-slate-600 border-slate-200' },
  READY: { label: 'Ready', badgeClass: 'bg-emerald-50 text-emerald-800 border-emerald-200' },
  APPROACHING_READY: { label: 'Approaching Ready', badgeClass: 'bg-blue-50 text-blue-800 border-blue-200' },
  DEVELOPING: { label: 'Developing', badgeClass: 'bg-amber-50 text-amber-800 border-amber-200' },
  EARLY_STAGE: { label: 'Early Stage', badgeClass: 'bg-rose-50 text-rose-800 border-rose-200' },
};

/**
 * Formats a nullable score strictly distinguishing null ("Unavailable") from numeric 0 ("0.0").
 */
export function formatScore(val: number | null | undefined, unavailableLabel = 'Unavailable'): string {
  if (val === null || val === undefined || Number.isNaN(val)) {
    return unavailableLabel;
  }
  return `${val.toFixed(1)}`;
}

/**
 * Client-side NULL-last independent sorter (matches backend contract; never blends scores).
 */
export function sortGuidanceResults(
  items: GuidanceEvaluationDto[],
  sortBy: GuidanceSortBy
): GuidanceEvaluationDto[] {
  const copy = [...items];
  const byTitle = (a: GuidanceEvaluationDto, b: GuidanceEvaluationDto) =>
    a.careerTitle.localeCompare(b.careerTitle, undefined, { sensitivity: 'base' });

  const descNullLast = (a: number | null | undefined, b: number | null | undefined) => {
    const aNull = a === null || a === undefined;
    const bNull = b === null || b === undefined;
    if (aNull && bNull) return 0;
    if (aNull) return 1;
    if (bNull) return -1;
    return b - a;
  };

  copy.sort((a, b) => {
    if (sortBy === 'readiness') {
      return descNullLast(a.readiness.readinessScore, b.readiness.readinessScore) || byTitle(a, b);
    }
    if (sortBy === 'fulfillment') {
      return descNullLast(a.readiness.conservativeFulfillmentScore, b.readiness.conservativeFulfillmentScore) || byTitle(a, b);
    }
    if (sortBy === 'title') {
      return byTitle(a, b);
    }
    return descNullLast(a.suitability.score, b.suitability.score) || byTitle(a, b);
  });
  return copy;
}

/**
 * Splits guidance results into plottable points (BOTH scores non-null) and excluded unplottable rows.
 * Never coerces NULL scores to 0 on the scatter plot!
 */
export function partitionScatterPoints(items: GuidanceEvaluationDto[]): {
  plottable: GuidanceEvaluationDto[];
  excluded: GuidanceEvaluationDto[];
} {
  const plottable: GuidanceEvaluationDto[] = [];
  const excluded: GuidanceEvaluationDto[] = [];
  for (const item of items) {
    if (item.suitability.score !== null && item.readiness.conservativeFulfillmentScore !== null) {
      plottable.push(item);
    } else {
      excluded.push(item);
    }
  }
  return { plottable, excluded };
}
