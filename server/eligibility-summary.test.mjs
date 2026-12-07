import assert from 'node:assert/strict';
import { test } from 'node:test';
import { classify, criterionResults, parseEligibility } from '../shared/rules.mjs';
import { summarizeEligibility } from './eligibility-summary.mjs';
import { loadArchive } from './notices.mjs';

const profile = { gpa: 3.8, year: 3, income: 7 };

test('requires a match across all three criteria', () => {
  const rule = parseEligibility('평점평균 3.5 이상\n2~4학년\n학자금 지원구간 8구간 이하');
  assert.deepEqual(criterionResults(rule, profile), { gpa: true, year: true, income: true });
  assert.equal(classify(rule, profile), 'matched');
  assert.equal(classify(rule, { ...profile, income: 9 }), 'excluded');
  assert.equal(classify({ ...rule, income: null }, profile), 'check');
  for (const score of ['평점 80점 이상', '성적 누적 평점 B0 이상']) {
    assert.equal(parseEligibility(score).minGpa, null);
  }
});

test('keeps mixed applicant tracks and superseded rules for manual review', () => {
  for (const extra of ['초·중·고·대학생', '학자금지원구간 8구간 이하 → 가정형편이 어려운 학생']) {
    const rule = parseEligibility('평점평균 3.5 이상\n2~4학년\n학자금 지원구간 8구간 이하\n' + extra);
    assert.deepEqual(criterionResults(rule, profile), { gpa: null, year: null, income: null });
    assert.equal(classify(rule, profile), 'check');
  }
  const mixed = loadArchive().get('26766524');
  assert.equal(classify(mixed.rule, profile), 'check');
});

test('excerpts a regional school requirement and leaves administrative text out', () => {
  assert.deepEqual(summarizeEligibility(['지원 자격', '부산 지역의 고등학교를 졸업하고,',
    '국내 대학교에 재학 중인 자', '제출서류', '서울 지역 고등학교 졸업증명서', '문의 02-1234-5678']), [
    { kind: '출신 학교·지역', text: '부산 지역의 고등학교를 졸업하고, 국내 대학교에 재학 중인 자' },
  ]);
  assert.match(loadArchive().get('26767143').eligibility[0].text, /부산·울산·경남.*고등학교 출신/);
  assert.match(loadArchive().get('26755554').eligibility[0].text, /본교를 재학예정인 대학생/);
});

test('skips unrestricted criteria and requirements clearly omitted from a bounded eligibility section', () => {
  const explicit = parseEligibility('평점평균 3.5 이상\n2~4학년\n학자금 지원구간 제한 없음');
  assert.deepEqual(criterionResults(explicit, profile), { gpa: true, year: true, income: 'not-required' });
  assert.equal(classify(explicit, { ...profile, income: 10 }), 'matched');
  const bounded = '2026학년도 장학생 모집\n지원 자격\n평점평균 3.5 이상\n2~4학년\n신청방법\n온라인 접수';
  assert.equal(classify(parseEligibility(bounded), profile), 'matched');
  assert.equal(classify(parseEligibility(bounded), { ...profile, gpa: 3.0 }), 'excluded');
  assert.equal(classify(parseEligibility(bounded + '\n자세한 지원 자격은 첨부 참조'), profile), 'check');
  assert.equal(classify(parseEligibility(bounded.replace('신청방법', '가계 기준은 별도 안내\n신청방법')), profile), 'check');
});

test('keeps alternatives spanning different criteria for review', () => {
  const rule = parseEligibility('지원 자격\n평점 3.5 이상 또는 학자금 지원구간 5구간 이하\n2학년 이상\n신청 기간');
  assert.equal(classify(rule, profile), 'check');
});
