import { readFileSync } from 'node:fs';
import { load } from 'cheerio';
import { parseEligibility } from '../shared/rules.mjs';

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
    ids.set(match[1], { id: match[1], title: label, url: origin + detailPath + match[1] });
  });
  if (!ids.size) throw new Error('동국대 장학공지에서 게시글 링크를 찾지 못했습니다.');
  return [...ids.values()].slice(0, 25);
}

function readDeadline(lines) {
  const candidates = lines.filter((line) => /^(?:[□■▶※•·-]|\d+[.)])?\s*(?:학생\s*)?(?:신청\s*기간|접수\s*기간|제출\s*기간|신청\s*마감|접수\s*마감)(?:\s*[:：]|\s+20\d{2})/.test(line));
  const dates = new Set();
  for (const line of candidates) {
    const closing = line.split(/[~～∼]/).at(-1);
    const matches = [...closing.matchAll(/\b(20\d{2})\s*[.년/-]\s*(\d{1,2})\s*[.월/-]\s*(\d{1,2})(?!\d)/g)];
    const last = matches.at(-1);
    if (!last) continue;
    const [, year, month, day] = last;
    const date = year + '-' + month.padStart(2, '0') + '-' + day.padStart(2, '0');
    const normalized = new Date(date + 'T00:00:00Z');
    if (!Number.isNaN(normalized.getTime()) && normalized.toISOString().startsWith(date)) dates.add(date);
  }
  return dates.size === 1 ? [...dates][0] : null;
}

export function readNotice(entry, html) {
  const $ = load(html);
  $('script, style, nav, footer, header').remove();
  const body = $('.board_view .view_cont, .board-view-content, .board-view-con, .board-view-cont, .boardViewContent, .board-view-text, .board-view .text, .view-content, .view_content, .view-con, .article-content').first();
  const scope = body.length ? body : $('main').first();
  const title = clean($('.board-view-tit, .view-title, .view_tit, .board-view .title').first().text()) || entry.title || '장학 공고';
  const lines = [...new Set(scope.find('p, li, dt, dd, tr').map((_, element) => clean($(element).text())).get().filter(Boolean))];
  const targetRows = lines.filter((line) => /^(?:[□■▶•·-]|[\d가-힣][.)])?\s*(?:지원\s*자격|지원\s*대상|신청\s*대상|신청\s*자격|선발\s*대상)\s*[:：]/.test(line));
  const target = targetRows.length === 1 ? clean(targetRows[0].split(/[:：]/).slice(1).join(':')) : '';
  return {
    ...entry, title, category: noticeCategory(title),
    summary: target ? shorten(target, 160) : '지원 자격과 신청 방법은 학교 공고에서 확인하세요.',
    deadline: readDeadline(lines), rule: parseEligibility(lines.join('\n')),
  };
}

function noticeCategory(title) {
  return /국가[^\s]{0,8}장학|한국장학재단|국가근로/.test(title) ? '국가' :
    /교내/.test(title) ? '교내' : /교외|재단/.test(title) ? '교외' : '기타';
}

let archive;

export function loadArchive() {
  if (archive) return archive;
  const rows = JSON.parse(readFileSync(new URL('../experiment-data/dataset-B.json', import.meta.url), 'utf8'));
  const entries = new Map();
  for (const row of rows) {
    const id = /^dongguk:(\d+)$/.exec(row.id)?.[1];
    if (!id || typeof row.body !== 'string') continue;
    const rule = parseEligibility(row.body);
    const publishedDate = /^\d{4}-\d{2}-\d{2}$/.test(row.publishedDate) ? row.publishedDate : null;
    entries.set(id, {
      id,
      title: row.title,
      url: origin + detailPath + id,
      category: noticeCategory(row.title),
      summary: '지원 자격과 신청 방법은 학교 공고에서 확인하세요.',
      publishedDate,
      deadline: readDeadline(row.body.split(/\r?\n/).map(clean)),
      rule,
    });
  }
  archive = entries;
  return archive;
}
