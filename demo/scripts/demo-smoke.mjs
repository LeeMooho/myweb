import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { createHash } from 'node:crypto';
const base=process.env.BASE_URL??'http://web';
const password=process.env.DEMO_PASSWORD??'DemoPass123!';
const users=['demo','demo_writer','demo_reader'];
const list=await (await fetch(base+'/api/v1/posts?size=100')).json();
const posts=list.items.filter(p=>users.includes(p.author.username));
assert.equal(posts.length,6,'six sample posts without duplicates');
for(const username of users) {
  const csrfResponse=await fetch(base+'/api/v1/auth/csrf');
  let cookie=csrfResponse.headers.getSetCookie().map(v=>v.split(';')[0]).join('; ');
  const csrf=await csrfResponse.json();
  const login=await fetch(base+'/api/v1/auth/login',{
    method:'POST',headers:{Cookie:cookie,[csrf.headerName]:csrf.token,'Content-Type':'application/json'},
    body:JSON.stringify({username,password})
  });
  assert.equal(login.status,200,'login '+username);
  cookie=login.headers.getSetCookie().map(v=>v.split(';')[0]).join('; ')||cookie;
  const me=await fetch(base+'/api/v1/me',{headers:{Cookie:cookie}});
  assert.equal(me.status,200);
  assert.equal((await me.json()).username,username);
  assert.equal(posts.filter(p=>p.author.username===username).length,2);
}
for(const item of posts) {
  const post=await (await fetch(base+'/api/v1/posts/'+item.id)).json();
  assert.ok(post.content.length>60);
  assert.equal(post.attachments.length,1);
  const file=post.attachments[0];
  assert.ok(['coffee.png','chelsea.png'].includes(file.originalName));
  const expected=await readFile('/demo-images/'+file.originalName);
  for(const url of [file.previewUrl,file.downloadUrl]) {
    const response=await fetch(base+url);
    assert.equal(response.status,200);
    assert.ok(response.headers.get('content-type').startsWith('image/png'));
    assert.deepEqual(Buffer.from(await response.arrayBuffer()),expected);
  }
}
const search=await (await fetch(base+'/api/v1/posts?field=title&q='+encodeURIComponent('커피'))).json();
assert.ok(search.totalElements>=2);
const snapshot=posts.map(p=>({id:p.id,title:p.title,author:p.author.username})).sort((a,b)=>a.id.localeCompare(b.id));
console.log('PASS: 3 logins, 6 posts, search, 12 exact photo previews/downloads.');
console.log('Seed identity SHA256: '+createHash('sha256').update(JSON.stringify(snapshot)).digest('hex'));
