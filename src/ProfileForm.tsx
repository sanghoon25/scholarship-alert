import { useState, type FormEvent } from 'react';
import { isSearchProfile, optionNames, type SearchProfile } from '../shared/search-profile.mjs';

const detailLabels: Record<number, string[]> = {
  1: ['단과대학', '학과', '학부'],
  2: ['봉사활동 시간 (참고용)'],
  6: ['국적'],
  7: ['출신 학교 또는 학교 유형'],
  8: ['출신 지역'],
};

export function ProfileForm({ profile, onSave }: { profile: SearchProfile | null; onSave: (profile: SearchProfile) => void }) {
  const [scope, setScope] = useState(profile?.period.length === 7 ? 'month' : profile?.period ? 'year' : 'all');
  const [enabled, setEnabled] = useState(() => optionNames.map((_, index) => Boolean(profile?.options[index])));
  const [invalid, setInvalid] = useState(false);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    const string = (key: string) => String(fields.get(key) ?? '').trim();
    const number = (key: string) => string(key) === '' ? NaN : Number(string(key));
    const value = {
      year: number('year'),
      credits: number('credits'),
      lastGpa: number('lastGpa'),
      avgGpa: number('avgGpa'),
      income: number('income'),
      period: scope === 'all' ? '' : string('period'),
      options: enabled.map((on, index) => {
        if (!on) return null;
        if (index === 0) return [string('status')];
        return (detailLabels[index] ?? []).map((_, detail) => string(`option-${index}-${detail}`));
      }),
    };
    if (isSearchProfile(value) && (scope === 'all' || value.period.length === (scope === 'year' ? 4 : 7))) {
      onSave(value);
    } else {
      setInvalid(true);
    }
  }

  return <main className="profile-layout">
    <section className="panel form-panel">
      <h1>장학금 검색 조건</h1>
      <form onSubmit={submit} onChange={() => setInvalid(false)}>
        <fieldset className="profile-fields">
          <legend>필수 정보</legend>
          <label>학년<select name="year" required defaultValue={profile?.year ?? ''}>
            <option value="" disabled>학년 선택</option>
            {[1, 2, 3, 4].map((year) => <option key={year} value={year}>{year}학년</option>)}
          </select></label>
          <label>직전 학기 이수학점<input name="credits" type="number" inputMode="numeric" min={0} max={40} placeholder="예시 18" defaultValue={profile?.credits} required /></label>
          <label>직전 학기 평점 (4.5 만점)<input name="lastGpa" type="number" inputMode="decimal" min={0} max={4.5} step={0.01} placeholder="예시 3.80" defaultValue={profile?.lastGpa} required /></label>
          <label>전체 평균 평점 (4.5 만점)<input name="avgGpa" type="number" inputMode="decimal" min={0} max={4.5} step={0.01} placeholder="예시 3.60" defaultValue={profile?.avgGpa} required /></label>
          <label>학자금 지원구간<select name="income" required defaultValue={profile?.income ?? ''}>
            <option value="" disabled>지원구간 선택</option>
            {Array.from({ length: 11 }, (_, i) => <option key={i} value={i}>{i}구간</option>)}
          </select></label>
        </fieldset>
        <details className="search-options">
          <summary>추가 조건 {enabled.filter(Boolean).length > 0 && `(${enabled.filter(Boolean).length}개)`}</summary>
          <div className="option-list">
            {optionNames.map((label, index) => <div className="option-item" key={label}>
              <label className="check-label">
                <input type="checkbox" checked={enabled[index]} onChange={(event) => {
                  const checked = event.currentTarget.checked;
                  setEnabled((current) => current.map((value, i) => i === index ? checked : value));
                }} />{label}
              </label>
              {enabled[index] && (index === 0
                ? <label>상태 선택<select name="status" defaultValue={profile?.options[0]?.[0] ?? '재학생'}>
                    {['재학생', '휴학생', '졸업예정자'].map((status) => <option key={status}>{status}</option>)}
                  </select></label>
                : detailLabels[index]?.map((detail, i) => <label key={detail}>{detail}
                    <input name={`option-${index}-${i}`} maxLength={60} defaultValue={profile?.options[index]?.[i]} />
                  </label>))}
            </div>)}
          </div>
        </details>
        <label>공지 검색 기간<select value={scope} onChange={(event) => setScope(event.currentTarget.value)}>
          <option value="all">전체 기간</option><option value="year">연도별</option><option value="month">월별</option>
        </select></label>
        {scope === 'year' && <label>연도<input key="year" name="period" type="number" min={2000} max={2100} defaultValue={profile?.period.slice(0, 4)} placeholder="예시 2026" required /></label>}
        {scope === 'month' && <label>연월<input key="month" name="period" type="month" min="2000-01" max="2100-12" defaultValue={profile?.period} required /></label>}
        {invalid && <p role="alert">검색 조건을 다시 확인해 주세요.</p>}
        <button className="primary" type="submit">맞춤 장학 공지 검색</button>
      </form>
    </section>
  </main>;
}
