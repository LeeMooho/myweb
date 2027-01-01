import { useI18n } from './i18n';
export function ErrorBox({error}:{error:unknown}) {
  const {t}=useI18n();
  if(!error) return null;
  return <div className="notice error" role="alert">{t(error instanceof Error ? error.message : 'error')}</div>;
}
export function Loading() { const {t}=useI18n();return <div className="loading" role="status"><span className="spinner"/>{t('loading')}</div>; }
