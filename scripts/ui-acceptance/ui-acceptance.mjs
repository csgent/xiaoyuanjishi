import { chromium } from 'playwright-core';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const base = 'http://127.0.0.1:8080/loop';
const mysqlExe = path.join(root, 'mysql57', 'bin', 'mysql.exe');
const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe';
const OUT = path.join(root, 'target', 'ui-test');
const ITEM_HEX = '0xE789A9E59381';   // 物品（避免把中文作为命令行参数传给 mysql 客户端）
const REPORT_HEX = '0xE4B8BEE68AA5'; // 举报

let pass = 0;
let fail = 0;
const failures = [];

function check(name, condition, detail = '') {
  if (condition) {
    pass++;
    console.log('  OK   ' + name);
  } else {
    fail++;
    failures.push(name + (detail ? ' :: ' + detail : ''));
    console.log('  FAIL ' + name + (detail ? ' :: ' + detail : ''));
  }
  return condition;
}

function must(name, condition, detail = '') {
  if (!check(name, condition, detail)) {
    throw new Error('ASSERT FAILED: ' + name + (detail ? ' :: ' + detail : ''));
  }
}

function sql(query) {
  const r = spawnSync(mysqlExe, ['-uroot', '-proot', '--default-character-set=utf8mb4', 'campus_loop', '-N', '-B', '-e', query], {
    encoding: 'utf8',
    maxBuffer: 16 * 1024 * 1024,
    windowsHide: true
  });
  if (r.error) throw r.error;
  if (r.status !== 0) throw new Error('SQL failed (status=' + r.status + '): ' + query + '\n' + (r.stderr || ''));
  return (r.stdout || '').trim();
}

function scalar(query) {
  const s = sql(query);
  return s === '' ? '' : s.split(/\r?\n/)[0].trim();
}

function num(query) {
  const s = scalar(query);
  if (s === '') return NaN;
  return Number(s);
}

function row(query) {
  return scalar(query).split('\t');
}

function itemDesc(id) {
  return `oper_desc LIKE CONCAT('%', CONVERT(${ITEM_HEX} USING utf8mb4), '#${id}%')`;
}

function reportDesc(id) {
  return `oper_desc LIKE CONCAT('%', CONVERT(${REPORT_HEX} USING utf8mb4), '#${id}%')`;
}

function itemAuditCount(id, reason = '') {
  let w = `oper_type='ITEM_AUDIT' AND ${itemDesc(id)}`;
  if (reason) w += ` AND oper_desc LIKE '%${reason}%'`;
  return num(`SELECT COUNT(*) FROM t_oper_log WHERE ${w}`);
}

const state = {
  marker: 'QA_UI_' + Date.now(),
  itemIds: [],
  reportIds: [],
  adminId: 0,
  studentId: 0,
  reporterId: 0,
  adminCredit0: 0,
  studentCredit0: 0,
  reporterCredit0: 0
};

function cleanup() {
  console.log('\n-- 清理 UI 验收数据（' + state.marker + '） --');
  const ids = state.itemIds;
  const rids = state.reportIds;
  try {
    if (ids.length) {
      const idCsv = ids.join(',');
      const itemMsgCsv = ids.map((id) => `'AUDIT_ITEM_${id}'`).join(',');
      sql(`DELETE FROM t_message WHERE biz_no IN (${itemMsgCsv})`);
      const conds = ids.map((id) => itemDesc(id)).join(' OR ');
      sql(`DELETE FROM t_oper_log WHERE ${conds}`);
      sql(`DELETE FROM t_item_image WHERE item_id IN (${idCsv})`);
      sql(`DELETE FROM t_report WHERE target_id IN (${idCsv})`);
      sql(`DELETE FROM t_item WHERE id IN (${idCsv})`);
    }
    if (rids.length) {
      const reportMsgCsv = rids.map((id) => `'REPORT_${id}'`).join(',');
      sql(`DELETE FROM t_message WHERE user_id<>0 AND biz_no IN (${reportMsgCsv})`);
      sql(`DELETE FROM t_credit_log WHERE user_id=${state.studentId} AND biz_no IN (${reportMsgCsv})`);
      const conds = rids.map((id) => reportDesc(id)).join(' OR ');
      sql(`DELETE FROM t_oper_log WHERE ${conds}`);
      sql(`DELETE FROM t_report WHERE id IN (${rids.join(',')})`);
    }
    if (state.studentId) sql(`UPDATE t_user SET credit_score=${state.studentCredit0} WHERE id=${state.studentId}`);
    if (state.reporterId) sql(`UPDATE t_user SET credit_score=${state.reporterCredit0} WHERE id=${state.reporterId}`);
    if (state.adminId) sql(`UPDATE t_user SET credit_score=${state.adminCredit0} WHERE id=${state.adminId}`);
    console.log('  已清理测试物品/图片/举报/流水/消息，并恢复测试用户信用分。');
  } catch (e) {
    fail++;
    failures.push('cleanup: ' + e.message);
    console.error('  CLEANUP ERROR: ' + e.message);
  }
  if (ids.length) {
    check('清理后测试物品不存在', num(`SELECT COUNT(*) FROM t_item WHERE id IN (${ids.join(',')})`) === 0);
    check('清理后测试举报不存在', num(`SELECT COUNT(*) FROM t_report WHERE target_id IN (${ids.join(',')})`) === 0);
    check('清理后测试图片不存在', num(`SELECT COUNT(*) FROM t_item_image WHERE item_id IN (${ids.join(',')})`) === 0);
  }
  if (rids.length) {
    check('清理后测试信用流水不存在', num(`SELECT COUNT(*) FROM t_credit_log WHERE biz_no IN (${rids.map((id) => `'REPORT_${id}'`).join(',')})`) === 0);
  }
  if (state.studentId) check('清理后测试用户信用分恢复', num(`SELECT credit_score FROM t_user WHERE id=${state.studentId}`) === state.studentCredit0);
  if (state.adminId) check('管理员信用分全程未变', num(`SELECT credit_score FROM t_user WHERE id=${state.adminId}`) === state.adminCredit0);
}

async function waitLoaded(page) {
  await page.waitForFunction(() => {
    const loading = document.getElementById('loadingState');
    if (!loading || !loading.hidden) return false;
    return !document.getElementById('tableWrap').hidden
      || !document.getElementById('emptyState').hidden
      || !document.getElementById('errorState').hidden;
  }, null, { timeout: 20000 });
}

async function waitRowGone(page, id) {
  await page.waitForFunction((itemId) => {
    if (!document.getElementById('loadingState').hidden) return false;
    if (!document.getElementById('errorState').hidden) return false;
    const table = document.getElementById('tableWrap');
    const empty = document.getElementById('emptyState');
    if (table.hidden && empty.hidden) return false;
    return !document.querySelector('#pendingTbody tr[data-item-id="' + itemId + '"]');
  }, String(id), { timeout: 20000 });
}

async function waitFieldError(page, id, needle) {
  await page.waitForFunction(({ elementId, text }) => {
    const el = document.getElementById(elementId);
    return el && !el.hidden && el.textContent.includes(text);
  }, { elementId: id, text: needle }, { timeout: 15000 });
}

let browser = null;
let aborted = null;

try {
  console.log('== 管理端审核工作台 UI 验收（marker=' + state.marker + '） ==');

  // ---- 用户与基线 ----
  const admin = row("SELECT id, credit_score FROM t_user WHERE account='admin' LIMIT 1");
  const student = row("SELECT id, credit_score FROM t_user WHERE account='student01' LIMIT 1");
  const reporter = row("SELECT id, credit_score FROM t_user WHERE account='club01' LIMIT 1");
  must('admin 用户存在', admin.length === 2, JSON.stringify(admin));
  must('student01 用户存在', student.length === 2, JSON.stringify(student));
  must('club01 用户存在', reporter.length === 2, JSON.stringify(reporter));
  state.adminId = Number(admin[0]);
  state.adminCredit0 = Number(admin[1]);
  state.studentId = Number(student[0]);
  state.studentCredit0 = Number(student[1]);
  state.reporterId = Number(reporter[0]);
  state.reporterCredit0 = Number(reporter[1]);

  const violation0 = num(`SELECT COUNT(*) FROM t_credit_log WHERE user_id=${state.studentId} AND change_value<0`);

  // ---- 测试数据：提交时间早于所有现有待审，保证位于第一页最前 ----
  const minPending = scalar("SELECT DATE_FORMAT(MIN(created_at), '%Y-%m-%d %H:%i:%s') FROM t_item WHERE status=0 AND is_deleted=0");
  const timeBase = /^\d{4}-\d{2}-\d{2}/.test(minPending)
    ? `DATE_SUB('${minPending}', INTERVAL 1 DAY)`
    : 'DATE_SUB(NOW(), INTERVAL 1 DAY)';

  const specs = ['A', 'B', 'C', 'D', 'E', 'F', 'G'].map((key) => ({
    key,
    title: state.marker + '_' + key
  }));
  for (let i = 0; i < specs.length; i++) {
    const s = specs[i];
    const title = s.title;
    const ts = `DATE_ADD(${timeBase}, INTERVAL ${i} SECOND)`;
    sql(`INSERT INTO t_item (owner_id,title,category_id,condition_level,trade_mode,price,campus,status,cover_url,created_at,updated_at) VALUES (${state.studentId},'${title}',1,'LIKE_NEW','consign',12.50,'main',0,'static/img/cover-book.svg',${ts},${ts})`);
    const id = Number(scalar(`SELECT id FROM t_item WHERE title='${title}' ORDER BY id DESC LIMIT 1`));
    if (!id) throw new Error('failed to create fixture ' + title);
    s.id = id;
    state.itemIds.push(id);
    sql(`INSERT INTO t_item_image (item_id,img_url,sort_no) VALUES (${id},'static/img/cover-book.svg',0)`);
  }
  const [A, B, C, D, E, F, G] = specs;

  // E 的成立举报、F 的不成立举报
  const ridAccept = (() => {
    sql(`INSERT INTO t_report (reporter_id,target_type,target_id,reason,status) VALUES (${state.reporterId},'item',${E.id},'QA_UI report accept',0)`);
    const id = Number(scalar(`SELECT id FROM t_report WHERE target_id=${E.id} AND reporter_id=${state.reporterId} ORDER BY id DESC LIMIT 1`));
    if (!id) throw new Error('failed to create accept report');
    state.reportIds.push(id);
    return id;
  })();
  const ridDismiss = (() => {
    sql(`INSERT INTO t_report (reporter_id,target_type,target_id,reason,status) VALUES (${state.reporterId},'item',${F.id},'QA_UI report dismiss',0)`);
    const id = Number(scalar(`SELECT id FROM t_report WHERE target_id=${F.id} AND reporter_id=${state.reporterId} ORDER BY id DESC LIMIT 1`));
    if (!id) throw new Error('failed to create dismiss report');
    state.reportIds.push(id);
    return id;
  })();
  const pendingBefore = num('SELECT COUNT(*) FROM t_item WHERE status=0 AND is_deleted=0');
  console.log('  fixtures: ' + specs.map((s) => s.key + '=' + s.id).join(', ') + ' | reports=' + ridAccept + ',' + ridDismiss + ' | pending=' + pendingBefore);
  console.log('  baseline: student credit=' + state.studentCredit0 + ', violations=' + violation0 + ', admin credit=' + state.adminCredit0);

  // ---- 浏览器 ----
  browser = await chromium.launch({
    executablePath: EDGE,
    headless: true,
    args: ['--no-sandbox'],
    timeout: 30000
  });
  const context = await browser.newContext({ viewport: { width: 1440, height: 1000 }, locale: 'zh-CN' });
  const page = await context.newPage();
  const consoleErrors = [];
  const pageErrors = [];
  const badResponses = [];
  const requests = [];
  const isFavicon = (url) => !!url && url.endsWith('/favicon.ico');

  page.on('console', (msg) => {
    if (msg.type() !== 'error') return;
    const loc = msg.location();
    if (isFavicon(loc.url)) return;
    consoleErrors.push(msg.text() + ' @ ' + JSON.stringify(loc));
  });
  page.on('pageerror', (err) => pageErrors.push(err.message));
  page.on('response', (res) => {
    if (res.status() >= 400 && !isFavicon(res.url())) badResponses.push(res.status() + ' ' + res.url());
  });
  page.on('request', (req) => requests.push({ method: req.method(), url: req.url(), data: req.postData() }));
  const postCount = (part) => requests.filter((r) => r.method === 'POST' && r.url.includes(part)).length;

  // ---- 登录 ----
  console.log('\n-- 1. 页面入口、管理员登录与待审列表 --');
  await page.goto(base + '/admin', { waitUntil: 'domcontentloaded' });
  await page.waitForFunction(() => {
    const gate = document.getElementById('authGate');
    return gate && !gate.hidden;
  }, null, { timeout: 20000 });
  must('未登录时显示管理员登录门禁', await page.locator('#authGate').isVisible());
  must('页面标题正确', (await page.title()).includes('审核工作台'), await page.title());

  await page.fill('#loginAccount', 'admin');
  await page.fill('#loginPassword', '123456');
  await page.click('#loginBtn');
  await page.waitForSelector('#adminApp:not([hidden])', { timeout: 20000 });
  await waitLoaded(page);
  check('登录后进入审核工作台', await page.locator('#adminApp').isVisible());
  check('登录后显示管理员身份', (await page.locator('#adminUserName').textContent() || '').includes('管理员'));

  const rowIds = await page.locator('#pendingTbody tr').evaluateAll((rows) => rows.map((r) => r.getAttribute('data-item-id')));
  must('测试物品按提交时间升序位于待审列表最前', rowIds.slice(0, specs.length).join(',') === specs.map((s) => String(s.id)).join(','),
    'actual=' + rowIds.slice(0, specs.length).join(',') + ' expected=' + specs.map((s) => s.id).join(','));
  const firstRow = page.locator(`#pendingTbody tr[data-item-id="${A.id}"]`);
  check('待审列表显示标题', ((await firstRow.locator('.admin-item-title').textContent()) || '').trim() === A.title);
  check('待审列表显示发布人信用分', ((await firstRow.locator('.admin-credit').textContent()) || '').trim() === String(state.studentCredit0));
  check('待审列表显示历史违规次数', ((await firstRow.locator('.admin-violation').textContent()) || '').trim() === String(violation0));
  check('待审列表显示封面图元素', (await firstRow.locator('img.admin-thumb').count()) === 1);
  if ((await firstRow.locator('img.admin-thumb').count()) === 1) {
    // 等图片真正加载完成（刚渲染完表格时浏览器可能还在取封面）。
    const imgLoaded = await firstRow.locator('img.admin-thumb').evaluate((img) => {
      if (img.complete) return img.naturalWidth > 0;
      return new Promise((resolve) => {
        img.addEventListener('load', () => resolve(img.naturalWidth > 0), { once: true });
        img.addEventListener('error', () => resolve(false), { once: true });
      });
    });
    check('封面图加载成功', imgLoaded);
  }
  check('待审总数与数据库一致', Number((await page.locator('#statTotal').textContent()).trim()) === pendingBefore);
  await page.screenshot({ path: path.join(OUT, 'admin-workbench-ui.png'), fullPage: true });

  // ---- 批量通过：空理由 + 状态冲突整体回滚 ----
  console.log('\n-- 2. 批量通过：空理由校验与状态冲突整批回滚 --');
  for (const s of [A, B, C]) {
    await page.locator(`#pendingTbody .admin-row-check[data-item-id="${s.id}"]`).check();
  }
  await page.waitForFunction(() => document.getElementById('statSelected').textContent === '3');
  check('勾选 3 条后批量按钮可用', await page.locator('#batchApproveBtn').isEnabled());
  check('勾选 3 条后计数为 3', ((await page.locator('#batchCount').textContent()) || '').trim() === '3');

  await page.click('#batchApproveBtn');
  await page.waitForSelector('#approveDialog[open]', { timeout: 10000 });
  check('批量通过弹出确认框', await page.locator('#approveDialog').isVisible());
  check('批量通过弹窗标题正确', ((await page.locator('#approveDialogTitle').textContent()) || '').trim() === '批量通过审核');
  check('批量通过理由默认为非空', ((await page.inputValue('#approveReason')) || '').trim().length > 0);

  await page.fill('#approveReason', '   ');
  await page.click('#approveConfirmBtn');
  await waitFieldError(page, 'approveError', '审核理由不能为空');
  check('批量通过理由为空时前端拒绝提交', true);
  check('空理由批量通过不发送请求', postCount('/api/admin/items/batch-approve') === 0);
  check('空理由批量通过不改物品状态', num(`SELECT COUNT(*) FROM t_item WHERE id IN (${A.id},${B.id},${C.id}) AND status=0`) === 3);

  sql(`UPDATE t_item SET status=3 WHERE id=${C.id}`);
  await page.fill('#approveReason', 'UI batch conflict reason');
  const conflictListRefresh = page.waitForResponse((res) => res.request().method() === 'GET' && res.url().includes('/api/admin/items?'), { timeout: 20000 }).catch(() => null);
  await page.click('#approveConfirmBtn');
  await waitFieldError(page, 'approveError', '部分物品状态已变化，请刷新');
  check('批量通过部分状态已变化时显示指定提示', true);
  await conflictListRefresh;
  await waitRowGone(page, C.id);
  await page.waitForFunction(() => document.getElementById('statSelected').textContent === '2', null, { timeout: 10000 });
  check('冲突失败后列表刷新并移除已变化物品', (await page.locator(`#pendingTbody tr[data-item-id="${C.id}"]`).count()) === 0);
  check('冲突失败后仍保留 A 的勾选', await page.locator(`#pendingTbody .admin-row-check[data-item-id="${A.id}"]`).isChecked());
  check('冲突失败后仍保留 B 的勾选', await page.locator(`#pendingTbody .admin-row-check[data-item-id="${B.id}"]`).isChecked());
  check('状态冲突后 A 保持待审(0)', num(`SELECT status FROM t_item WHERE id=${A.id}`) === 0);
  check('状态冲突后 B 保持待审(0)', num(`SELECT status FROM t_item WHERE id=${B.id}`) === 0);
  check('状态冲突后 C 保持外部修改后的状态(3)', num(`SELECT status FROM t_item WHERE id=${C.id}`) === 3);
  check('冲突失败后 A 无审核流水', itemAuditCount(A.id) === 0);
  check('冲突失败后 B 无审核流水', itemAuditCount(B.id) === 0);
  check('冲突失败后 C 无审核流水', itemAuditCount(C.id) === 0);
  check('冲突回滚后管理员信用分不变', num(`SELECT credit_score FROM t_user WHERE id=${state.adminId}`) === state.adminCredit0);
  await page.screenshot({ path: path.join(OUT, 'admin-batch-conflict.png'), fullPage: true });
  await page.click('#approveDialog .admin-dialog__close');
  await page.waitForFunction(() => !document.getElementById('approveDialog').open, null, { timeout: 5000 });

  // ---- 批量通过成功 ----
  console.log('\n-- 3. 批量通过成功（沿用 A/B 勾选） --');
  check('冲突后批量按钮仍可用', await page.locator('#batchApproveBtn').isEnabled());
  await page.click('#batchApproveBtn');
  await page.waitForSelector('#approveDialog[open]', { timeout: 10000 });
  await page.fill('#approveReason', 'UI batch success reason');
  const beforeBatchPosts = postCount('/api/admin/items/batch-approve');
  await page.click('#approveConfirmBtn');
  await page.waitForFunction(() => document.getElementById('toastStack').textContent.includes('已通过 2 件物品'), null, { timeout: 15000 });
  check('批量通过成功提示正确', true);
  await waitRowGone(page, A.id);
  await waitRowGone(page, B.id);
  check('批量通过仅发送一次请求', postCount('/api/admin/items/batch-approve') === beforeBatchPosts + 1);
  check('批量通过后 A 状态为 1', num(`SELECT status FROM t_item WHERE id=${A.id}`) === 1);
  check('批量通过后 B 状态为 1', num(`SELECT status FROM t_item WHERE id=${B.id}`) === 1);
  check('批量通过后 A 的审核流水含理由', itemAuditCount(A.id, 'UI batch success reason') === 1);
  check('批量通过后 B 的审核流水含理由', itemAuditCount(B.id, 'UI batch success reason') === 1);
  check('批量通过后 A 不产生审核通知（通过不通知）', num(`SELECT COUNT(*) FROM t_message WHERE biz_no='AUDIT_ITEM_${A.id}'`) === 0);
  check('批量通过后 B 不产生审核通知（通过不通知）', num(`SELECT COUNT(*) FROM t_message WHERE biz_no='AUDIT_ITEM_${B.id}'`) === 0);
  check('批量通过后管理员信用分不变', num(`SELECT credit_score FROM t_user WHERE id=${state.adminId}`) === state.adminCredit0);

  // ---- 单条驳回（状态 4） ----
  console.log('\n-- 4. 单条驳回：空理由拦截、选择删除(4)并通知发布人 --');
  check('驳回前 D 仍在待审列表', (await page.locator(`#pendingTbody tr[data-item-id="${D.id}"]`).count()) === 1);
  await page.click(`#pendingTbody tr[data-item-id="${D.id}"] button[data-action="reject"]`);
  await page.waitForSelector('#rejectDialog[open]', { timeout: 10000 });
  check('驳回弹窗标题正确', ((await page.locator('#rejectDialogTitle').textContent()) || '').trim() === '驳回物品');
  check('驳回理由默认为空', ((await page.inputValue('#rejectReason')) || '').trim() === '');
  await page.click('#rejectConfirmBtn');
  await waitFieldError(page, 'rejectError', '驳回理由不能为空');
  check('驳回理由为空时前端拒绝提交', true);
  check('空理由驳回不发送请求', postCount('/api/admin/items/' + D.id + '/reject') === 0);
  check('空理由驳回不改物品状态', num(`SELECT status FROM t_item WHERE id=${D.id}`) === 0);

  await page.fill('#rejectReason', 'UI reject reason');
  await page.check('#rejectTarget4');
  await page.screenshot({ path: path.join(OUT, 'admin-reject-dialog.png'), fullPage: true });
  await page.click('#rejectConfirmBtn');
  await page.waitForFunction(() => document.getElementById('toastStack').textContent.includes('物品已删除'), null, { timeout: 15000 });
  await waitRowGone(page, D.id);
  await page.waitForFunction(() => !document.getElementById('rejectDialog').open, null, { timeout: 5000 });
  check('驳回成功提示包含状态 4 删除', true);
  check('驳回后 D 状态为 4（删除）', num(`SELECT status FROM t_item WHERE id=${D.id}`) === 4);
  check('驳回后 D 写入含理由的审核流水', itemAuditCount(D.id, 'UI reject reason') === 1);
  check('驳回后通知发布人且含理由', num(`SELECT COUNT(*) FROM t_message WHERE user_id=${state.studentId} AND biz_no='AUDIT_ITEM_${D.id}' AND content LIKE '%UI reject reason%'`) >= 1);
  check('驳回后管理员信用分不变', num(`SELECT credit_score FROM t_user WHERE id=${state.adminId}`) === state.adminCredit0);

  // ---- 单条通过 ----
  console.log('\n-- 5. 单条通过：空理由拦截并写入通过理由 --');
  await page.click(`#pendingTbody tr[data-item-id="${G.id}"] button[data-action="approve"]`);
  await page.waitForSelector('#approveDialog[open]', { timeout: 10000 });
  check('单条通过弹窗标题正确', ((await page.locator('#approveDialogTitle').textContent()) || '').trim() === '通过物品审核');
  await page.fill('#approveReason', '   ');
  await page.click('#approveConfirmBtn');
  await waitFieldError(page, 'approveError', '审核理由不能为空');
  check('单条通过理由为空时前端拒绝提交', true);
  check('空理由单条通过不发送请求', postCount('/api/admin/items/' + G.id + '/audit') === 0);
  await page.fill('#approveReason', 'UI single approve reason');
  await page.click('#approveConfirmBtn');
  await page.waitForFunction(() => document.getElementById('toastStack').textContent.includes('已通过该物品'), null, { timeout: 15000 });
  await waitRowGone(page, G.id);
  await page.waitForFunction(() => !document.getElementById('approveDialog').open, null, { timeout: 5000 });
  check('单条通过成功提示正确', true);
  check('单条通过后 G 状态为 1', num(`SELECT status FROM t_item WHERE id=${G.id}`) === 1);
  check('单条通过写入含理由的审核流水', itemAuditCount(G.id, 'UI single approve reason') === 1);
  check('单条通过不产生审核通知（通过不通知）', num(`SELECT COUNT(*) FROM t_message WHERE biz_no='AUDIT_ITEM_${G.id}'`) === 0);
  check('单条通过后管理员信用分不变', num(`SELECT credit_score FROM t_user WHERE id=${state.adminId}`) === state.adminCredit0);

  // ---- 举报处置：成立 ----
  console.log('\n-- 6. 举报处置：空理由拦截，举报成立扣 15 分并下架 --');
  await page.fill('#reportId', String(ridAccept));
  await page.fill('#reportReason', '   ');
  await page.click('#reportSubmitBtn');
  await waitFieldError(page, 'reportError', '处置理由不能为空');
  check('举报处置理由为空时前端拒绝提交', true);
  check('空理由举报处置不发送请求', postCount('/api/admin/reports/' + ridAccept + '/handle') === 0);
  check('空理由举报处置不改举报状态', num(`SELECT status FROM t_report WHERE id=${ridAccept}`) === 0);
  check('空理由举报处置不改物品状态', num(`SELECT status FROM t_item WHERE id=${E.id}`) === 0);
  check('空理由举报处置不扣发布人信用分', num(`SELECT credit_score FROM t_user WHERE id=${state.studentId}`) === state.studentCredit0);
  check('举报处置默认选择成立', await page.isChecked('input[name="reportAccepted"][value="true"]'));

  await page.fill('#reportReason', 'UI report accept reason');
  await page.click('#reportSubmitBtn');
  await page.waitForFunction(() => document.getElementById('toastStack').textContent.includes('举报已处置为成立：物品已下架，发布人已扣除 15 分'), null, { timeout: 15000 });
  await waitRowGone(page, E.id);
  check('举报成立成功提示正确', true);
  check('举报成立后表单已重置', (await page.inputValue('#reportId')).trim() === '' && (await page.inputValue('#reportReason')).trim() === '');
  const acceptReport = row(`SELECT status, IFNULL(handle_user,''), IFNULL(handle_remark,''), IFNULL(handled_at,'') FROM t_report WHERE id=${ridAccept}`);
  check('举报成立后举报状态为 1', acceptReport[0] === '1', JSON.stringify(acceptReport));
  check('举报成立后记录处置人 admin', acceptReport[1] === 'admin');
  check('举报成立后记录处置理由', acceptReport[2] === 'UI report accept reason');
  check('举报成立后记录处置时间', (acceptReport[3] || '').length > 0);
  check('举报成立后物品 E 被下架为状态 3', num(`SELECT status FROM t_item WHERE id=${E.id}`) === 3);
  check('举报成立后发布人扣 15 分', num(`SELECT credit_score FROM t_user WHERE id=${state.studentId}`) === state.studentCredit0 - 15);
  const creditLog = row(`SELECT change_value, after_value, IFNULL(rule_code,''), IFNULL(biz_no,'') FROM t_credit_log WHERE user_id=${state.studentId} AND biz_no='REPORT_${ridAccept}' ORDER BY id DESC LIMIT 1`);
  check('举报成立写扣 15 分信用流水', creditLog[0] === '-15' && creditLog[1] === String(state.studentCredit0 - 15) && creditLog[2] === 'REPORT_VALID' && creditLog[3] === 'REPORT_' + ridAccept, JSON.stringify(creditLog));
  check('举报成立写举报处置流水', num(`SELECT COUNT(*) FROM t_oper_log WHERE oper_type='REPORT_HANDLE' AND ${reportDesc(ridAccept)} AND oper_desc LIKE '%UI report accept reason%'`) === 1);
  check('举报成立写下架物品流水', num(`SELECT COUNT(*) FROM t_oper_log WHERE oper_type='ITEM_OFF_SHELF' AND ${itemDesc(E.id)} AND ${reportDesc(ridAccept)}`) === 1);
  check('举报成立不产生 REPORT_RESULT 消息（仅不成立通知举报人）', num(`SELECT COUNT(*) FROM t_message WHERE biz_no='REPORT_${ridAccept}'`) === 0);
  check('举报成立后管理员信用分不变', num(`SELECT credit_score FROM t_user WHERE id=${state.adminId}`) === state.adminCredit0);

  console.log('\n-- 7. 待审列表实时刷新信用分与违规次数 --');
  await page.waitForFunction(({ itemId, credit, violations }) => {
    const tr = document.querySelector('#pendingTbody tr[data-item-id="' + itemId + '"]');
    if (!tr) return false;
    return (tr.querySelector('.admin-credit')?.textContent || '').trim() === String(credit)
      && (tr.querySelector('.admin-violation')?.textContent || '').trim() === String(violations);
  }, { itemId: String(F.id), credit: String(state.studentCredit0 - 15), violations: String(violation0 + 1) }, { timeout: 15000 });
  check('举报成立后待审列表实时显示新的信用分与违规次数', true);

  // ---- 举报处置：不成立 ----
  console.log('\n-- 8. 举报处置：不成立关闭举报并通知举报人 --');
  await page.fill('#reportId', String(ridDismiss));
  await page.check('input[name="reportAccepted"][value="false"]');
  await page.fill('#reportReason', 'UI report dismiss reason');
  const dismissRefresh = page.waitForResponse((res) => res.request().method() === 'GET' && res.url().includes('/api/admin/items?'), { timeout: 20000 }).catch(() => null);
  await page.click('#reportSubmitBtn');
  await page.waitForFunction(() => document.getElementById('toastStack').textContent.includes('举报已处置为不成立：举报已关闭，举报人已收到通知'), null, { timeout: 15000 });
  await dismissRefresh;
  await waitLoaded(page);
  check('举报不成立成功提示正确', true);
  check('举报不成立后表单已重置', (await page.inputValue('#reportId')).trim() === '' && (await page.inputValue('#reportReason')).trim() === '');
  await page.waitForFunction((itemId) => !!document.querySelector('#pendingTbody tr[data-item-id="' + itemId + '"]'), String(F.id), { timeout: 10000 });
  check('举报不成立后物品 F 仍为待审并留在列表', true);
  const dismissReport = row(`SELECT status, IFNULL(handle_user,''), IFNULL(handle_remark,''), IFNULL(handled_at,'') FROM t_report WHERE id=${ridDismiss}`);
  check('举报不成立后举报状态为 2', dismissReport[0] === '2', JSON.stringify(dismissReport));
  check('举报不成立记录处置人 admin', dismissReport[1] === 'admin');
  check('举报不成立记录处置理由', dismissReport[2] === 'UI report dismiss reason');
  check('举报不成立记录处置时间', (dismissReport[3] || '').length > 0);
  check('举报不成立后物品 F 状态保持 0', num(`SELECT status FROM t_item WHERE id=${F.id}`) === 0);
  check('举报不成立不产生信用流水', num(`SELECT COUNT(*) FROM t_credit_log WHERE biz_no='REPORT_${ridDismiss}'`) === 0);
  check('举报不成立不改变发布人信用分', num(`SELECT credit_score FROM t_user WHERE id=${state.studentId}`) === state.studentCredit0 - 15);
  check('举报不成立不改变举报人信用分', num(`SELECT credit_score FROM t_user WHERE id=${state.reporterId}`) === state.reporterCredit0);
  check('举报不成立写举报处置流水', num(`SELECT COUNT(*) FROM t_oper_log WHERE oper_type='REPORT_HANDLE' AND ${reportDesc(ridDismiss)} AND oper_desc LIKE '%UI report dismiss reason%'`) === 1);
  check('举报不成立通知举报人且含理由', num(`SELECT COUNT(*) FROM t_message WHERE user_id=${state.reporterId} AND biz_no='REPORT_${ridDismiss}' AND content LIKE '%UI report dismiss reason%'`) >= 1);
  check('举报不成立后管理员信用分不变', num(`SELECT credit_score FROM t_user WHERE id=${state.adminId}`) === state.adminCredit0);
  check('管理员全程未产生信用流水', num(`SELECT COUNT(*) FROM t_credit_log WHERE user_id=${state.adminId} AND created_at >= NOW() - INTERVAL 1 HOUR`) === 0);

  console.log('\n-- 9. 最终页面状态与浏览器质量 --');
  check('待审总数与数据库最终一致', Number((await page.locator('#statTotal').textContent()).trim()) === num('SELECT COUNT(*) FROM t_item WHERE status=0 AND is_deleted=0'));
  check('无页面脚本异常', pageErrors.length === 0, JSON.stringify(pageErrors));
  check('无失败网络资源', badResponses.length === 0, JSON.stringify(badResponses));
  check('无非 favicon 控制台错误', consoleErrors.length === 0, JSON.stringify(consoleErrors));
  await page.screenshot({ path: path.join(OUT, 'admin-workbench-final.png'), fullPage: true });

  await page.click('#logoutBtn');
  await page.waitForFunction(() => !document.getElementById('authGate').hidden && document.getElementById('adminApp').hidden, null, { timeout: 10000 });
  check('退出登录后回到管理员登录门禁', await page.locator('#authGate').isVisible());

  console.log('\n== UI 验收结果：通过 ' + pass + ' 项，失败 ' + fail + ' 项 ==');
} catch (e) {
  aborted = e;
  console.error('\nUI 验收中止：' + e.message);
  console.error(e.stack);
} finally {
  if (browser) {
    try { await browser.close(); } catch (e) { console.error('browser close error: ' + e.message); }
  }
  cleanup();
  const summary = {
    marker: state.marker,
    passed: pass,
    failed: fail,
    failures,
    aborted: aborted ? aborted.message : null,
    finishedAt: new Date().toISOString()
  };
  try {
    fs.mkdirSync(OUT, { recursive: true });
    fs.writeFileSync(path.join(OUT, 'ui-acceptance-result.json'), JSON.stringify(summary, null, 2));
  } catch (e) {
    console.error('write summary failed: ' + e.message);
  }
  if (aborted || fail > 0) process.exitCode = 1;
}
