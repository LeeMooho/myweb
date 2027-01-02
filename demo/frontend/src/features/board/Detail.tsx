import { useContext, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, send, type Post } from '../../shared/api';
import { useI18n } from '../../shared/i18n';
import { Auth } from '../../shared/auth';
import { ErrorBox, Loading } from '../../shared/feedback';
export function Detail() {
  const {id}=useParams(),{user}=useContext(Auth),{t,lang}=useI18n(),navigate=useNavigate();
  const [post,setPost]=useState<Post>(),[error,setError]=useState<unknown>(),[busy,setBusy]=useState(false);
  useEffect(()=>{let live=true;setPost(undefined);setError(undefined);
    api<Post>('/posts/'+id).then(p=>{if(live)setPost(p);}).catch(e=>{if(live)setError(e);});return ()=>{live=false;};
  },[id]);
  async function remove() {
    if(!post||!window.confirm(t('confirmDelete')))return;
    setBusy(true);setError(undefined);
    try {await api('/posts/'+id+'?version='+post.version,send('DELETE'));navigate('/board-list');}
    catch(e){setError(e);}finally{setBusy(false);}
  }
  return <section className="detail-page"><Link className="back-link" to="/board-list">← {t('back')}</Link><ErrorBox error={error}/>
    {!post&&!error?<Loading/>:post&&<><p className="eyebrow">COMMUNITY / STORY</p><h1>{post.title}</h1><div className="detail-meta"><span className="avatar">{post.author.displayName.slice(0,1)}</span><strong>{post.author.displayName}</strong><time>{new Date(post.createdAt).toLocaleString(lang)}</time><span>{t('views')} {post.views}</span></div>
    <div className="post-body">{post.content}</div>{post.attachments.length>0&&<section className="attachment-section"><h2>{t('attachments')} <span>{post.attachments.length}</span></h2><div className="attachment-grid">
      {post.attachments.map(f=><a className="attachment-card" key={f.id} href={f.downloadUrl} download><div className="attachment-preview">{f.previewUrl?<img src={f.previewUrl} alt={f.originalName}/>:<span>PDF ↓</span>}</div><strong>{f.originalName}</strong><small>{(f.size/1024).toFixed(1)} KB · ↓</small></a>)}</div></section>}
    {user?.id===post.author.id&&<div className="detail-actions"><Link className="button outline" to={'/board/'+id+'/edit'}>{t('edit')}</Link><button className="danger ghost" disabled={busy} onClick={remove}>{t('remove')}</button></div>}</>}
  </section>;
}
