import { useContext, useState } from 'react';
import { Link, NavLink, Route, Routes, useNavigate } from 'react-router-dom';
import { api, clearCsrf, send } from '../shared/api';
import { useI18n } from '../shared/i18n';
import { Auth } from '../shared/auth';
import { ErrorBox } from '../shared/feedback';
import { RequireAuth } from '../shared/auth';
import { Home } from '../features/home/Home';
import { AuthPage } from '../features/identity/AuthPage';
import { Profile } from '../features/identity/Profile';
import { BoardList } from '../features/board/BoardList';
import { Detail } from '../features/board/Detail';
import { Editor } from '../features/board/Editor';
export function Layout() {
  const {t,lang,setLang}=useI18n(),{user,refresh}=useContext(Auth),navigate=useNavigate();
  const [error,setError]=useState<unknown>(),[busy,setBusy]=useState(false);
  async function logout() {
    setBusy(true);setError(undefined);
    try { await api('/auth/logout',send('POST'));clearCsrf();await refresh();navigate('/'); }
    catch(e){setError(e);} finally{setBusy(false);}
  }
  return <><header className="site-header"><div className="nav-wrap">
    <Link to="/" className="brand" aria-label="Mooho home"><span className="brand-icon">m.</span><span>mooho<span className="brand-dot">.</span></span></Link>
    <nav aria-label="Main"><NavLink to="/" end>{t('home')}</NavLink><NavLink to="/board-list">{t('board')}</NavLink></nav>
    <div className="nav-actions"><label className="sr-only" htmlFor="language">{t('language')}</label>
      <select id="language" value={lang} onChange={e=>setLang(e.target.value as 'ko'|'en'|'ja')}><option value="ko">한국어</option><option value="en">English</option><option value="ja">日本語</option></select>
      {user ? <><Link className="user-link" to="/mypage">{user.displayName}</Link><button className="small ghost" disabled={busy} onClick={logout}>{t('logout')}</button></>
        : <Link className="button small dark" to="/login">{t('login')} <span>↗</span></Link>}
    </div></div></header>
    <main className="main-wrap"><ErrorBox error={error}/><Routes>
      <Route path="/" element={<Home/>}/><Route path="/login" element={<AuthPage/>}/><Route path="/join" element={<AuthPage signup/>}/>
      <Route path="/board-list" element={<BoardList/>}/><Route path="/board/:id" element={<Detail/>}/>
      <Route path="/post" element={<RequireAuth><Editor/></RequireAuth>}/>
      <Route path="/board/:id/edit" element={<RequireAuth><Editor/></RequireAuth>}/>
      <Route path="/mypage" element={<RequireAuth><Profile/></RequireAuth>}/>
      <Route path="*" element={<div className="empty"><h1>404</h1><p>{t('NOT_FOUND')}</p><Link to="/">{t('home')} →</Link></div>}/>
    </Routes></main>
    <footer><Link className="brand footer-brand" to="/">mooho.</Link><p>{t('footer')}</p><a href="https://github.com/LeeMooho" target="_blank" rel="noreferrer">GitHub ↗</a><span>© {new Date().getFullYear()} Mooho</span></footer></>;
}
