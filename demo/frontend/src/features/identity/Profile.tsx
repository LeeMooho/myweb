import { useContext } from 'react';
import { Link } from 'react-router-dom';

import { useI18n } from '../../shared/i18n';
import { Auth } from '../../shared/auth';

export function Profile() {
  const {user}=useContext(Auth),{t}=useI18n();
  return <section className="profile-page"><p className="eyebrow">MY ACCOUNT</p><h1>{user?.displayName}</h1><p>{t('accountText')}</p><dl>
    {[['username',user?.username],['name',user?.displayName],['email',user?.email],['phone',user?.phone||'—']].map(([k,v])=><div key={k}><dt>{t(k!)}</dt><dd>{v}</dd></div>)}
    </dl><Link className="button dark" to="/post">{t('newPost')} ↗</Link></section>;
}
