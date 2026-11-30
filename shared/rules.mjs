/** @typedef {{ year: number, department: string, status: 'enrolled' | 'leave' }} Profile */
/** @typedef {{ minYear: number, maxYear: number, department?: string, status: 'enrolled' | 'leave' | null, unknown: boolean }} Rule */

/** @param {unknown} value @returns {value is Profile} */
export function isProfile(value) {
  if (!value || typeof value !== 'object') return false;
  const p = /** @type {Profile} */ (value);
  return Number.isInteger(p.year) && p.year >= 1 && p.year <= 6 &&
    typeof p.department === 'string' && p.department.trim().length > 0 &&
    p.department.length <= 80 && (p.status === 'enrolled' || p.status === 'leave');
}

/** @param {Rule} rule @param {Profile} profile */
export function classify(rule, profile) {
  if (profile.year < rule.minYear || profile.year > rule.maxYear ||
      (rule.status && rule.status !== profile.status) ||
      (rule.department && rule.department.replace(/\s+/g, '') !== profile.department.replace(/\s+/g, ''))) return 'excluded';
  if (rule.unknown) return 'check';
  return 'matched';
}

/** @param {string} eligibility */
export function parseEligibility(eligibility) {
  const cleaned = eligibility.trim().replace(/\s+/g, ' ');
  const department = cleaned.match(/^([가-힣A-Za-z0-9]+(?:학과|공학과|학부|전공))\s+/)?.[1];
  const text = department ? cleaned.slice(department.length).trim() : cleaned;
  const lower = text.match(/([1-6])\s*학년\s*이상/);
  const upper = text.match(/([1-6])\s*학년\s*이하/);
  const years = [...text.matchAll(/([1-6])\s*학년/g)];
  const single = !lower && !upper && years.length === 1 ? Number(years[0][1]) : null;
  const enrolled = /재학생|재학 중/.test(text);
  const leave = /휴학생|휴학 중/.test(text);
  const status = enrolled !== leave ? (enrolled ? 'enrolled' : 'leave') : null;
  const simple = /^(?:(?:본교|서울캠퍼스|학부)\s*)*(?:(?:[1-6]\s*학년\s*(?:이상|이하)?)[\s,·]*)?(?:재학생|재학 중|휴학생|휴학 중)(?:\s*(?:대상|전체))?[.。]?$/.test(text);
  // Departments, grades, financial brackets, exceptions and other unparsed conditions need manual review.
  if (!simple) return { minYear: 1, maxYear: 6, status: null, unknown: true };
  return {
    minYear: lower ? Number(lower[1]) : (single ?? 1),
    maxYear: upper ? Number(upper[1]) : (single ?? 6),
    status,
    ...(department ? { department } : {}),
    unknown: !status,
  };
}
