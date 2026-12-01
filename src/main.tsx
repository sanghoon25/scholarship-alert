import { useEffect, useState, type FormEvent } from 'react';
import { createRoot } from 'react-dom/client';
import { classify, isProfile, type Profile, type Rule } from '../shared/rules.mjs';
import './styles.css';

const source = 'https://www.dongguk.edu/article/JANGHAKNOTICE/list?pageIndex=0';
const profileKey = 'janghako.profile';
const tokenKey = 'janghako.push-token';
const pageSize = 24;
const dateFormat = new Intl.DateTimeFormat('ko-KR', { year: 'numeric', month: 'long', day: 'numeric', timeZone: 'Asia/Seoul' });
type Notice = { id: string; title: string; url: string; category: string; summary: string; deadline: string | null; deadlineAudience?: string | null; publishedDate?: string | null; rule: Rule };
type View = 'profile' | 'home' | 'alerts';

function loadProfile() {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(profileKey) ?? 'null');
    return isProfile(value) ? value : null;
  } catch {
    return null;
  }
}

async function requestJson<T>(url: string, options?: RequestInit): Promise<T> {
  const response = await fetch(url, options);
  if (!response.ok) throw new Error('잠시 후 다시 시도해 주세요.');
  return response.json();
}

function subscriptionRequest(token: string, method: string, body?: object) {
  return requestJson<{ active?: boolean }>('/api/subscription', {
    method,
    headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
    ...(body ? { body: JSON.stringify(body) } : {}),
  });
}

function Icon({ type }: { type: 'bell' | 'calendar' }) {
  const paths = {
    bell: 'M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9m-8 12a2 2 0 0 0 4 0',
    calendar: 'M4 6h16v15H4z M8 3v6m8-6v6M4 11h16',
  };
  return <svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={paths[type]} /></svg>;
}

function ProfileForm({ profile, busy, onSave }: { profile: Profile | null; busy: boolean; onSave: (p: Profile) => void }) {
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    const gpa = fields.get('gpa');
    const value = { year: Number(fields.get('year')), gpa: gpa ? Number(gpa) : NaN, income: Number(fields.get('income')) };
    if (isProfile(value)) onSave(value);
  }
  return <main className="profile-layout">
    <section className="panel form-panel">
      <h1>내 정보 {profile ? '수정' : '입력'}</h1>
      <p>학점·학년·학자금 지원구간을 입력해 지원 가능 후보를 확인하세요.</p>
      <form onSubmit={submit}>
        <label>학점 (4.5 만점)<input name="gpa" type="number" inputMode="decimal" min={0} max={4.5} step={0.01} placeholder="예: 3.65" defaultValue={profile?.gpa} required /></label>
        <label>학년<select name="year" required defaultValue={profile?.year ?? ''}><option value="" disabled>학년 선택</option>{[1, 2, 3, 4].map((n) => <option key={n} value={n}>{n}학년</option>)}</select></label>
        <label>학자금 지원구간 (소득분위)<select name="income" required defaultValue={profile?.income ?? ''}><option value="" disabled>지원구간 선택</option>{Array.from({ length: 10 }, (_, i) => i + 1).map((n) => <option key={n} value={n}>{n}구간</option>)}</select></label>
        <button className="primary" type="submit" disabled={busy}>{busy ? '저장 중' : '맞춤 장학금 보기'}</button>
      </form>
    </section>
  </main>;
}

function deadline(notice: Notice) {
  if (!notice.deadline) return '마감일은 원문 확인';
  const date = dateFormat.format(new Date(notice.deadline + 'T12:00:00+09:00'));
  return [notice.deadlineAudience, date, '마감'].filter(Boolean).join(' ');
}

function rangeLabel(range: Rule['year'], unit: string, min: number, max: number) {
  if (!range) return '원문 확인';
  if (range.min === min && range.max === max) return '제한 없음';
  if (range.min === range.max) return range.min + unit;
  if (range.min <= min) return range.max + unit + ' 이하';
  if (range.max >= max) return range.min + unit + ' 이상';
  return range.min + '–' + range.max + unit;
}

function candidateNote(rule: Rule) {
  if (!rule.year || !rule.income) return '학년·지원구간 등 추가 조건은 원문 확인';
  return '학점·학년·지원구간 조건 충족';
}

function App() {
  const [profile, setProfile] = useState(loadProfile);
  const [view, setView] = useState<View>(() => loadProfile() ? 'home' : 'profile');
  const [notices, setNotices] = useState<Notice[]>([]);
  const [loadState, setLoadState] = useState<'idle' | 'loading' | 'error' | 'ready'>('idle');
  const [mode, setMode] = useState<'matched' | 'check' | 'all'>('matched');
  const [limit, setLimit] = useState(pageSize);
  const [category, setCategory] = useState('전체');
  const [active, setActive] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [selected, setSelected] = useState<Notice | null>(null);

  const pushSupported = window.isSecureContext && 'Notification' in window && 'serviceWorker' in navigator && 'PushManager' in window;

  async function refreshNotices() {
    setLoadState('loading');
    try {
      const data = await requestJson<{ notices: Notice[] }>('/api/notices');
      setNotices(data.notices);
      setLoadState('ready');
    } catch {
      setLoadState('error');
    }
  }

  useEffect(() => {
    if (profile && loadState === 'idle') void refreshNotices();
  }, [profile, loadState]);

  useEffect(() => {
    const id = new URLSearchParams(location.search).get('notice');
    if (id && loadState === 'ready') {
      setSelected(notices.find((notice) => notice.id === id) ?? null);
    }
  }, [loadState, notices]);

  useEffect(() => {
    const token = localStorage.getItem(tokenKey);
    if (!pushSupported || !token || Notification.permission !== 'granted') return;
    void navigator.serviceWorker.getRegistration().then((reg) => reg?.pushManager.getSubscription())
      .then(async (sub) => setActive(Boolean(sub && (await subscriptionRequest(token, 'GET')).active)))
      .catch(() => setActive(false));
  }, [pushSupported]);

  function go(to: View) {
    setMessage('');
    setView(to);
    window.scrollTo(0, 0);
  }

  async function saveProfile(value: Profile) {
    setBusy(true);
    setMessage('');
    try {
      const token = localStorage.getItem(tokenKey);
      if (token && (await subscriptionRequest(token, 'GET')).active) {
        await subscriptionRequest(token, 'PATCH', { profile: value });
      }
      localStorage.setItem(profileKey, JSON.stringify(value));
      setProfile(value);
      go('home');
    } catch {
      setMessage('정보를 저장하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      setBusy(false);
    }
  }

  async function togglePush() {
    if (!profile || !pushSupported) return;
    setBusy(true);
    setMessage('');
    try {
      if (active) {
        const token = localStorage.getItem(tokenKey);
        if (token) await subscriptionRequest(token, 'DELETE');
        localStorage.removeItem(tokenKey);
        setActive(false);
        const reg = await navigator.serviceWorker.getRegistration();
        await (await reg?.pushManager.getSubscription())?.unsubscribe();
        return;
      }
      if (await Notification.requestPermission() !== 'granted') {
        setMessage('브라우저의 사이트 설정에서 알림 권한을 허용해 주세요.');
        return;
      }
      const { publicKey } = await requestJson<{ publicKey: string }>('/api/push-key');
      const reg = await navigator.serviceWorker.register('/sw.js');
      const subscription = await reg.pushManager.getSubscription() ??
        await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: publicKey });
      const token = localStorage.getItem(tokenKey) ?? crypto.randomUUID();
      localStorage.setItem(tokenKey, token);
      await subscriptionRequest(token, 'PUT', { profile, subscription: subscription.toJSON() });
      setActive(true);
    } catch {
      setMessage('알림 설정을 완료하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      setBusy(false);
    }
  }

  const ordered = notices.map((notice) => ({ notice, match: profile ? classify(notice.rule, profile) : 'check' }));
  const visible = ordered.filter(({ notice, match }) => (mode === 'all' || match === mode) &&
    (category === '전체' || category === notice.category));
  const needsCheck = ordered.filter(({ match }) => match === 'check').length;
  const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(new Date());
  const upcoming = ordered.filter(({ notice, match }) => match === 'matched' && notice.deadline && notice.deadline >= today)
    .map(({ notice }) => notice).sort((a, b) => (a.deadline ?? '').localeCompare(b.deadline ?? ''));
  const featured = upcoming[0];
  const profileText = profile ? `${profile.gpa.toFixed(2)}/4.5 · ${profile.year}학년 · ${profile.income}구간` : '';

  function closeDetail() {
    setSelected(null);
    if (new URLSearchParams(location.search).has('notice')) history.replaceState(null, '', '/');
  }

  return <>
    <header><div className="topbar">
      <button className="brand" onClick={() => go(profile ? 'home' : 'profile')} aria-label="장하코 홈"><img src="/icon.png" alt="" />장하코</button>
      {profile && view !== 'alerts' && <button className="outline" onClick={() => go('alerts')}><Icon type="bell" />알림</button>}
      {profile && view === 'alerts' && <button className="outline" onClick={() => go('home')}>홈</button>}
    </div></header>
    {view === 'profile' && <ProfileForm profile={profile} busy={busy} onSave={(p) => void saveProfile(p)} />}
    {view === 'alerts' && <main className="settings">
      <h1>알림 설정</h1>
      <p>사이트를 닫아도 맞춤 공고 알림을 받을 수 있어요.</p>
      <section className="panel settings-card">
        <h2><Icon type="bell" />맞춤 공고 알림</h2>
        <p>{active ? '이 브라우저에서 맞춤 공고 알림을 받고 있어요.' : '새 공고가 내 조건에 맞으면 알려드려요.'}</p>
        {pushSupported ? <button className={active ? 'outline' : 'primary'} disabled={busy} onClick={() => void togglePush()}>{active ? '알림 끄기' : '알림 받기'}</button> :
          <p className="hint">이 화면에서는 알림을 켤 수 없어요. 지원하는 브라우저의 HTTPS 페이지에서 열어 주세요.</p>}
      </section>
      <section className="panel settings-card">
        <h2>알림 미리보기</h2>
        <div className="notification-preview"><strong>교내장학 신청 · 12월 3일 마감</strong><span>학부 재학생 대상 · 눌러서 공고 확인</span></div>
      </section>
      <section className="panel settings-card"><h2>아이폰에서 알림 받기</h2><p>Safari에서 홈 화면에 추가한 뒤, 홈 화면에서 장하코를 열고 알림을 허용하세요.</p></section>
    </main>}
    {view === 'home' && <main className="dashboard">
      <h1>내게 맞는 장학금</h1>
      <p>동국대학교 장학 공고를 내 조건에 맞춰 확인하세요.</p>
      <div className="profile-line"><span>{profileText}</span><button className="text-button" onClick={() => go('profile')}>내 정보 수정</button></div>
      {featured && <section className="hero">
        <div><span className="eyebrow"><Icon type="calendar" />가장 가까운 마감</span><h2>{featured.title}</h2><p>{deadline(featured)}</p><button className="primary" onClick={() => setSelected(featured)}>공고 상세 보기</button></div>
        <img src="/icon.png" alt="" />
      </section>}
      <section>
        <div className="tabs" aria-label="공고 보기">
          <button aria-pressed={mode === 'matched'} onClick={() => { setMode('matched'); setLimit(pageSize); }}>지원 가능 후보</button>
          <button aria-pressed={mode === 'check'} onClick={() => { setMode('check'); setLimit(pageSize); }}>추가 확인</button>
          <button aria-pressed={mode === 'all'} onClick={() => { setMode('all'); setLimit(pageSize); }}>전체 공고</button>
          {loadState === 'ready' && <span>{visible.length}건</span>}
        </div>
        <div className="filters" aria-label="장학 유형">{['전체', '교내', '교외', '국가', '기타'].map((label) => <button key={label} aria-pressed={category === label} onClick={() => { setCategory(label); setLimit(pageSize); }}>{label}</button>)}</div>
        {loadState === 'loading' && <p className="panel notice-message" role="status">장학 공고를 불러오고 있어요.</p>}
        {loadState === 'error' && <div className="panel notice-message"><p>장학 공고를 불러오지 못했어요.</p><button className="outline" onClick={() => void refreshNotices()}>다시 불러오기</button></div>}
        {loadState === 'ready' && !visible.length && <div className="panel notice-message"><p>{mode === 'matched' ? '현재 확인된 맞춤 공고가 없어요.' : '이 유형의 공고가 없어요.'}</p>{mode === 'matched' && needsCheck > 0 && <button className="text-button" onClick={() => { setCategory('전체'); setMode('check'); setLimit(pageSize); }}>추가 확인이 필요한 공고 보기</button>}</div>}
        <div className="notice-list">{visible.slice(0, limit).map(({ notice, match }) => <button key={notice.id} className="panel notice" onClick={() => setSelected(notice)}><span><small>{notice.category}</small><strong>{notice.title}</strong><span className="notice-summary">{match === 'check' ? '학점 조건 원문 확인' : match === 'excluded' ? '입력한 조건과 다름' : candidateNote(notice.rule)}</span></span><span className="notice-date">{deadline(notice)}{notice.publishedDate && <small className="published-date">등록 {notice.publishedDate}</small>}</span></button>)}</div>
        {limit < visible.length && <button className="outline load-more" onClick={() => setLimit((current) => current + pageSize)}>공고 더 보기</button>}
        <a className="source-link" href={source} target="_blank" rel="noreferrer">동국대학교 장학공지 원문</a>
      </section>

    </main>}
    {message && <p className="feedback" role="status">{message}</p>}
    {selected && profile && <dialog open aria-label="장학 공고 상세" className="notice-dialog">
      <section className="panel detail">
        <button className="outline close" onClick={closeDetail}>닫기</button>
        <small>{selected.category}</small><h2>{selected.title}</h2><p>{deadline(selected)}</p>
        <p>{selected.summary}</p>
        <ul className="rule-details">
          <li>학점 {selected.rule.minGpa === 0 ? '제한 없음' : selected.rule.minGpa == null ? '원문 확인' : `${selected.rule.minGpa.toFixed(2)} 이상 (4.5 환산)`}</li>
          <li>학년 {rangeLabel(selected.rule.year, '학년', 1, 4)}</li>
          <li>학자금 지원구간 {rangeLabel(selected.rule.income, '구간', 1, 10)}</li>
        </ul><a className="primary" href={selected.url} target="_blank" rel="noreferrer">학교 공고 원문 보기</a>
      </section>
    </dialog>}
  </>;
}

createRoot(document.getElementById('root')!).render(<App />);
