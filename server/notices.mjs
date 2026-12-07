import { readFileSync, statSync } from 'node:fs';
import { load } from 'cheerio';
import { parseEligibility } from '../shared/rules.mjs';
import { readDeadline } from './deadlines.mjs';
import { summarizeEligibility } from './eligibility-summary.mjs';

export const board = 'https://www.dongguk.edu/article/JANGHAKNOTICE/list?pageIndex=0';
const origin = new URL(board).origin;
const detailPath = '/article/JANGHAKNOTICE/detail/';
const shorten = (text, limit) => text.length > limit ? text.slice(0, limit - 1).trimEnd() + '…' : text;
const clean = (text) => text.replace(/\s+/g, ' ').trim();

export async function fetchHtml(url) {
  const response = await fetch(url, { signal: AbortSignal.timeout(12000) });
  if (!response.ok) throw new Error('동국대 장학공지 응답 ' + response.status);
  return response.text();
}

export function readListing(html) {
  const $ = load(html);
  const ids = new Map();
  $('a[href]').each((_, link) => {
    const href = $(link).attr('href') ?? '';
    const handler = $(link).attr('onclick') ?? '';
    const match = href.match(/\/article\/JANGHAKNOTICE\/detail\/(\d+)(?:[/?#]|$)/) ??
      handler.match(/^\s*goDetail\(\s*(\d+)\s*\);?\s*$/);
    if (!match || ids.has(match[1])) return;
    const label = clean($(link).find('p').first().text() || $(link).text())
      .replace(/^(?:공지\s*)+/, '').replace(/\s+20\d{2}\.\d{2}\.\d{2}\.?(?:\s+조회.*)?$/, '');
    const date = [...clean($(link).text()).matchAll(/\b(20\d{2})\.(\d{2})\.(\d{2})\b/g)].at(-1);
    const publishedDate = date ? date.slice(1).join('-') : null;
    ids.set(match[1], { id: match[1], title: label, url: origin + detailPath + match[1], publishedDate });
  });
  if (!ids.size) throw new Error('동국대 장학공지에서 게시글 링크를 찾지 못했습니다.');
  return [...ids.values()].slice(0, 25);
}

export function readNotice(entry, html) {
  const $ = load(html);
  $('script, style, nav, footer, header').remove();
  const body = $('.board_view .view_cont, .board-view-content, .board-view-con, .board-view-cont, .boardViewContent, .board-view-text, .board-view .text, .view-content, .view_content, .view-con, .article-content').first();
  const scope = body.length ? body : $('main').first();
  const title = clean($('.board-view-tit, .view-title, .view_tit, .board-view .title').first().text()) || entry.title || '장학 공고';
  const lines = [...new Set(scope.find('p, li, dt, dd, tr').map((_, element) => clean($(element).text())).get().filter(Boolean))];
  const deadlineLines = scope.find('p, li, dt, dd, td, th').filter((_, element) => !$(element).find('p, li, dt, dd, td, th').length).get().flatMap((element) => {
    const copy = $(element).clone();
    copy.find('br').replaceWith('\n');
    return copy.text().split(/\r?\n/).map(clean);
  });
  const targetRows = lines.filter((line) => /^(?:[□■▶•·-]|[\d가-힣][.)])?\s*(?:지원\s*자격|지원\s*대상|신청\s*대상|신청\s*자격|선발\s*대상)\s*[:：]/.test(line));
  const target = targetRows.length === 1 ? clean(targetRows[0].split(/[:：]/).slice(1).join(':')) : '';
  return {
    ...entry, title, category: noticeCategory(title),
    summary: target ? shorten(target, 160) : '지원 자격과 신청 방법은 학교 공고에서 확인하세요.',
    ...readDeadline(deadlineLines, { title, publishedDate: entry.publishedDate }),
    rule: parseEligibility(lines.join('\n')),
    eligibility: summarizeEligibility(deadlineLines),
  };
}

function noticeCategory(title) {
  return /국가[^\s]{0,8}장학|한국장학재단|국가근로/.test(title) ? '국가' :
    /교내/.test(title) ? '교내' : /교외|재단/.test(title) ? '교외' : '기타';
}

const archiveFile = new URL('../experiment-data/dataset-B.json', import.meta.url);
let archive;
let archiveVersion;

export function loadArchive() {
  const { mtimeMs, size } = statSync(archiveFile);
  const version = `${mtimeMs}:${size}`;
  if (archive && version === archiveVersion) return archive;
  const rows = JSON.parse(readFileSync(archiveFile, 'utf8'));
  const entries = new Map();
  for (const row of rows) {
    const id = /^dongguk:(\d+)$/.exec(row.id)?.[1];
    if (!id || typeof row.body !== 'string') continue;
    const rule = parseEligibility(row.body);
    const lines = row.body.split(/\r?\n/);
    const eligibility = summarizeEligibility(lines);
    const publishedDate = /^\d{4}-\d{2}-\d{2}$/.test(row.publishedDate) ? row.publishedDate : null;
    entries.set(id, {
      id,
      title: row.title,
      url: row.url,
      category: noticeCategory(row.title),
      summary: eligibility[0]?.text ?? '지원 자격과 신청 방법은 학교 공고에서 확인하세요.',
      publishedDate,
      ...readDeadline(lines, { title: row.title, publishedDate }),
      rule,
      eligibility,
    });
  }
  archive = entries;
  archiveVersion = version;
  return archive;
}
