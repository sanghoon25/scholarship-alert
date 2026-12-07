const stripPrefix = /^(?:[^\p{L}\p{N}]+|(?:\d{1,2}|[가-힣])[.)）]\s*)+/u;
const section = /^(?:(?:지원|신청|선발|추천|신청자|공통|선정)\s*(?:자격|대상|요건|조건)|자격\s*요건|대상)(?=\s|[:：(（]|$)/;
const nextSection = /^(?:(?:장학|지원)\s*(?:금액|내용|규모|혜택)|(?:제출|신청|접수|선발)\s*(?:방법|기간|일정|서류|절차|인원)|(?:구비|제출)\s*서류|결과\s*발표|문의|유의사항|제출처|붙임|지원\s*불가|제외\s*대상|(?:장학|지원)\s*혜택)/;
const continuation = /(?:[,·/]|\s(?:또는|혹은|및|이거나))$/;
const privateOrAdministrative = /주민등록번호|개인정보|계좌번호|(?:01[016789]|02|0[3-6]\d)[- ]\d{3,4}[- ]\d{4}|[\w.+-]+@[\w-]+\.[a-z]{2,}|^(?:※\s*)?(?:문의|서류|발급|첨부|작성|다운로드|신청\s*방법)|증명서\s*(?:및|를\s*)?제출/;
const qualifier = [
  { kind: '출신 학교·지역', pattern: /(?:고등학교|고교|관내\s*학교).*(?:졸업|출신|소재|다닌)|(?:졸업|출신).*(?:고등학교|고교)/ },
  { kind: '거주·지역 요건', pattern: /주민등록상|주소를\s*두|거주(?:한|하고|하는|중|자|기간|요건|지)|출신\s*지역/ },
  { kind: '전공·소속', pattern: /(?:학과|학부|전공|캠퍼스|동아리|계열).{0,38}(?:재학생|전공자|소속|대상|학생)|(?:전공|계열)\s*(?:이수|제한)/ },
  { kind: '기타 지원 자격', pattern: /신[·ㆍ·/]?편입생|신\s*\(편\)\s*입생|재학생\s*대상|재학\s*(?:중인|예정인)|봉사활동.*(?:가능|필수)|병역(?:필|\s*면제)|휴학생|국적|정규\s*학기|이수\s*학점|학점\s*이수|(?:중복|타\s*장학금).*(?:제외|불가)|장학금\s*미수혜|(?:추천|자격증).*(?:받은|소지|필수|취득)/ },
];

const clean = (line) => line.replace(/\s+/g, ' ').trim().replace(stripPrefix, '').trim();

export function summarizeEligibility(lines) {
  const entries = [];
  const seen = new Set();
  let remaining = 0;
  for (let i = 0; i < lines.length; i++) {
    let text = clean(lines[i]);
    if (!text) continue;
    const heading = section.exec(text);
    if (heading) {
      remaining = 16;
      text = text.slice(heading[0].length).replace(/^[:：]\s*/, '').trim();
      if (!text) continue;
    } else if (nextSection.test(text)) {
      remaining = 0;
      continue;
    }
    if (!remaining) continue;
    remaining--;
    if (continuation.test(text)) {
      const next = clean(lines[i + 1] ?? '');
      if (!next || section.test(next) || nextSection.test(next)) continue;
      text += ' ' + next;
      i++;
      remaining--;
    }
    if (text.length > 190 || privateOrAdministrative.test(text)) continue;
    const type = qualifier.find(({ pattern }) => pattern.test(text));
    if (!type) continue;
    const key = text.replace(/[\s.·ㆍ•]/g, '');
    if (seen.has(key)) continue;
    seen.add(key);
    entries.push({ kind: type.kind, text, priority: qualifier.indexOf(type) });
  }
  return entries.sort((a, b) => a.priority - b.priority).slice(0, 3).map(({ kind, text }) => ({ kind, text }));
}
