import { chromium } from 'playwright-core';

const base = 'http://127.0.0.1:8080/loop';
const browser = await chromium.launch({
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  headless: true,
  args: ['--no-sandbox']
});
const context = await browser.newContext({ viewport: { width: 1440, height: 1000 } });
const page = await context.newPage();
const consoleErrors = [];
const badResponses = [];
page.on('console', (msg) => { if (msg.type() === 'error') consoleErrors.push(msg.text() + ' @ ' + JSON.stringify(msg.location())); });
page.on('pageerror', (err) => consoleErrors.push('pageerror: ' + err.message));
page.on('response', (res) => { if (res.status() >= 400) badResponses.push(res.status() + ' ' + res.url()); });
page.on('requestfailed', (req) => console.log('requestfailed ' + req.url() + ' ' + JSON.stringify(req.failure())));

await page.goto(base + '/admin', { waitUntil: 'domcontentloaded' });
await page.waitForFunction(() => {
  const gate = document.getElementById('authGate');
  return gate && !gate.hidden;
}, null, { timeout: 15000 });
console.log('title=' + await page.title());
console.log('initialAuthGateVisible=' + await page.locator('#authGate').isVisible());

await page.fill('#loginAccount', 'admin');
await page.fill('#loginPassword', '123456');
await page.click('#loginBtn');
await page.waitForSelector('#adminApp:not([hidden])', { timeout: 15000 });
await page.waitForFunction(() => {
  const loading = document.getElementById('loadingState');
  return loading && loading.hidden && (
    !document.getElementById('tableWrap').hidden ||
    !document.getElementById('emptyState').hidden ||
    !document.getElementById('errorState').hidden);
}, null, { timeout: 20000 });
await page.waitForTimeout(400);

const state = await page.evaluate(() => {
  const rows = Array.from(document.querySelectorAll('#pendingTbody tr')).map((tr) => ({
    id: tr.getAttribute('data-item-id'),
    title: tr.querySelector('.admin-item-title')?.textContent,
    createdAt: tr.querySelector('.admin-time')?.textContent,
    credit: tr.querySelector('.admin-credit')?.textContent,
    violations: tr.querySelector('.admin-violation')?.textContent,
    cover: tr.querySelector('.admin-thumb')?.getAttribute('src') || null
  }));
  return {
    total: document.getElementById('statTotal')?.textContent,
    pages: document.getElementById('statPages')?.textContent,
    pageNum: document.getElementById('statPage')?.textContent,
    rows,
    userName: document.getElementById('adminUserName')?.textContent,
    authHidden: document.getElementById('authGate').hidden,
    errorText: document.getElementById('errorState').hidden ? null : document.getElementById('loadErrorText').textContent,
    adminCssLoaded: Array.from(document.styleSheets).some(s => (s.href || '').includes('/static/css/admin.css')),
    dialogs: Array.from(document.querySelectorAll('dialog')).map(d => d.id)
  };
});
console.log(JSON.stringify(state, null, 2));
await page.screenshot({ path: 'target/ui-test/admin-workbench.png', fullPage: true });
console.log('consoleErrors=' + JSON.stringify(consoleErrors));
console.log('badResponses=' + JSON.stringify(badResponses));
await browser.close();
if (state.rows.length === 0) process.exitCode = 2;
if (consoleErrors.length || badResponses.length || state.errorText) process.exitCode = 3;
