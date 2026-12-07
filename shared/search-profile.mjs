export const optionNames = [
  '재학 상태', '소속', '봉사활동', '국가유공자', '보훈대상자', '장애인', '국적',
  '출신 학교', '출신 지역', '기초생활수급', '차상위', '다자녀', '다문화', '한부모',
];

/** @typedef {{ year: number, credits: number, lastGpa: number, avgGpa: number, income: number, period: string, options: (string[] | null)[] }} SearchProfile */

const detailCounts = [1, 3, 1, 0, 0, 0, 1, 1, 1, 0, 0, 0, 0, 0];

/** @param {unknown} value @returns {value is SearchProfile} */
export function isSearchProfile(value) {
  if (!value || typeof value !== 'object') return false;
  const p = /** @type {SearchProfile} */ (value);
  return Number.isInteger(p.year) && p.year >= 1 && p.year <= 4 &&
    Number.isInteger(p.credits) && p.credits >= 0 && p.credits <= 40 &&
    [p.lastGpa, p.avgGpa].every((gpa) => Number.isFinite(gpa) && gpa >= 0 && gpa <= 4.5) &&
    Number.isInteger(p.income) && p.income >= 0 && p.income <= 10 &&
    typeof p.period === 'string' && (p.period === '' || /^(?:20[0-9]{2}|2100)(?:-(?:0[1-9]|1[0-2]))?$/.test(p.period)) &&
    Array.isArray(p.options) && p.options.length === optionNames.length &&
    p.options.every((details, index) => details === null ||
      (Array.isArray(details) && details.length === detailCounts[index] &&
        details.every((detail) => typeof detail === 'string' && detail.length <= 60 &&
          !/[\u0000-\u001f\u007f]/.test(detail)) &&
        (index !== 8 || !/[{}]/.test(details[0])) &&
        (index !== 0 || ['재학생', '휴학생', '졸업예정자'].includes(details[0]))));
}
