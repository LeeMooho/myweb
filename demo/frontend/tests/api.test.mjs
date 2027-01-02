import { test, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { api, clearCsrf, ApiError, send } from '../src/shared/api.ts';
const originalFetch=globalThis.fetch;
afterEach(()=>{globalThis.fetch=originalFetch;clearCsrf();});
const response=(body,status=200)=>new Response(JSON.stringify(body),{status,headers:{'Content-Type':'application/json'}});

test('a session mutation sends the current CSRF token and refreshes after login',async()=>{
  const calls=[];
  let generation=0;
  globalThis.fetch=async(url,options={})=>{
    calls.push({url,options});
    return url.endsWith('/auth/csrf')
      ?response({headerName:'X-CSRF-TOKEN',token:'token-'+(++generation)})
      :response({ok:true});
  };
  await api('/auth/login',send('POST',{username:'tester',password:'Example1!'}));
  assert.equal(new Headers(calls[1].options.headers).get('X-CSRF-TOKEN'),'token-1');
  assert.equal(calls[1].options.credentials,'same-origin');
  clearCsrf();
  await api('/posts',send('POST',{title:'hello'}));
  assert.equal(new Headers(calls[3].options.headers).get('X-CSRF-TOKEN'),'token-2');
});
test('multipart leaves the boundary to fetch and still includes CSRF',async()=>{
  let upload;
  globalThis.fetch=async(url,options={})=>{
    if(url.endsWith('/auth/csrf'))return response({headerName:'X-CSRF-TOKEN',token:'csrf'});
    upload=options;return response({id:'file'});
  };
  const data=new FormData();data.append('file',new Blob(['hello']),'example.txt');
  await api('/uploads',{method:'POST',body:data});
  assert.equal(new Headers(upload.headers).get('Content-Type'),null);
  assert.equal(new Headers(upload.headers).get('X-CSRF-TOKEN'),'csrf');
  assert.equal(upload.body,data);
});
test('HTML proxy rate-limit errors become a user-facing API error',async()=>{
  globalThis.fetch=async()=>new Response('<html>429 Too Many Requests</html>',{status:429});
  await assert.rejects(api('/posts'),e=>e instanceof ApiError&&e.code==='RATE_LIMITED'&&e.status===429);
});
test('failed mutations are never silently replayed and expired CSRF is discarded',async()=>{
  let tokens=0,mutations=0;
  globalThis.fetch=async(url)=>{
    if(url.endsWith('/auth/csrf')){tokens++;return response({headerName:'X-CSRF-TOKEN',token:String(tokens)});}
    mutations++;return response({code:'FORBIDDEN'},403);
  };
  await assert.rejects(api('/posts',send('POST',{})),e=>e.code==='FORBIDDEN');
  assert.equal(mutations,1);
  await assert.rejects(api('/posts',send('POST',{})));
  assert.equal(tokens,2);
});
