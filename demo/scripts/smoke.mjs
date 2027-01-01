// Node 22+, or: docker compose --profile test run --rm smoke
import assert from 'node:assert/strict';
const base=process.env.BASE_URL??'http://localhost:8088';
const mail=process.env.MAIL_URL??'http://localhost:8025';
class Client {
  cookie='';token=null;
  async request(path,{method='GET',body,expected=200}={}) {
    if(method!=='GET'&&!this.token) this.token=await this.request('/auth/csrf');
    const headers={};
    if(this.cookie) headers.Cookie=this.cookie;
    if(method!=='GET')headers[this.token.headerName]=this.token.token;
    if(body!==undefined && !(body instanceof FormData)){headers['Content-Type']='application/json';body=JSON.stringify(body);}
    const r=await fetch(base+'/api/v1'+path,{method,headers,body});
    for(const cookie of r.headers.getSetCookie())if(cookie.startsWith('JSESSIONID='))this.cookie=cookie.split(';')[0];
    const raw=await r.text();
    assert.equal(r.status,expected,method+' '+path+': '+raw.slice(0,400));
    if(path==='/auth/login'||path==='/auth/logout')this.token=null;
    return raw?JSON.parse(raw):null;
  }
}
const suffix=Date.now().toString(36),a=new Client(),b=new Client(),anonymous=new Client();
const password='SmokeTest1!';
async function register(client,name) {
  const data={username:name+suffix,password,displayName:name,email:name+suffix+'@example.com'};
  await client.request('/auth/signup',{method:'POST',body:data,expected:201});
  await client.request('/auth/login',{method:'POST',body:{username:data.username,password}});
  return data;
}
await anonymous.request('/health');
const account=await register(a,'alice');
await register(b,'bob');
assert.equal((await a.request('/me')).username,account.username);
const withoutCsrf=await fetch(base+'/api/v1/posts',{method:'POST',headers:{Cookie:a.cookie,'Content-Type':'application/json'},body:'{}'});
assert.equal(withoutCsrf.status,403);
await anonymous.request('/posts',{method:'POST',body:{},expected:401});
const png=Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lYQAAAAASUVORK5CYII=','base64');
const form=new FormData();form.append('file',new Blob([png],{type:'image/png'}),'test.png');
const file=await a.request('/uploads',{method:'POST',body:form,expected:201});
assert.equal((await fetch(base+file.downloadUrl)).status,404);
await b.request('/posts',{method:'POST',body:{title:'forbidden',content:'x',attachmentIds:[file.id]},expected:403});
let post=await a.request('/posts',{method:'POST',body:{title:'검증 '+suffix,content:'한국어 본문\nEnglish 日本語',attachmentIds:[file.id]},expected:201});
const query=await anonymous.request('/posts?field=title&q='+encodeURIComponent(suffix));
assert.equal(query.totalElements,1);
const downloaded=await fetch(base+file.downloadUrl);
assert.equal(downloaded.status,200);
assert.deepEqual(Buffer.from(await downloaded.arrayBuffer()),png);
await b.request('/posts/'+post.id,{method:'PATCH',body:{title:'bad',content:'bad',version:0,attachmentIds:[]},expected:403});
const replacementForm=new FormData();replacementForm.append('file',new Blob([png],{type:'image/png'}),'test.png');
const replacement=await a.request('/uploads',{method:'POST',body:replacementForm,expected:201});
assert.notEqual(file.id,replacement.id);
post=await a.request('/posts/'+post.id,{method:'PATCH',body:{title:'수정 '+suffix,content:'updated',version:0,attachmentIds:[replacement.id]}});
assert.equal(post.version,1);
assert.equal((await fetch(base+file.downloadUrl)).status,404);
const replaced=await fetch(base+replacement.downloadUrl);
assert.equal(replaced.status,200);
assert.deepEqual(Buffer.from(await replaced.arrayBuffer()),png);
await a.request('/posts/'+post.id,{method:'PATCH',body:{title:'stale',content:'x',version:0,attachmentIds:[]},expected:409});
await a.request('/posts/'+post.id+'?version=1',{method:'DELETE',expected:204});
assert.equal((await fetch(base+file.downloadUrl)).status,404);
assert.equal((await fetch(base+replacement.downloadUrl)).status,404);
await a.request('/auth/logout',{method:'POST',expected:204});
await a.request('/me',{expected:401});
let delivered=false;
for(let i=0;i<12;i++){
  const response=await fetch(mail+'/api/v1/search?query='+encodeURIComponent('to:'+account.email));
  assert.equal(response.status,200);
  const messages=await response.json();
  if(messages.total>0){delivered=true;break;}
  await new Promise(resolve=>setTimeout(resolve,1000));
}
assert.ok(delivered,'Welcome message was not found in Mailpit');
console.log('PASS: health, signup, login, session, CSRF enforcement, upload, file bytes, ownership, search, same-name file replacement, edit conflict, deletion, logout, welcome email.');
console.log('Two smoke-test users remain in this isolated database; their posts and attachments were deleted.');
