import { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { isSearchProfile, type SearchProfile } from '../shared/search-profile.mjs';
import { ProfileForm } from './ProfileForm';
import './styles.css';

const source = 'https://www.dongguk.edu/article/JANGHAKNOTICE/list?pageIndex=0';
const profileKey = 'janghako.profile';
const tokenKey = 'janghako.push-token';
const pageSize = 24;
const dateFormat = new Intl.DateTimeFormat('ko-KR', { year: 'numeric', month: 'long', day: 'numeric', timeZone: 'Asia/Seoul' });
type Eligibility = { kind: string; text: string };
type Notice = { id: string; title: string; url: string; category: string; summary: string; deadline: string | null; deadlineAudience?: string | null; publishedDate?: string | null; eligibility?: Eligibility[]; mentionedOptions?: string[] };
type View = 'profile' | 'home' | 'alerts';

function loadProfile() {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(profileKey) ?? 'null');
    return isSearchProfile(value) ? value : null;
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

function deadline(notice: Notice) {
  if (!notice.deadline) return '마감일은 원문 확인';
  const date = dateFormat.format(new Date(notice.deadline + 'T12:00:00+09:00'));
  return [notice.deadlineAudience, date, '마감'].filter(Boolean).join(' ');
}

function NoticeCard({ notice, onOpen }: { notice: Notice; onOpen: () => void }) {
  const preview = notice.eligibility?.[0];
  return (
    <button className="panel notice eligibility-card" onClick={onOpen}>
      <span className="notice-header">
        <span className="notice-heading">
          <small>{notice.category}</small>
          <strong>{notice.title}</strong>
        </span>
        <span className="notice-date">
          {deadline(notice)}
          {notice.publishedDate && <small className="published-date">등록 {notice.publishedDate}</small>}
        </span>
      </span>
      {notice.mentionedOptions?.length ? <span className="match-status matched">추가 조건 · {notice.mentionedOptions.join(' · ')}</span> : null}
      {preview && <span className="eligibility-preview">
        <strong>지원 자격 요약</strong>
        <span>{preview.kind} · {preview.text}</span>
      </span>}
    </button>
  );
}

function NoticeRequirements({ notice }: { notice: Notice }) {
  const eligibility = notice.eligibility ?? [];
  return <section className="details-section">
    <h3>지원 자격 요약</h3>
    {notice.mentionedOptions?.length ? <p>공지에서 찾은 추가 조건 · {notice.mentionedOptions.join(' · ')}</p> : null}
    {eligibility.length > 0 ? (
      <ul className="eligibility-details">
        {eligibility.map(({ kind, text }) => <li key={text}><strong>{kind}</strong><span>{text}</span></li>)}
      </ul>
    ) : <p>자세한 지원 자격은 학교 공고에서 확인할 수 있어요.</p>}
  </section>;
}

function App() {
  const [profile, setProfile] = useState(loadProfile);
  const [view, setView] = useState<View>(() => loadProfile() ? 'home' : 'profile');
  const [notices, setNotices] = useState<Notice[]>([]);
  const [loadState, setLoadState] = useState<'idle' | 'loading' | 'error' | 'ready'>('idle');
  const [searchedCount, setSearchedCount] = useState(0);
  const [retry, setRetry] = useState(0);
  const [limit, setLimit] = useState(pageSize);
  const [category, setCategory] = useState('전체');
  const [active, setActive] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [selected, setSelected] = useState<Notice | null>(null);

  const pushSupported = window.isSecureContext && 'Notification' in window && 'serviceWorker' in navigator && 'PushManager' in window;

  useEffect(() => {
    if (!profile) return;
    const controller = new AbortController();
    setLoadState('loading');
    void requestJson<{ notices: Notice[]; searchedCount: number }>('/api/search', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(profile),
      signal: controller.signal,
    }).then((data) => {
      if (controller.signal.aborted) return;
      setNotices(data.notices);
      setSearchedCount(data.searchedCount);
      setLoadState('ready');
    }).catch(() => {
      if (!controller.signal.aborted) setLoadState('error');
    });
    return () => controller.abort();
  }, [profile, retry]);

  useEffect(() => {
    const id = new URLSearchParams(location.search).get('notice');
    if (!id || !/^\d+$/.test(id)) return;
    const controller = new AbortController();
    void requestJson<{ notice: Notice }>('/api/notices/' + id, { signal: controller.signal })
      .then(({ notice }) => { if (!controller.signal.aborted) setSelected(notice); })
      .catch(() => {});
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (!pushSupported || Notification.permission !== 'granted') return;
    void navigator.serviceWorker.getRegistration()
      .then(async (reg) => {
        const token = localStorage.getItem(tokenKey);
        if (!token) return;
        const sub = await reg?.pushManager.getSubscription();
        setActive(Boolean(sub && (await subscriptionRequest(token, 'GET')).active));
      })
      .catch(() => setActive(false));
  }, [pushSupported]);

  function go(to: View) {
    setMessage('');
    setView(to);
    window.scrollTo(0, 0);
  }

  async function saveProfile(value: SearchProfile) {
    setNotices([]);
    setLoadState('loading');
    setCategory('전체');
    setLimit(pageSize);
    setProfile(value);
    go('home');

    try {
      localStorage.setItem(profileKey, JSON.stringify(value));
    } catch {
      setMessage('브라우저에 정보를 저장하지 못했어요. 새로고침하면 다시 입력해야 해요.');
      return;
    }

    setBusy(true);
    try {
      const token = localStorage.getItem(tokenKey);
      if (token && (await subscriptionRequest(token, 'GET')).active) {
        await subscriptionRequest(token, 'PATCH', { profile: value });
      }
    } catch {
      setMessage('내 정보는 저장했어요. 알림에 적용하려면 잠시 후 내 정보를 다시 저장해 주세요.');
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

  const visible = notices.filter((notice) => category === '전체' || category === notice.category);
  const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(new Date());
  const featured = notices.filter((notice) => notice.deadline && notice.deadline >= today)
    .sort((a, b) => (a.deadline ?? '').localeCompare(b.deadline ?? ''))[0];
  const profileText = profile ? `${profile.year}학년 · ${profile.credits}학점 · 직전 ${profile.lastGpa.toFixed(2)} · 전체 ${profile.avgGpa.toFixed(2)} · ${profile.income}구간` : '';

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
    {view === 'profile' && <ProfileForm profile={profile} onSave={(p) => void saveProfile(p)} />}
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
      <p>검색 기간 {profile?.period || '전체'} · 신청 전 공고의 지원 자격을 확인하세요.</p>
      <div className="profile-line"><span>{profileText}</span><button className="text-button" onClick={() => go('profile')}>내 정보 수정</button></div>
      {featured && <section className="hero">
        <div><span className="eyebrow"><Icon type="calendar" />가장 가까운 마감</span><h2>{featured.title}</h2><p>{deadline(featured)}</p><button className="primary" onClick={() => setSelected(featured)}>공고 상세 보기</button></div>
        <img src="/icon.png" alt="" />
      </section>}
      <section>
        <div className="result-heading">
          <h2>후보 공지</h2>
          {loadState === 'ready' && <span role="status">{visible.length.toLocaleString()}건 / 검색 범위 {searchedCount.toLocaleString()}건</span>}
        </div>
        <div className="filters" aria-label="장학 유형">{['전체', '교내', '교외', '국가', '기타'].map((label) => <button key={label} aria-pressed={category === label} onClick={() => { setCategory(label); setLimit(pageSize); }}>{label}</button>)}</div>
        {loadState === 'loading' && <p className="panel notice-message" role="status">입력한 조건에 맞는 공지 후보를 찾고 있어요.</p>}
        {loadState === 'error' && <div className="panel notice-message"><p>검색 결과를 불러오지 못했어요.</p><button className="outline" onClick={() => setRetry((current) => current + 1)}>다시 검색</button></div>}
        {loadState === 'ready' && !visible.length && <div className="panel notice-message"><p>{category === '전체' ? '입력한 조건에 해당하는 후보 공지가 없어요.' : '이 유형의 후보 공지가 없어요.'}</p></div>}
        <div className="notice-list">
          {loadState === 'ready' && visible.slice(0, limit).map((notice) => (
            <NoticeCard key={notice.id} notice={notice} onOpen={() => setSelected(notice)} />
          ))}
        </div>
        {loadState === 'ready' && limit < visible.length && <button className="outline load-more" onClick={() => setLimit((current) => current + pageSize)}>공고 더 보기</button>}
        <a className="source-link" href={source} target="_blank" rel="noreferrer">동국대학교 장학공지 원문</a>
      </section>

    </main>}
    {message && <p className="feedback" role="status">{message}</p>}
    {selected && <dialog open aria-label="장학 공고 상세" className="notice-dialog">
      <section className="panel detail">
        <button className="outline close" onClick={closeDetail}>닫기</button>
        <small>{selected.category}</small><h2>{selected.title}</h2><p>{deadline(selected)}</p>
        <NoticeRequirements notice={selected} />
        <a className="primary" href={selected.url} target="_blank" rel="noreferrer">학교 공고 원문 보기</a>
      </section>
    </dialog>}
  </>;
}

createRoot(document.getElementById('root')!).render(<App />);
