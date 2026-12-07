import { createServer } from 'node:http';
import { createHash } from 'node:crypto';
import { gzipSync } from 'node:zlib';
import { createReadStream, existsSync, mkdirSync } from 'node:fs';
import { resolve, dirname, extname, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { DatabaseSync } from 'node:sqlite';
import webPush from 'web-push';
import { isSearchProfile } from '../shared/search-profile.mjs';
import { searchExperiment, SearchBusyError } from './experiment-search.mjs';
import { loadArchive } from './notices.mjs';

const root = fileURLToPath(new URL('../', import.meta.url));
const production = process.argv.includes('--production');
const dist = resolve(root, 'dist');
const dbFile = process.env.JANGHAKO_DB ?? resolve(root, 'data', 'janghako.sqlite');
mkdirSync(dirname(dbFile), { recursive: true });
const db = new DatabaseSync(dbFile);
db.exec(`
  PRAGMA journal_mode = WAL;
  CREATE TABLE IF NOT EXISTS settings (name TEXT PRIMARY KEY, value TEXT NOT NULL);
  CREATE TABLE IF NOT EXISTS dataset_notices (id TEXT PRIMARY KEY, discovered INTEGER NOT NULL);
  CREATE TABLE IF NOT EXISTS subscriptions (token TEXT PRIMARY KEY, endpoint TEXT NOT NULL UNIQUE, value TEXT NOT NULL, profile TEXT NOT NULL, created INTEGER NOT NULL);
  CREATE TABLE IF NOT EXISTS deliveries (token TEXT NOT NULL, notice TEXT NOT NULL, PRIMARY KEY (token, notice));
`);

const setting = db.prepare('SELECT value FROM settings WHERE name = ?');
const setSetting = db.prepare('INSERT INTO settings VALUES (?, ?) ON CONFLICT(name) DO UPDATE SET value = excluded.value');
const vapid = setting.get('vapid') ? JSON.parse(setting.get('vapid').value) : webPush.generateVAPIDKeys();
setSetting.run('vapid', JSON.stringify(vapid));
webPush.setVapidDetails(process.env.JANGHAKO_VAPID_SUBJECT ?? 'mailto:admin@example.com', vapid.publicKey, vapid.privateKey);
const insertNotice = db.prepare('INSERT OR IGNORE INTO dataset_notices VALUES (?, ?)');
const removeSub = db.prepare('DELETE FROM subscriptions WHERE token = ?');
const hasDelivery = db.prepare('SELECT 1 FROM deliveries WHERE token = ? AND notice = ?');
const saveDelivery = db.prepare('INSERT OR IGNORE INTO deliveries VALUES (?, ?)');
let refreshing;
let indexedArchive;

function refresh() {
  if (refreshing) return refreshing;
  refreshing = (async () => {
    const archive = loadArchive();
    if (archive !== indexedArchive) {
      const discovered = setting.get('dataset-initialized') ? Date.now() : 0;
      db.exec('BEGIN');
      try {
        for (const id of archive.keys()) insertNotice.run(id, discovered);
        setSetting.run('dataset-initialized', '1');
        db.exec('COMMIT');
      } catch (error) {
        db.exec('ROLLBACK');
        throw error;
      }
      indexedArchive = archive;
    }
    await deliver(archive);
  })().finally(() => { refreshing = undefined; });
  return refreshing;
}

async function deliver(archive) {
  const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(new Date());
  for (const sub of db.prepare('SELECT * FROM subscriptions').all()) {
    const profile = JSON.parse(sub.profile);
    if (!isSearchProfile(profile)) continue;
    const pending = db.prepare('SELECT id FROM dataset_notices WHERE discovered > ? ORDER BY discovered').all(sub.created)
      .map(({ id }) => archive.get(id)).filter((notice) => notice?.deadline && !notice.deadlineAudience &&
        notice.deadline >= today && !hasDelivery.get(sub.token, notice.id));
    if (!pending.length) continue;
    const { matches } = await searchExperiment(profile);
    for (const notice of pending) {
      if (!matches.has(notice.id)) continue;
      try {
        const message = JSON.stringify({
          id: notice.id,
          title: notice.title.slice(0, 110),
          body: (notice.eligibility?.[0]?.text ?? notice.summary).slice(0, 160) + ' · ' + notice.deadline + ' 마감',
        });
        await webPush.sendNotification(JSON.parse(sub.value), message, { TTL: 3600, timeout: 8000,
          topic: 'notice-' + notice.id });
        saveDelivery.run(sub.token, notice.id);
      } catch (error) {
        if (error.statusCode === 404 || error.statusCode === 410) {
          removeSub.run(sub.token);
          break;
        }
        console.warn('푸시 발송 재시도 예정', error.statusCode ?? error.name);
      }
    }
  }
}

function json(res, status, body) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(JSON.stringify(body));
}

async function body(req) {
  let value = '';
  req.setEncoding('utf8');
  for await (const chunk of req) {
    value += chunk;
    if (Buffer.byteLength(value) > 10000) throw new Error('Request too large');
  }
  return JSON.parse(value);
}

function validSubscription(subscription) {
  if (typeof subscription?.endpoint !== 'string' || subscription.endpoint.length > 2000) return false;
  try {
    const endpoint = new URL(subscription.endpoint);
    const trusted = endpoint.hostname === 'fcm.googleapis.com' || endpoint.hostname === 'updates.push.services.mozilla.com' ||
      endpoint.hostname === 'web.push.apple.com' || endpoint.hostname.endsWith('.push.apple.com') ||
      endpoint.hostname.endsWith('.notify.windows.com');
    if (!trusted || endpoint.protocol !== 'https:' || endpoint.port || endpoint.username || endpoint.password) return false;
    const key = (value, length) => typeof value === 'string' && /^[a-zA-Z0-9_-]+$/.test(value) &&
      Buffer.from(value, 'base64url').length === length;
    return key(subscription.keys?.p256dh, 65) && key(subscription.keys?.auth, 16);
  } catch {
    return false;
  }
}

async function subscriptions(req, res) {
  const raw = String(req.headers.authorization ?? '').match(/^Bearer ([a-f0-9-]{36})$/i)?.[1];
  if (!raw) return json(res, 401, { error: 'Invalid subscription token' });
  const token = createHash('sha256').update(raw).digest('hex');
  if (req.method === 'GET') {
    const active = db.prepare('SELECT 1 FROM subscriptions WHERE token = ?').get(token);
    return json(res, 200, { active: Boolean(active) });
  }
  if (req.method === 'DELETE') {
    removeSub.run(token);
    db.prepare('DELETE FROM deliveries WHERE token = ?').run(token);
    return json(res, 200, { ok: true });
  }
  if (!['PUT', 'PATCH'].includes(req.method)) return json(res, 405, { error: 'Method not allowed' });
  let payload;
  try { payload = await body(req); } catch { return json(res, 400, { error: 'Invalid body' }); }
  if (!isSearchProfile(payload?.profile)) return json(res, 400, { error: 'Invalid profile' });
  const profile = JSON.stringify(payload.profile);
  if (req.method === 'PATCH') {
    const saved = db.prepare('UPDATE subscriptions SET profile = ? WHERE token = ?').run(profile, token);
    return json(res, saved.changes ? 200 : 404, { ok: Boolean(saved.changes) });
  }
  if (!validSubscription(payload.subscription)) return json(res, 400, { error: 'Invalid subscription' });
  const existing = db.prepare('SELECT token FROM subscriptions WHERE endpoint = ?').get(payload.subscription.endpoint);
  if (existing && existing.token !== token) return json(res, 409, { error: 'Endpoint already registered' });
  db.prepare(`INSERT INTO subscriptions VALUES (?, ?, ?, ?, ?)
      ON CONFLICT(token) DO UPDATE SET endpoint = excluded.endpoint, value = excluded.value, profile = excluded.profile`)
    .run(token, payload.subscription.endpoint, JSON.stringify(payload.subscription), profile, Date.now());
  return json(res, 200, { ok: true });
}

const contentTypes = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css',
  '.png': 'image/png', '.webmanifest': 'application/manifest+json' };
const server = createServer(async (req, res) => {
  try {
    const url = new URL(req.url, 'http://localhost');
    if (url.pathname === '/api/notices' && req.method === 'GET') {
      const notices = [...loadArchive().values()].sort((left, right) =>
        (right.publishedDate ?? '').localeCompare(left.publishedDate ?? '') || Number(right.id) - Number(left.id));
      const payload = JSON.stringify({ notices });
      const headers = { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store', Vary: 'Accept-Encoding' };
      if (/\bgzip\b/.test(req.headers['accept-encoding'] ?? '')) {
        res.writeHead(200, { ...headers, 'Content-Encoding': 'gzip' });
        return res.end(gzipSync(payload));
      }
      res.writeHead(200, headers);
      return res.end(payload);
    }
    if (url.pathname === '/api/search' && req.method === 'POST') {
      let profile;
      try { profile = await body(req); } catch { return json(res, 400, { error: 'Invalid body' }); }
      if (!isSearchProfile(profile)) return json(res, 400, { error: 'Invalid search profile' });
      const { searchedCount, matches } = await searchExperiment(profile);
      const archive = loadArchive();
      const notices = Array.from(matches, ([id, mentionedOptions]) => {
        const notice = archive.get(id);
        if (!notice) throw new Error('Missing notice for Java result: ' + id);
        const { rule, ...display } = notice;
        return { ...display, mentionedOptions };
      });
      return json(res, 200, { searchedCount, notices });
    }
    const noticeId = /^\/api\/notices\/(\d+)$/.exec(url.pathname)?.[1];
    if (noticeId && req.method === 'GET') {
      const notice = loadArchive().get(noticeId);
      return notice ? json(res, 200, { notice }) : json(res, 404, { error: 'Notice not found' });
    }
    if (url.pathname === '/api/push-key' && req.method === 'GET') return json(res, 200, { publicKey: vapid.publicKey });
    if (url.pathname === '/api/subscription') return await subscriptions(req, res);
    if (!production || req.method !== 'GET' || url.pathname.startsWith('/api/')) return json(res, 404, { error: 'Not found' });
    const path = resolve(dist, '.' + (url.pathname === '/' ? '/index.html' : decodeURIComponent(url.pathname)));
    if (!path.startsWith(dist + sep) || !contentTypes[extname(path)] || !existsSync(path)) return json(res, 404, { error: 'Not found' });
    res.writeHead(200, { 'Content-Type': contentTypes[extname(path)], 'X-Content-Type-Options': 'nosniff' });
    createReadStream(path).pipe(res);
  } catch (error) {
    if (error instanceof SearchBusyError) return json(res, 503, { error: 'Search is busy' });
    console.error(error.code === 'ENOENT' ? 'JDK 11+ is required for experiment search.' : error.message);
    if (!res.headersSent) json(res, 500, { error: 'Request failed' });
    else res.end();
  }
});

const port = Number(process.env.PORT ?? 8787);
server.listen(port, process.env.HOST ?? '127.0.0.1', () => {
  console.log('장하코 서버 http://127.0.0.1:' + port);
});
const tick = () => refresh().catch((error) => console.warn('공지 확인 실패', error.message));
if (process.env.JANGHAKO_DISABLE_POLL !== '1') {
  void tick();
  setInterval(tick, 30 * 60 * 1000).unref();
}
