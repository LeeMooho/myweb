import { useContext, useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, send, type Post, type FileInfo } from '../../shared/api';
import { useI18n } from '../../shared/i18n';
import { Auth } from '../../shared/auth';
import { ErrorBox, Loading } from '../../shared/feedback';
type Picked = {key:string; existing?:FileInfo; file?:File; url?:string};
export function Editor() {
  const {id}=useParams(),{user}=useContext(Auth),{t}=useI18n(),navigate=useNavigate();
  const [post,setPost]=useState<Post>(),[title,setTitle]=useState(''),[content,setContent]=useState('');
  const [picked,setPicked]=useState<Picked[]>([]),[error,setError]=useState<unknown>(),[busy,setBusy]=useState(false),[ready,setReady]=useState(!id);
  const uploaded=useRef(new Map<string,string>()),urls=useRef<string[]>([]);
  useEffect(()=>()=>{urls.current.forEach(URL.revokeObjectURL);},[]);
  useEffect(()=>{let live=true;setPost(undefined);setTitle('');setContent('');setPicked([]);setReady(!id);setError(undefined);uploaded.current.clear();
    if(id)api<Post>('/posts/'+id).then(p=>{if(live){setPost(p);setTitle(p.title);setContent(p.content);setPicked(p.attachments.map(f=>({key:f.id,existing:f})));setReady(true);}}).catch(e=>{if(live)setError(e);});
    return()=>{live=false;};
  },[id]);
  function choose(files:FileList|null, replace?:string) {
    if(!files)return;
    setError(undefined);const incoming=Array.from(files);
    if(picked.length-(replace?1:0)+incoming.length>5){setError(new Error('attachmentLimit'));return;}
    if(incoming.some(f=>f.size===0||f.size>10*1024*1024)){setError(new Error('FILE_TOO_LARGE'));return;}
    if(incoming.some(f=>!['image/png','image/jpeg','image/gif','application/pdf'].includes(f.type))){setError(new Error('FILE_TYPE_UNSUPPORTED'));return;}
    const added=incoming.map(file=>{const url=file.type.startsWith('image/')?URL.createObjectURL(file):undefined;
      if(url)urls.current.push(url);return {key:crypto.randomUUID(),file,url};});
    setPicked(previous=>[...previous.filter(f=>f.key!==replace),...added]);
  }
  async function save(event:FormEvent) {
    event.preventDefault();setBusy(true);setError(undefined);
    try {
      const attachmentIds:string[]=[];
      for(const item of picked) {
        if(item.existing){attachmentIds.push(item.existing.id);continue;}
        let uploadedId=uploaded.current.get(item.key);
        if(!uploadedId){
          const form=new FormData();form.append('file',item.file!);
          uploadedId=(await api<FileInfo>('/uploads',{method:'POST',body:form})).id;
          uploaded.current.set(item.key,uploadedId);
        }
        attachmentIds.push(uploadedId);
      }
      const saved=await api<Post>('/posts'+(id?'/'+id:''),send(id?'PATCH':'POST',{title,content,version:post?.version,attachmentIds}));
      navigate('/board/'+saved.id);
    } catch(e){setError(e);}finally{setBusy(false);}
  }
  if(post&&post.author.id!==user?.id)return <ErrorBox error={new Error('FORBIDDEN')}/>;
  if(!ready)return error?<ErrorBox error={error}/>:<Loading/>;
  return <section className="editor-page"><Link className="back-link" to={id?'/board/'+id:'/board-list'}>← {t('back')}</Link><p className="eyebrow">{id?'EDIT STORY':'NEW STORY'}</p><h1>{t(id?'editTitle':'writing')}</h1><ErrorBox error={error}/>
    <form onSubmit={save}><fieldset disabled={busy}><label>{t('title')}<input className="title-input" value={title} onChange={e=>setTitle(e.target.value)} placeholder={t('titlePlaceholder')} required maxLength={1000}/></label>
      <label>{t('content')}<textarea value={content} onChange={e=>setContent(e.target.value)} placeholder={t('contentPlaceholder')} required maxLength={20000} rows={12}/></label>
      <div className="file-heading"><h2>{t('attachments')} <span>{picked.length}/5</span></h2><label className="file-button button outline">＋ {t('addFiles')}<input type="file" accept="image/png,image/jpeg,image/gif,application/pdf" multiple onChange={e=>{choose(e.target.files);e.target.value='';}}/></label></div>
      <p className="hint">{t('fileHint')}</p><div className="attachment-grid">{picked.map(f=><div className="attachment-card" key={f.key}><div className="attachment-preview">{(f.url||f.existing?.previewUrl)?<img src={f.url||f.existing!.previewUrl!} alt={f.file?.name??f.existing?.originalName}/>:<span>PDF</span>}</div><strong>{f.file?.name??f.existing?.originalName}</strong><div className="file-actions"><label className="file-button text-link">{t('replace')}<input type="file" accept="image/png,image/jpeg,image/gif,application/pdf" onChange={e=>choose(e.target.files,f.key)}/></label><button type="button" className="ghost danger small" onClick={()=>setPicked(v=>v.filter(p=>p.key!==f.key))}>{t('remove')}</button></div></div>)}</div>
      <div className="editor-actions"><Link className="button ghost" to={id?'/board/'+id:'/board-list'}>{t('cancel')}</Link><button className="dark" type="submit">{busy?t('saving'):t('save')} ↗</button></div>
    </fieldset></form></section>;
}
