import { useEffect, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api, type Page } from '../../shared/api';
import { useI18n } from '../../shared/i18n';

import { ErrorBox, Loading } from '../../shared/feedback';
export function BoardList() {
  const {t,lang}=useI18n();const [params,setParams]=useSearchParams();
  const [data,setData]=useState<Page>(),[error,setError]=useState<unknown>(),[tick,setTick]=useState(0);
  const query=params.toString(),page=Number(params.get('page')??0);
  useEffect(()=>{let live=true;setData(undefined);setError(undefined);
    api<Page>('/posts?'+query).then(r=>{if(live)setData(r);}).catch(e=>{if(live)setError(e);});
    return ()=>{live=false;};
  },[query,tick]);
  function search(e:FormEvent<HTMLFormElement>) {
    e.preventDefault();const d=new FormData(e.currentTarget);setParams({field:String(d.get('field')),q:String(d.get('q')),page:'0'});
  }
  function changePage(p:number) {const next=new URLSearchParams(params);next.set('page',String(p));setParams(next);}
  return <section className="board-page"><div className="page-heading"><div><p className="eyebrow">COMMUNITY</p><h1>{t('boardTitle')}</h1><p>{t('boardText')}</p></div><Link className="button dark" to="/post">＋ {t('newPost')}</Link></div>
    <form className="search-bar" onSubmit={search} key={query}><label className="sr-only" htmlFor="field">{t('search')}</label><select name="field" id="field" defaultValue={params.get('field')??'all'}>
      {['all','title','content','writer'].map(k=><option key={k} value={k}>{t(k)}</option>)}</select>
      <label className="sr-only" htmlFor="query">{t('searchPlaceholder')}</label><input id="query" name="q" placeholder={t('searchPlaceholder')} maxLength={200} defaultValue={params.get('q')??''}/><button className="dark">{t('search')} ↗</button></form>
    <ErrorBox error={error}/>{error ? <button className="outline" onClick={()=>setTick(v=>v+1)}>{t('retry')}</button> : null}
    {!data&&!error?<Loading/>:data&&<><div className="list-meta"><span><strong>{data.totalElements}</strong> {t('total')}</span><span>MYWEB / COMMUNITY</span></div>
      {data.items.length===0?<div className="empty"><span className="empty-symbol">✳</span><p>{t(params.get('q')?'noResults':'empty')}</p><Link to="/post">{t('newPost')} →</Link></div>
        :<div className="post-table"><div className="table-head"><span>{t('title')}</span><span>{t('writer')}</span><span>{t('date')}</span><span>{t('views')}</span></div>
          {data.items.map(p=><Link className="post-row" key={p.id} to={'/board/'+p.id}><span className="post-title">{p.title}</span><span className="author"><span className="avatar">{p.author.displayName.slice(0,1)}</span>{p.author.displayName}</span><time>{new Date(p.createdAt).toLocaleDateString(lang)}</time><span className="views">{p.views}</span></Link>)}</div>}
      <div className="pagination"><button className="ghost" disabled={page<=0} onClick={()=>changePage(page-1)}>← {t('previous')}</button><span>{t('page')} <strong>{page+1}</strong> / {Math.max(1,data.totalPages)}</span><button className="ghost" disabled={page+1>=data.totalPages} onClick={()=>changePage(page+1)}>{t('next')} →</button></div></>}
  </section>;
}
