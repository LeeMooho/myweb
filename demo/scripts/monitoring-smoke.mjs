import assert from 'node:assert/strict';
import {setTimeout as sleep} from 'node:timers/promises';

const auth = 'Basic ' + Buffer.from((process.env.GRAFANA_USER ?? 'admin') + ':' +
  (process.env.GRAFANA_PASSWORD ?? 'local-grafana-password')).toString('base64');
const dashboardUrl = 'http://grafana:3000/api/dashboards/uid/myweb-overview';
const prometheus = 'http://prometheus:9090/api/v1/';
async function json(url, options = {}) {
  const response = await fetch(url, options);
  assert.equal(response.status, 200, url);
  return response.json();
}
async function query(expr) {
  const result = await json(prometheus + 'query?query=' + encodeURIComponent(expr));
  assert.equal(result.status, 'success', expr);
  return result.data.result;
}

for (const path of ['/metrics', '/metrics/', '/actuator/prometheus', '/stub_status', '/assets/missing.js']) {
  assert.equal((await fetch('http://web' + path)).status, 404, path);
}
const home = await fetch('http://web/');
assert.equal(home.status, 200);
assert.equal(home.headers.get('x-content-type-options'), 'nosniff');
assert.ok(home.headers.get('content-security-policy')?.includes("frame-ancestors 'none'"));
assert.equal(await (await fetch('http://web/posts/example')).text(), await home.text());
assert.equal((await fetch('http://web:9180/config/')).status, 404);
assert.notEqual((await fetch('http://api:8080/actuator/prometheus')).status, 200);
assert.equal((await fetch('http://api:8081/actuator/prometheus')).status, 200);
assert.equal((await fetch(dashboardUrl)).status, 401);
for (let i = 0; i < 10; i++) await json('http://web/api/v1/posts');
const metrics = await fetch('http://web:9180/metrics');
assert.equal(metrics.status, 200);
assert.match(await metrics.text(), /^caddy_http_requests_total\{/m);

// Wait for two scrapes for rate(), and for the application's first scheduled probes.
const caddy = '{job="caddy",server="web",handler="subroute"}';
const ready = [
  'myweb_database_up == 1', 'myweb_storage_up == 1', 'myweb_jobs_queued >= 0',
  'http_server_requests_seconds_count', 'caddy_http_requests_in_flight' + caddy,
  'rate(caddy_http_requests_total' + caddy + '[5m])'
];
let targets, missing;
for (let i = 0; i < 20; i++) {
  targets = (await json(prometheus + 'targets')).data.activeTargets;
  missing = [];
  for (const expr of ready) {
    const rows = await query(expr);
    if (!rows.some(row => Number.isFinite(Number(row.value[1])))) missing.push(expr);
  }
  if (targets.length === 3 && targets.every(t => t.health === 'up') && !missing.length) break;
  await sleep(5000);
}
assert.deepEqual(targets.map(t => t.labels.job).sort(), ['api', 'caddy', 'prometheus']);
assert.ok(targets.every(t => t.health === 'up'), JSON.stringify(targets.map(t => [t.labels, t.lastError])));
assert.equal(targets.find(t => t.labels.job === 'caddy').scrapeUrl, 'http://web:9180/metrics');
assert.deepEqual(missing, []);

const rules = (await json(prometheus + 'rules')).data.groups.flatMap(g => g.rules);
assert.equal(rules.length, 7);
assert.ok(rules.some(r => r.name === 'CaddyDown'));
assert.ok(rules.every(r => r.health === 'ok'));
const dashboard = (await json(dashboardUrl, {headers: {Authorization: auth}})).dashboard;
assert.equal(dashboard.panels.length, 12);
for (const panel of dashboard.panels) {
  for (const target of panel.targets) {
    // Exercise Grafana's configured datasource, including its Docker network path.
    const proxy = 'http://grafana:3000/api/datasources/proxy/uid/' + panel.datasource.uid;
    const result = await json(proxy + '/api/v1/query?query=' + encodeURIComponent(target.expr),
      {headers: {Authorization: auth}});
    assert.equal(result.status, 'success', panel.title);
    const rows = result.data.result;
    if ([11, 12].includes(panel.id)) {
      assert.equal(rows.length, 1, panel.title);
      assert.ok(Number.isFinite(Number(rows[0].value[1])), panel.title);
    }
  }
}
console.log('PASS: Caddy routes, private metrics, three healthy targets, seven rules and twelve Grafana panels.');
