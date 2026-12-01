/** @typedef {{ year: number, gpa: number, income: number }} Profile */
/** @typedef {{ min: number, max: number }} Range */
/** @typedef {{ minGpa: number | null, year: Range | null, income: Range | null }} Rule */

/** @param {unknown} value @returns {value is Profile} */
export function isProfile(value) {
  if (!value || typeof value !== 'object') return false;
  const { year, gpa, income } = /** @type {Profile} */ (value);
  return Number.isInteger(year) && year >= 1 && year <= 4 &&
    Number.isFinite(gpa) && gpa >= 0 && gpa <= 4.5 &&
    Number.isInteger(income) && income >= 1 && income <= 10;
}

/** @param {Rule} rule @param {Profile} profile */
export function classify(rule, profile) {
  if (rule.year && (profile.year < rule.year.min || profile.year > rule.year.max)) return 'excluded';
  if (rule.income && (profile.income < rule.income.min || profile.income > rule.income.max)) return 'excluded';
  if (typeof rule.minGpa !== 'number') return 'check';
  return profile.gpa >= rule.minGpa ? 'matched' : 'excluded';
}

/** @param {string} body */
function minimumGpa(body) {
  if (['성적 제한 없음', '성적제한없음', '평점 제한 없음', '성적 무관', '성적에 관계없이'].some((text) => body.includes(text))) return 0;
  const pattern = /(?:직전학기|전체학기|총\s*평점|평점\s*평균|평균\s*평점|평점|성적\s*평균|학점\s*평균)[^\n]{0,40}?(\d(?:\.\d{1,2})?)\s*(?:점\s*)?(?:\/\s*(4\.5|4\.3))?\s*이상/g;
  const values = [...body.matchAll(pattern)].map(([, value, scale]) => scale === '4.3' ? Number(value) * 4.5 / 4.3 : Number(value));
  if (!values.length) return null;
  return /또는|혹은| or /.test(body) ? Math.min(...values) : Math.max(...values);
}

/** @param {string} compact @param {string} body */
function yearRange(compact, body) {
  if (['전학년', '모든학년', '학년제한없음', '학년무관', '학년관계없이'].some((text) => body.includes(text))) return { min: 1, max: 4 };
  const range = compact.match(/([1-4])학년부터([1-4])학년/) ??
    compact.match(/([1-4])(?:학년)?(?:부터)?[~∼-]([1-4])학년/);
  if (range) return { min: Number(range[1]), max: Number(range[2]) };
  const min = compact.match(/([1-4])학년(?:이상|부터)/);
  if (min) return { min: Number(min[1]), max: 4 };
  const max = compact.match(/([1-4])학년이하/);
  if (max) return { min: 1, max: Number(max[1]) };
  const exact = new Set([...compact.matchAll(/([1-4])학년/g)].map((match) => Number(match[1])));
  if (exact.size !== 1) return null;
  const n = [...exact][0];
  return { min: n, max: n };
}

/** @param {string} compact @param {string} body */
function incomeRange(compact, body) {
  if (['소득분위제한없음', '소득구간제한없음', '소득제한없음', '소득무관', '소득분위무관', '소득구간무관'].some((text) => body.includes(text))) return { min: 1, max: 10 };
  const range = compact.match(/(\d{1,2})(?:분위|구간)?[~∼-](\d{1,2})(?:분위|구간)/);
  if (range) return { min: Number(range[1]), max: Number(range[2]) };
  const limit = compact.match(/(\d{1,2})(?:분위|구간)(?:이내|이하|까지)/);
  if (limit) return { min: 0, max: Number(limit[1]) };
  const exact = compact.match(/(?:소득분위|소득구간|학자금지원구간)[^\n]{0,20}?(\d{1,2})(?:분위|구간)/);
  return exact ? { min: Number(exact[1]), max: Number(exact[1]) } : null;
}

/** Port of Main.java's eligibility criteria. @param {string} body @returns {Rule} */
export function parseEligibility(body) {
  const compact = body.replace(/\s+/g, '');
  return { minGpa: minimumGpa(body), year: yearRange(compact, body), income: incomeRange(compact, body) };
}
