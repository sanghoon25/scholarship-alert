import assert from 'node:assert/strict';
import { test } from 'node:test';
import { readDeadline } from './deadlines.mjs';
import { loadArchive, readNotice } from './notices.mjs';

const publishedDate = '2026-11-18';

test('uses the closing date across a year boundary without an explicit year', () => {
  const title = '국가장학금 1차 신청 안내(11/24(화) ~ 1/7(목))';
  assert.deepEqual(readDeadline([], { title, publishedDate }), {
    deadline: '2027-01-07', deadlineAudience: null,
  });
  assert.equal(readDeadline(["신청기간: '26.11.24.(화) ~ '27.1.7.(목)"]).deadline, '2027-01-07');
});

test('reads split applicant rows and retains the applicable audience', () => {
  const lines = ['신청기간', '재학생: 2026.12.01.(화) ~ 2027.01.06.(수) 16:00까지',
    '신(편)입생: 최종합격자 발표 후 ~ 2027.02.26.(금)까지', '장학금액'];
  assert.deepEqual(readDeadline(lines), { deadline: '2027-01-06', deadlineAudience: '재학생' });
});

test('reads a date on a separate line without treating it as a numbered list', () => {
  for (const range of [
    '2026.12.01.(화) 10:00 ~ 2027.01.06.(수) 16:00까지',
    '12. 1.(화) 10:00 ~ 1. 6.(수) 16:00까지',
  ]) {
    const lines = ['3. 신청기간', range, '※ 마지막날을 제외하고 17:00까지 접수 가능/점심시간 12:00~13:00 접수 불가'];
    assert.deepEqual(readDeadline(lines, { publishedDate }), { deadline: '2027-01-06', deadlineAudience: null });
  }
});

test('uses the extension and gives the application window priority over a document deadline', () => {
  const lines = ['가. 접수기간: 2026.11.20.(금)까지 → 기한 연장 2026.11.25.(수)까지',
    '서류 제출기한: 2026.11.30.(월)까지'];
  assert.equal(readDeadline(lines).deadline, '2026-11-25');
});

test('does not use the start, result date, an invalid date, or conflicting application dates', () => {
  for (const lines of [
    ['신청기간: 2026.11.20.부터', '선발 결과 발표: 2026.12.01.'],
    ['접수 마감일: 2026.02.30.'],
    ['신청기간: 2026.11.20.까지', '신청기간: 2026.11.25.까지'],
    ['신청기간: 2026.11.20. ~ 예산 소진 시'],
  ]) {
    assert.equal(readDeadline(lines).deadline, null);
  }
});

test('live HTML and archived notices display known deadlines', () => {
  const notice = readNotice({ id: '123', title: '장학 공고' },
    '<div class="board_view"><div class="view_cont"><table><tr><th>신청기간</th><td>재학생: 2026.12.01. ~ 2027.01.06.</td></tr></table></div></div>');
  assert.equal(notice.deadline, '2027-01-06');
  const archive = loadArchive();
  assert.equal(archive.get('26767028').deadline, '2027-01-07');
  assert.equal(archive.get('26767096').deadline, '2026-12-11');
  assert.equal(archive.get('26767122').deadline, '2027-01-06');
  assert.equal(archive.get('26767135').deadline, null);
});
