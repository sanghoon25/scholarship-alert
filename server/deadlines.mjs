const dates = /(?<![\d.])(?:(?<year>20\d{2}|['’]?\d{2})\s*[.년/-]\s*)?(?<month>0?[1-9]|1[0-2])\s*[.월/-]\s*(?<day>0?[1-9]|[12]\d|3[01])(?!\d)/g;
const separator = /[~～∼]|\s+[-–—]\s+/;
const leading = /^(?:(?:[□■▶※•·\-–*]|\d{1,2}[.)）](?!\s*\d)|[가-힣][.)）])\s*)+/;
const label = /^(?<name>(?:(?:국가근로)?장학금\s*)?(?:학생\s*)?(?:장학\s*)?(?:신청|접수)(?:\s*(?:기간|일정|기한|마감일?))?|(?:지원서\s*|서류\s*)?제출\s*(?:기간|기한|마감일?))(?:\s*[:：]\s*|\s+|$)/;
const audience = /^(?<audience>재학생|신\s*(?:[·ㆍ/]?\s*편|\(\s*편\s*\))?\s*입생|편입생)\s*[:：]\s*/;

function toDate({ year, month, day }, publishedDate, start) {
  let yyyy = year ? Number(year.replace(/['’]/g, '')) : Number((start ?? publishedDate)?.slice(0, 4));
  if (!yyyy || Number.isNaN(yyyy)) return null;
  if (year && yyyy < 100) yyyy += 2000;
  const mm = Number(month);
  const dd = Number(day);
  if (!year && start && (mm < Number(start.slice(5, 7)) ||
      (mm === Number(start.slice(5, 7)) && dd < Number(start.slice(8, 10))))) {
    // A same-month reversal or a backwards range outside a year boundary is ambiguous.
    if (Number(start.slice(5, 7)) < 9 || mm > 3) return null;
    yyyy++;
  } else if (!year && !start && publishedDate && Number(publishedDate.slice(5, 7)) >= 10 && mm <= 3) {
    yyyy++;
  }
  const iso = [yyyy, String(mm).padStart(2, '0'), String(dd).padStart(2, '0')].join('-');
  const date = new Date(iso + 'T00:00:00Z');
  return !Number.isNaN(date.getTime()) && date.toISOString().startsWith(iso) ? iso : null;
}

function closingDate(text, context, name) {
  const revision = text.split(/\s*(?:→|->|⇒)\s*/).at(-1);
  const spans = revision.split(separator);
  const end = spans.at(-1);
  const finish = [...end.matchAll(dates)];
  // Two dates without a range marker might refer to different application steps.
  if (finish.length !== 1 || /부터|시작|예정|별도|미정/.test(end.slice(finish[0].index))) return null;
  if (spans.length === 1 && !/기한|마감/.test(name) && !/까지|마감/.test(end.slice(finish[0].index))) return null;
  const first = spans.length > 1 ? [...spans[0].matchAll(dates)].at(-1) : null;
  const start = first ? toDate(first.groups, context) : null;
  const date = toDate(finish[0].groups, context, start);
  return date && (!start || date >= start) ? date : null;
}

function labelAudience(value) {
  if (!value) return null;
  return value === '재학생' ? '재학생' : '신·편입생';
}

const missing = { deadline: null, deadlineAudience: null };

export function readDeadline(lines, { title, publishedDate } = {}) {
  const cleaned = lines.map((line) => line.trim().replace(leading, '')).filter(Boolean);
  const candidates = [];
  for (let index = 0; index < cleaned.length; index++) {
    const line = cleaned[index];
    const heading = label.exec(line);
    if (!heading) continue;
    const name = heading.groups.name;
    const inline = line.slice(heading[0].length).replace(/^\s*및\s*제출(?:\s*서류|\s*방법)?\s*[:：]?\s*/, '');
    // Group lines from a table only while they're dates or explicit applicant labels.
    const follow = inline ? [inline] : cleaned.slice(index + 1, index + 4);
    for (const item of follow) {
      const group = audience.exec(item);
      const body = item.slice(group?.[0].length ?? 0);
      if (!inline && !group && !/^(?:[~～∼]\s*)?['’]?\d{1,4}\s*[.년월/-]/.test(body)) break;
      const deadline = closingDate(body, publishedDate, group ? name + ' 기한' : name);
      if (deadline) candidates.push({ deadline, deadlineAudience: labelAudience(group?.groups.audience), submission: /^제출|^(?:지원서|서류)\s*제출/.test(name) });
      if (!group) break;
    }
  }
  const application = candidates.filter((item) => !item.submission);
  const pool = application.length ? application : candidates;
  for (const group of [null, '재학생', '신·편입생']) {
    const matches = [...new Set(pool.filter((item) => item.deadlineAudience === group).map((item) => item.deadline))];
    if (matches.length > 1) return missing;
    if (matches.length === 1) return { deadline: matches[0], deadlineAudience: group };
  }
  // A title containing a closing range or "까지" can provide a date when the body doesn't.
  if (title && /신청|모집|선발|제출|접수/.test(title)) {
    const afterSubject = title.slice(title.search(/신청|모집|선발|제출|접수/));
    if (separator.test(afterSubject) || /까지|마감/.test(afterSubject)) {
      const deadline = closingDate(afterSubject, publishedDate, '기간');
      if (deadline) return { deadline, deadlineAudience: null };
    }
  }
  return missing;
}
