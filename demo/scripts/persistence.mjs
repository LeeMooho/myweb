// Paired probe: node scripts/persistence.mjs create|check
// Test-only state is saved locally. Never changes the original application.
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
const base=process.env.BASE_URL??'http://localhost:8088';
const stateFile=new URL('./.persistence-state.json',import.meta.url);
if(process.argv[2]==='create'){
  let cookie='',token;
  async function call(path,body){
    const r=await fetch(base+'/api/v1'+path,{method:body?'POST':'GET',
      headers:{Cookie:cookie,...(body?{[token.headerName]:token.token}:{}),...(body&&!(body instanceof FormData)?{'Content-Type':'application/json'}:{})},
      body:body instanceof FormData?body:body?JSON.stringify(body):undefined});
    for(const c of r.headers.getSetCookie())if(c.startsWith('JSESSIONID='))cookie=c.split(';')[0];
    assert.ok(r.ok,await r.clone().text());return r.json();
  }
  token=await call('/auth/csrf');
  const username='persist'+Date.now().toString(36);
  await call('/auth/signup',{username,password:'PersistTest1!',displayName:'Persistence test',email:username+'@example.com'});
  await call('/auth/login',{username,password:'PersistTest1!'});token=await call('/auth/csrf');
  const bytes=Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lYQAAAAASUVORK5CYII=','base64');
  const form=new FormData();form.append('file',new Blob([bytes],{type:'image/png'}),'persistent.png');
  const file=await call('/uploads',form);
  const post=await call('/posts',{title:'Persistence probe',content:'Keep across compose down/up',attachmentIds:[file.id]});
  await fs.writeFile(stateFile,JSON.stringify({id:post.id,fileUrl:file.downloadUrl,base64:bytes.toString('base64')}));console.log('Created persistence probe:',post.id);
}else{
  const {id,fileUrl,base64}=JSON.parse(await fs.readFile(stateFile,'utf8'));
  const r=await fetch(base+'/api/v1/posts/'+id);assert.equal(r.status,200);
  assert.equal((await r.json()).title,'Persistence probe');
  const file=await fetch(base+fileUrl);assert.equal(file.status,200);
  assert.equal(Buffer.from(await file.arrayBuffer()).toString('base64'),base64);
  console.log('PASS: post and exact attachment bytes survived container recreation.');
}
