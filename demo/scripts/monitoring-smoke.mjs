import assert from 'node:assert/strict';
const auth='Basic '+Buffer.from((process.env.GRAFANA_USER??'admin')+':'+(process.env.GRAFANA_PASSWORD??'local-grafana-password')).toString('base64');
async function json(url,options={}) {const r=await fetch(url,options);assert.equal(r.status,200,url);return r.json();}
for(const path of ['/actuator/prometheus','/stub_status']) assert.equal((await fetch('http://web'+path)).status,404);
const headers=(await fetch('http://web/')).headers;
assert.equal(headers.get('x-content-type-options'),'nosniff');
assert.ok(headers.get('content-security-policy')?.includes("frame-ancestors 'none'"));
assert.notEqual((await fetch('http://api:8080/actuator/prometheus')).status,200);
assert.equal((await fetch('http://api:8081/actuator/prometheus')).status,200);
assert.equal((await fetch('http://grafana:3000/api/dashboards/uid/myweb-overview')).status,401);
for(let i=0;i<10;i++) await fetch('http://web/api/v1/posts');
let targets;
for(let i=0;i<18;i++){
 targets=(await json('http://prometheus:9090/api/v1/targets')).data.activeTargets;
 if(targets.length===3&&targets.every(t=>t.health==='up'))break;
 await new Promise(r=>setTimeout(r,5000));
}
assert.equal(targets.length,3);assert.ok(targets.every(t=>t.health==='up'),JSON.stringify(targets.map(t=>[t.labels,t.lastError])));
for(const metric of ['myweb_database_up','myweb_storage_up','myweb_jobs_queued','nginx_up','http_server_requests_seconds_count']){
 const result=(await json('http://prometheus:9090/api/v1/query?query='+encodeURIComponent(metric))).data.result;
 assert.ok(result.length>0,'missing '+metric);
 assert.ok(result.every(r=>r.value[1]!=='NaN'),'uninitialized '+metric);
}
const rules=(await json('http://prometheus:9090/api/v1/rules')).data.groups.flatMap(g=>g.rules);
assert.equal(rules.length,7);assert.ok(rules.every(r=>r.health==='ok'));
const dashboard=(await json('http://grafana:3000/api/dashboards/uid/myweb-overview',{headers:{Authorization:auth}})).dashboard;
assert.equal(dashboard.panels.length,12);
for(const panel of dashboard.panels){
 const result=await json('http://prometheus:9090/api/v1/query?query='+encodeURIComponent(panel.targets[0].expr));
 assert.equal(result.status,'success');
}
console.log('PASS: private management endpoints, Nginx security headers, three healthy scrape targets, custom metrics, seven rules, Grafana authentication and twelve provisioned panels.');
