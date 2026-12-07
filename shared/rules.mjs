/** @typedef {{ year: number, gpa: number, income: number }} Profile */
/** @typedef {{ min: number, max: number }} Range */
/** @typedef {{ minGpa: number | null, year: Range | null, income: Range | null, ambiguous?: boolean, notRequired?: Array<'gpa' | 'year' | 'income'> }} Rule */

/** @param {unknown} value @returns {value is Profile} */
export function isProfile(value) {
  if (!value || typeof value !== 'object') return false;
  const { year, gpa, income } = /** @type {Profile} */ (value);
  return Number.isInteger(year) && year >= 1 && year <= 4 &&
    Number.isFinite(gpa) && gpa >= 0 && gpa <= 4.5 &&
    Number.isInteger(income) && income >= 1 && income <= 10;
}

/** @param {Rule} rule @param {Profile} profile */
export function criterionResults(rule, profile) {
  if (rule.ambiguous) return { gpa: null, year: null, income: null };
  return {
    gpa: rule.notRequired?.includes('gpa') ? 'not-required' : typeof rule.minGpa === 'number' ? profile.gpa >= rule.minGpa : null,
    year: rule.notRequired?.includes('year') ? 'not-required' : rule.year ? profile.year >= rule.year.min && profile.year <= rule.year.max : null,
    income: rule.notRequired?.includes('income') ? 'not-required' : rule.income ? profile.income >= rule.income.min && profile.income <= rule.income.max : null,
  };
}

/** @param {Rule} rule @param {Profile} profile */
export function classify(rule, profile) {
  const results = Object.values(criterionResults(rule, profile));
  if (results.includes(false)) return 'excluded';
  return results.includes(null) ? 'check' : 'matched';
}

/** @param {string} body */
function minimumGpa(body) {
  if (['성적 제한 없음', '성적제한없음', '평점 제한 없음', '성적 무관', '성적에 관계없이'].some((text) => body.includes(text))) return 0;
  if (/(?:평점|성적)[^\n]{0,28}\b[A-D][+0-]\s*이상/.test(body)) return null;
  const pattern = /(?:직전학기|전체학기|총\s*평점|평점\s*평균|평균\s*평점|평점|성적\s*평균|학점\s*평균)[^\n]{0,40}?(?<![\d.])(\d(?:\.\d{1,2})?)\s*(?:점\s*)?(?:\/\s*(4\.5|4\.3))?\s*이상/g;
  const values = [...body.matchAll(pattern)]
    .map(([, value, scale]) => scale === '4.3' ? Number(value) * 4.5 / 4.3 : Number(value))
    .filter((value) => value <= 4.5);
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

const unrestricted = {
  gpa: /(?:성적|평점|학점)(?:기준|제한)?(?:없음|무관)|성적에관계없이/,
  year: /전학년|모든학년|학년(?:기준|제한)?(?:없음|무관)|학년(?:에)?관계없이/,
  income: /(?:소득(?:분위|구간)?|학자금지원구간)(?:기준|제한)?(?:없음|무관)|(?:소득(?:분위|구간)?|학자금지원구간)에관계없이/,
};
const mentions = {
  gpa: /평점|성적|GPA|백분위|학점\s*평균/i,
  year: /학년(?!도)|[0-9]\s*학기(?:째|차|이상|이하|까지|부터)|신입생|편입생|복학생/,
  income: /소득|[0-9]\s*(?:구간|분위)|학자금\s*지원\s*구간|가계|경제\s*여건|기초생활수급|차상위|중위소득/,
};

function boundedEligibility(body) {
  const lines = body.split(/\r?\n/).map((line) =>
    line.trim().replace(/^(?:(?:[^\p{L}\p{N}]+|(?:\d{1,2}|[가-힣])[.)）]\s*))+/u, '').trim());
  const heading = /^(?:(?:지원|신청|선발)\s*(?:자격|대상|요건|조건)|자격\s*요건)(?=\s|[:：(（]|$)/;
  const end = /^(?:신청|접수|제출)\s*(?:기간|방법|일정|서류)|^(?:장학금액|지원금액|제출\s*서류|선발\s*일정|문의처)/;
  const external = /(?:(?:자격|대상|요건|조건).{0,38}(?:첨부|붙임|별첨|별도\s*안내)|(?:첨부|붙임|별첨).{0,38}(?:자격|대상|요건|조건)|자세한\s*(?:사항|내용).{0,18}(?:첨부|붙임))/;
  if (lines.some((line) => external.test(line))) return '';
  const start = lines.findIndex((line) => heading.test(line));
  if (start < 0) return '';
  const finish = lines.findIndex((line, index) => index > start && end.test(line));
  if (finish < 0 || finish - start > 25) return '';
  return lines.slice(start, finish).join('\n');
}

function optionalCriteria(body, compact, rule) {
  const keys = /** @type {Array<keyof typeof mentions>} */ (Object.keys(mentions));
  const explicit = keys.filter((key) => unrestricted[key].test(compact));
  const parsed = { gpa: rule.minGpa, year: rule.year, income: rule.income };
  if (Object.values(parsed).every((value) => value === null)) return explicit;
  const unmentioned = keys.filter((key) => !explicit.includes(key) && parsed[key] === null && !mentions[key].test(body));
  if (!unmentioned.length) return explicit;
  const section = boundedEligibility(body);
  const hasReadableThreshold = keys.some((key) => parsed[key] !== null && mentions[key].test(section));
  return hasReadableThreshold ? explicit.concat(unmentioned) : explicit;
}

/** Port of Main.java's eligibility criteria. @param {string} body @returns {Rule} */
export function parseEligibility(body) {
  const yearText = body.replace(/(?:고등학교|고교|중학교|초등학교)\s*(?:의\s*)?[1-6]\s*학년/g, '');
  const compact = body.replace(/\s+/g, '');
  const mixedTracks = /초[·ㆍ•.,]중[·ㆍ•.,]고[·ㆍ•.,]대학생/.test(compact) ||
    /(?:초등학생|중학생|고등학생)/.test(compact) && /대학생|대학교재학생/.test(compact) ||
    /대학원생/.test(compact) && /대학생|일반대학|학부생/.test(compact);
  const revisedCriteria = /(?:평점|학점|성적|학년|소득|지원구간)[^\n]{0,70}(?:→|->)[^\n]{0,40}(?:학생|학년|점|구간|분위)/.test(body);
  const alternatives = body.split(/\r?\n/).some((line) =>
    /또는|혹은/.test(line) && Object.values(mentions).filter((pattern) => pattern.test(line)).length > 1);
  const ambiguous = mixedTracks || revisedCriteria || alternatives;
  const rule = {
    minGpa: minimumGpa(body),
    year: yearRange(yearText.replace(/\s+/g, ''), yearText),
    income: incomeRange(compact, body),
  };
  if (ambiguous) return { ...rule, ambiguous: true };
  return { ...rule, notRequired: optionalCriteria(body, compact, rule) };

}
