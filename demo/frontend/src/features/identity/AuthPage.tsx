import { useContext, useEffect, useState, type FormEvent } from 'react';
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom';
import { api, clearCsrf, send } from '../../shared/api';
import { useI18n } from '../../shared/i18n';
import { Auth } from '../../shared/auth';
import { ErrorBox } from '../../shared/feedback';
export function AuthPage({signup=false}:{signup?:boolean}) {
  const {t}=useI18n(),navigate=useNavigate(),{user,refresh}=useContext(Auth);
  const [query]=useSearchParams();
  const [error,setError]=useState<unknown>(),[message,setMessage]=useState(''),[busy,setBusy]=useState(false);
  const [username,setUsername]=useState('');
  useEffect(()=>{setError(undefined);setMessage(!signup&&query.has('joined')?'signupDone':'');setUsername('');},[signup,query]);
  if(user) return <Navigate to="/board-list" replace/>;
  async function check() {
    setError(undefined);setMessage('');setBusy(true);
    try {const r=await api<{available:boolean}>('/auth/availability',send('POST',{username}));
      if(!r.available) throw new Error('USERNAME_TAKEN');setMessage('available');
    } catch(e){setError(e);} finally{setBusy(false);}
  }
  async function submit(event:FormEvent<HTMLFormElement>) {
    event.preventDefault();setError(undefined);setMessage('');setBusy(true);
    const data=Object.fromEntries(new FormData(event.currentTarget));
    try {
      if(signup && data.password!==data.confirmPassword) throw new Error('mismatch');
      await api(signup?'/auth/signup':'/auth/login',send('POST',data));
      clearCsrf();
      if(signup){navigate('/login?joined=1');}
      else{await refresh();navigate('/board-list');}
    } catch(e){setError(e);} finally{setBusy(false);}
  }
  return <section className="auth-shell" key={signup?'join':'login'}><aside className="auth-aside"><p className="eyebrow">WELCOME TO MOOHO</p><h2>{t('authText')}</h2><div className="auth-circle"/><p>{t('brandLine')}</p></aside>
    <div className="auth-form"><p className="eyebrow">{signup?'GET STARTED':'WELCOME BACK'}</p><h1>{t(signup?'signupTitle':'loginTitle')}</h1>
      <ErrorBox error={error}/>{message&&<div className="notice success" role="status">{t(message)}</div>}
      <form onSubmit={submit}><label>{t('username')}<div className="inline-input"><input name="username" value={username} onChange={e=>{setUsername(e.target.value);setMessage('');}} autoComplete="username" required minLength={3} maxLength={40} pattern="[a-zA-Z0-9_-]+" autoFocus/>
        {signup&&<button type="button" className="outline small" onClick={check} disabled={busy}>{t('check')}</button>}</div></label>
        {signup&&<p className="hint">{t('usernameHint')}</p>}
        <label>{t('password')}<input type="password" name="password" autoComplete={signup?'new-password':'current-password'} required minLength={signup?9:1} maxLength={72}/></label>
        {signup&&<><p className="hint">{t('passwordHint')}</p><label>{t('confirmPassword')}<input type="password" name="confirmPassword" autoComplete="new-password" required/></label>
          <label>{t('name')}<input name="displayName" autoComplete="name" maxLength={80} required/></label>
          <label>{t('email')}<input type="email" name="email" autoComplete="email" maxLength={254} required/></label>
          <label>{t('phone')}<input type="tel" name="phone" autoComplete="tel" maxLength={30}/></label></>}
        <button className="dark full" disabled={busy}>{busy?t('loading'):t(signup?'signup':'login')} <span>↗</span></button>
      </form><p className="auth-switch"><Link to={signup?'/login':'/join'}>{t(signup?'login':'signup')} →</Link></p>
    </div></section>;
}
