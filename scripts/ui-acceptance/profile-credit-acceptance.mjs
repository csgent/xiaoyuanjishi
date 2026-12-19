import { chromium } from 'playwright-core';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = process.cwd();
const base = process.env.LOOP_BASE_URL || 'http://127.0.0.1:8080/loop';
const mysqlExe = path.join(root, 'mysql57', 'bin', 'mysql.exe');
const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe';
const OUT = fileURLToPath(new URL('../../target/ui-test/', import.meta.url));
const WAIT = 30000;

let pass = 0;
let fail = 0;
const failures = [];
let browser = null;

async function newContext(options) {
  const context = await browser.newContext(options);
  // 站点根路径没有 favicon，Chrome 会自动请求本站根路径；与资料页验收无关，用空响应消除控制台噪声。
  await context.route('**/favicon.ico', (route) => route.fulfill({status: 204, body: ''}));
  return context;
}

function check(name, condition, detail = '') {
  if (condition) {
    pass += 1;
    console.log('  OK   ' + name);
  } else {
    fail += 1;
    failures.push(name + (detail ? ' :: ' + detail : ''));
    console.log('  FAIL ' + name + (detail ? ' :: ' + detail : ''));
  }
  return Boolean(condition);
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

const state = {
  uncertAccount: 'e2e_uncert_' + Date.now().toString(36).slice(-8),
  uncertId: 0,
  original: null,
  context: null
};

function watchPage(page, bucket) {
  page.on('pageerror', (error) => bucket.pageErrors.push('pageerror: ' + error.message));
  page.on('console', (message) => {
    if (message.type() === 'error') bucket.consoleErrors.push(message.text());
  });
}

async function apiJson(request, method, relativeUrl, data) {
  const response = await request.fetch(base + relativeUrl, {
    method,
    data,
    headers: {Accept: 'application/json'}
  });
  const status = response.status();
  const text = await response.text();
  let body;
  try {
    body = JSON.parse(text);
  } catch (error) {
    throw new Error(method + ' ' + relativeUrl + ' 非 JSON 响应（HTTP ' + status + '）: ' + text.slice(0, 200));
  }
  return {status, body};
}

async function login(context, account) {
  const result = await apiJson(context.request, 'POST', '/api/auth/login', {account, password: '123456'});
  if (!check('登录 ' + account + ' 成功', result.status === 200 && result.body.code === 0, JSON.stringify(result.body))) {
    throw new Error('login failed: ' + account);
  }
  return result.body.data;
}

async function waitProfileReady(page) {
  await page.waitForSelector('#profileApp', {state: 'visible', timeout: WAIT});
  await page.waitForFunction(() => {
    const list = document.getElementById('recordList');
    const nickname = document.getElementById('profileNickname');
    return list && list.getAttribute('aria-busy') === 'false'
      && nickname && nickname.textContent.trim() !== '';
  }, null, {timeout: WAIT});
}

async function waitRecordPage(page, type, pageNum, totalPages, count) {
  await page.waitForFunction(({t, p, tp, c}) => {
    const list = document.getElementById('recordList');
    const tab = document.getElementById('recordTab-' + t);
    const info = document.getElementById('recordPageInfo');
    return list && list.getAttribute('aria-busy') === 'false'
      && tab && tab.getAttribute('aria-selected') === 'true'
      && info && info.textContent.trim() === '第 ' + p + ' / ' + tp + ' 页'
      && list.querySelectorAll('.record-card--' + t).length === c;
  }, {t: type, p: pageNum, tp: totalPages, c: count}, {timeout: WAIT});
}

async function text(page, selector) {
  return (await page.locator(selector).first().textContent() || '').replace(/\s+/g, ' ').trim();
}

async function inputValue(page, selector) {
  return await page.locator(selector).first().inputValue();
}

async function insertUncertifiedUser() {
  sql("INSERT INTO t_user (account, nickname, password, role, student_no, campus, credit_score, auth_status, status) "
    + "VALUES ('" + state.uncertAccount + "', 'E2E Uncertified', SHA2('123456', 256), 'student', '20239999', 'Main Campus', 80, 0, 1)");
  const id = Number(scalar("SELECT id FROM t_user WHERE account='" + state.uncertAccount + "'"));
  if (!Number.isFinite(id) || id <= 0) {
    throw new Error('临时未认证账号创建失败');
  }
  state.uncertId = id;
  console.log('\n-- 临时未认证账号 ' + state.uncertAccount + ' (id=' + id + ')，验收后删除 --');
}

function cleanup() {
  console.log('\n-- 清理临时数据 --');
  try {
    if (state.context) {
      // 由调用方显式关闭；这里仅兜底，避免影响本函数内同步 SQL 清理。
    }
    if (state.uncertId) {
      sql("DELETE FROM t_user WHERE id=" + state.uncertId + " AND account='" + state.uncertAccount + "'");
      check('清理后临时未认证账号不存在', Number(scalar("SELECT COUNT(*) FROM t_user WHERE account='" + state.uncertAccount + "'")) === 0);
      state.uncertId = 0;
    }
    if (state.original) {
      const sqlQuery = "UPDATE t_user SET nickname='" + state.original.nickname.replace(/'/g, "''")
        + "', avatar=" + (state.original.avatar ? "'" + state.original.avatar.replace(/'/g, "''") + "'" : 'NULL')
        + ", campus='" + state.original.campus.replace(/'/g, "''")
        + "', phone=" + (state.original.phone ? "'" + state.original.phone.replace(/'/g, "''") + "'" : 'NULL')
        + " WHERE id=2";
      sql(sqlQuery);
      check('清理后 student01 昵称恢复', scalar('SELECT nickname FROM t_user WHERE id=2') === state.original.nickname);
      check('清理后 student01 校区恢复', scalar('SELECT campus FROM t_user WHERE id=2') === state.original.campus);
      check('清理后 student01 学号仍为 20230001', scalar('SELECT student_no FROM t_user WHERE id=2') === '20230001');
      check('清理后 student01 认证状态仍为 1', scalar('SELECT auth_status FROM t_user WHERE id=2') === '1');
    }
  } catch (error) {
    fail += 1;
    failures.push('cleanup: ' + error.message);
    console.error('  CLEANUP ERROR: ' + error.message);
  }
}

async function runGuestChecks() {
  console.log('\n== 1. 访客访问 ==');
  const context = await newContext({viewport: {width: 1440, height: 1000}});
  const errors = {pageErrors: [], consoleErrors: []};
  const page = await context.newPage();
  watchPage(page, errors);
  try {
    const profileResponse = await page.goto(base + '/profile', {waitUntil: 'domcontentloaded'});
    check('访客资料页 HTTP 200', profileResponse && profileResponse.status() === 200);
    check('访客看到资料页登录引导', await page.locator('.profile-guest').isVisible());
    check('访客资料页不显示资料应用', await page.locator('#profileApp').count() === 0);
    const profileLogin = page.locator('.profile-guest a').filter({hasText: '去登录'}).first();
    check('访客资料页有去登录入口', await profileLogin.count() === 1 && (await profileLogin.getAttribute('href') || '').includes('/login'));
    check('访客资料页不发起资料请求', await page.locator('#recordList').count() === 0);

    const creditResponse = await page.goto(base + '/credit', {waitUntil: 'domcontentloaded'});
    check('访客信用档案页 HTTP 200', creditResponse && creditResponse.status() === 200);
    check('访客看到信用档案登录引导', await page.locator('.profile-guest').isVisible());
    check('访客信用档案页不显示流水列表', await page.locator('#creditLogList').count() === 0);
    const creditLogin = page.locator('.profile-guest a').filter({hasText: '去登录'}).first();
    check('访客信用档案页有去登录入口', await creditLogin.count() === 1 && (await creditLogin.getAttribute('href') || '').includes('/login'));
  } finally {
    await context.close();
  }
  check('访客两页无 JS 错误', errors.pageErrors.length === 0 && errors.consoleErrors.length === 0,
    errors.pageErrors.concat(errors.consoleErrors).join(' | '));
}

async function runStudentChecks() {
  console.log('\n== 2. student01 已认证用户 ==');
  const context = await newContext({viewport: {width: 1440, height: 1000}});
  state.context = context;
  const errors = {pageErrors: [], consoleErrors: []};
  const page = await context.newPage();
  watchPage(page, errors);
  let putRequests = 0;
  page.on('request', (request) => {
    if (request.method() === 'PUT' && /\/api\/profile$/.test(request.url())) {
      putRequests += 1;
    }
  });
  try {
    await login(context, 'student01');
    const baseline = await apiJson(context.request, 'GET', '/api/profile');
    if (!check('student01 GET /api/profile 成功', baseline.status === 200 && baseline.body.code === 0)) {
      throw new Error('profile baseline unavailable');
    }
    state.original = baseline.body.data;
    check('原始资料正是待验收的种子数据', state.original.nickname === '张同学' && state.original.campus === '本部'
      && state.original.studentNo === '2023**01' && state.original.authStatus === 1 && state.original.creditScore === 100);

    const response = await page.goto(base + '/profile', {waitUntil: 'domcontentloaded'});
    check('已认证用户资料页 HTTP 200', response && response.status() === 200);
    await waitProfileReady(page);

    check('资料页 title 正确', (await page.title()).includes('个人中心') && (await page.title()).includes('CampusLoop'), await page.title());
    check('资料页加载 profile.css', await page.evaluate(() =>
      Array.from(document.styleSheets).some((sheet) => sheet.href && sheet.href.endsWith('/static/css/profile.css'))));
    check('资料页加载 profile.js', await page.evaluate(() =>
      Array.from(document.scripts).some((script) => script.src && script.src.endsWith('/static/js/profile.js'))));

    console.log('\n-- 2.1 资料聚合与只读字段 --');
    check('昵称渲染为 张同学', await text(page, '#profileNickname') === '张同学', await text(page, '#profileNickname'));
    check('账号渲染为 student01', await text(page, '#profileAccount') === 'student01');
    check('学院渲染为 计算机学院', await text(page, '#profileCollege') === '计算机学院');
    check('角色渲染为 学生', await text(page, '#profileRoleLabel') === '学生');
    check('信用分渲染为 100', await text(page, '#profileCreditScore') === '100');
    check('信用等级渲染为 优秀', await text(page, '#profileLevel') === '优秀');
    check('认证状态徽标为 已认证', await text(page, '#authBadge') === '已认证');
    check('学号展示为掩码 2023**01', await text(page, '#profileStudentNo') === '2023**01', await text(page, '#profileStudentNo'));
    check('学号只读输入框为掩码', await inputValue(page, '#readonlyStudentNo') === '2023**01');
    check('认证状态只读输入框为已认证', await inputValue(page, '#readonlyAuthStatus') === '已认证');
    check('页面源码不包含完整学号 20230001', !(await page.content()).includes('20230001'));
    check('学号只读输入框设有 readonly', await page.locator('#readonlyStudentNo').getAttribute('readonly') !== null);
    check('认证状态只读输入框设有 readonly', await page.locator('#readonlyAuthStatus').getAttribute('readonly') !== null);
    check('表单没有可提交的 studentNo 字段', await page.locator('#profileForm [name="studentNo"]').count() === 0);
    check('表单没有可提交的 authStatus 字段', await page.locator('#profileForm [name="authStatus"]').count() === 0);
    check('已认证用户不显示去认证引导', !(await page.locator('#authGuide').isVisible()));
    check('已认证用户看到认证完成说明', await page.locator('#authVerifiedNote').isVisible());

    const desktopLayout = await page.evaluate(() => {
      const rect = (selector) => {
        const box = document.querySelector(selector).getBoundingClientRect();
        return {left: box.left, right: box.right, top: box.top, bottom: box.bottom, width: box.width, height: box.height};
      };
      return {
        scrollWidth: document.documentElement.scrollWidth,
        clientWidth: document.documentElement.clientWidth,
        hero: rect('.profile-hero'),
        identity: rect('.profile-card--identity'),
        edit: rect('.profile-card--edit'),
        records: rect('.profile-records')
      };
    });
    check('桌面资料页无横向溢出', desktopLayout.scrollWidth <= desktopLayout.clientWidth + 1,
      JSON.stringify({scroll: desktopLayout.scrollWidth, client: desktopLayout.clientWidth}));
    check('资料页身份卡与编辑卡为左右双栏',
      desktopLayout.edit.left >= desktopLayout.identity.right - 2
      && Math.abs(desktopLayout.edit.top - desktopLayout.identity.top) < 50,
      JSON.stringify({identity: desktopLayout.identity, edit: desktopLayout.edit}));
    check('记录卡位于双栏下方', desktopLayout.records.top >= Math.max(desktopLayout.identity.bottom, desktopLayout.edit.bottom) - 2);
    await page.screenshot({path: path.join(OUT, 'profile-desktop.png'), fullPage: true});

    console.log('\n-- 2.2 四类记录共用列表与分页 --');
    check('默认选中闲置物品 tab', await page.locator('#recordTab-item').getAttribute('aria-selected') === 'true');
    check('记录容器 role=list', await page.locator('#recordList').getAttribute('role') === 'list');
    check('记录卡片 role=listitem', await page.locator('#recordList .record-card').first().getAttribute('role') === 'listitem');
    await waitRecordPage(page, 'item', 1, 5003, 5);
    check('闲置物品总数 25015', await text(page, '#recordTotal') === '共 25015 条', await text(page, '#recordTotal'));
    check('闲置物品第 1 页 5 条', await page.locator('#recordList .record-card--item').count() === 5);
    check('闲置物品第 1 页上一页禁用', await page.locator('#recordPrev').isDisabled());
    check('闲置物品第 1 页下一页可用', await page.locator('#recordNext').isEnabled());
    const itemFirstTitle = await text(page, '#recordList .record-card--item .record-card__title');
    await page.locator('#recordNext').click();
    await waitRecordPage(page, 'item', 2, 5003, 5);
    check('闲置物品第 2 页信息为 第 2 / 5003 页', await text(page, '#recordPageInfo') === '第 2 / 5003 页');
    check('闲置物品翻页后内容变化', (await text(page, '#recordList .record-card--item .record-card__title')) !== itemFirstTitle);
    check('闲置物品第 2 页上一页可用', await page.locator('#recordPrev').isEnabled());
    check('闲置物品第 2 页下一页可用', await page.locator('#recordNext').isEnabled());

    await page.locator('#recordTab-order').click();
    await waitRecordPage(page, 'order', 1, 3, 5);
    check('流转单 tab 为选中态', await page.locator('#recordTab-order').getAttribute('aria-selected') === 'true');
    check('流转单总数 14', await text(page, '#recordTotal') === '共 14 条', await text(page, '#recordTotal'));
    check('流转单第 1 页显示 5 条', await page.locator('#recordList .record-card--order').count() === 5);
    check('流转单第 1 页信息为 第 1 / 3 页', await text(page, '#recordPageInfo') === '第 1 / 3 页');
    check('切换分类后上一页禁用', await page.locator('#recordPrev').isDisabled());
    check('流转单第 1 页卡片展示换出/目标物品',
      (await text(page, '#recordList .record-card--order')).includes('换出物品') || (await text(page, '#recordList .record-card--order')).includes('目标物品'));
    await page.screenshot({path: path.join(OUT, 'profile-order-tab.png'), fullPage: true});
    await page.locator('#recordNext').click();
    await waitRecordPage(page, 'order', 2, 3, 5);
    check('流转单第 2 页显示 5 条且为 第 2 / 3 页',
      await text(page, '#recordPageInfo') === '第 2 / 3 页' && await page.locator('#recordList .record-card--order').count() === 5);
    await page.locator('#recordNext').click();
    await waitRecordPage(page, 'order', 3, 3, 4);
    check('流转单末页显示 4 条且为 第 3 / 3 页',
      await text(page, '#recordPageInfo') === '第 3 / 3 页' && await page.locator('#recordList .record-card--order').count() === 4);
    check('流转单末页下一页禁用', await page.locator('#recordNext').isDisabled());
    check('流转单末页上一页可用', await page.locator('#recordPrev').isEnabled());
    await page.locator('#recordPrev').click();
    await waitRecordPage(page, 'order', 2, 3, 5);
    check('流转单可从末页翻回第 2 页', await text(page, '#recordPageInfo') === '第 2 / 3 页');

    await page.locator('#recordTab-donation').click();
    await waitRecordPage(page, 'donation', 1, 1, 3);
    check('公益捐赠总数 3', await text(page, '#recordTotal') === '共 3 条', await text(page, '#recordTotal'));
    check('公益捐赠只有 1 页且前后翻页均禁用',
      await text(page, '#recordPageInfo') === '第 1 / 1 页' && await page.locator('#recordPrev').isDisabled() && await page.locator('#recordNext').isDisabled());
    check('公益捐赠卡片展示凭证/用途元信息',
      (await text(page, '#recordList')).includes('凭证号') && (await text(page, '#recordList')).includes('捐赠用途'));

    await page.locator('#recordTab-skill').click();
    await waitRecordPage(page, 'skill', 1, 1, 1);
    check('技能记录总数 1', await text(page, '#recordTotal') === '共 1 条', await text(page, '#recordTotal'));
    check('技能记录显示 1 条', await page.locator('#recordList .record-card--skill').count() === 1);
    check('技能卡片展示联系渠道', (await text(page, '#recordList .record-card--skill')).includes('联系渠道'));
    check('技能记录只有 1 页且前后翻页均禁用',
      await text(page, '#recordPageInfo') === '第 1 / 1 页' && await page.locator('#recordPrev').isDisabled() && await page.locator('#recordNext').isDisabled());

    await page.locator('#recordTab-skill').focus();
    await page.keyboard.press('ArrowRight');
    await waitRecordPage(page, 'item', 2, 5003, 5);
    check('键盘方向键可在分类 tab 间切换并回到闲置物品', await page.locator('#recordTab-item').getAttribute('aria-selected') === 'true');

    console.log('\n-- 2.3 资料编辑：前端校验、只读字段、保存与刷新回读 --');
    await page.locator('#editNickname').fill('');
    await page.locator('#profileSaveBtn').click();
    check('空昵称被前端拦截并提示', (await text(page, '#editNicknameError')) === '请输入昵称', await text(page, '#editNicknameError'));
    check('前端校验失败时保存状态提示检查表单', (await text(page, '#profileSaveStatus')).includes('请检查表单'), await text(page, '#profileSaveStatus'));
    check('前端校验失败不发送 PUT 请求', putRequests === 0, 'putRequests=' + putRequests);

    await page.locator('#editAvatar').fill('javascript:alert(1)');
    await page.locator('#profileResetBtn').click();
    check('重置按钮清空错误并恢复原始昵称', (await text(page, '#editNicknameError')) === ''
      && await inputValue(page, '#editNickname') === state.original.nickname);
    await page.locator('#editAvatar').fill('javascript:alert(1)');
    await page.locator('#profileSaveBtn').click();
    check('非法头像地址被前端拦截', (await text(page, '#editAvatarError')).includes('http://'), await text(page, '#editAvatarError'));
    check('非法头像被拦截时不发送 PUT 请求', putRequests === 0, 'putRequests=' + putRequests);
    await page.locator('#profileResetBtn').click();

    const nicknameInUi = state.original.nickname + 'UI';
    await page.locator('#editNickname').fill(nicknameInUi);
    await page.locator('#profileSaveBtn').click();
    await page.waitForFunction(() => {
      const status = document.getElementById('profileSaveStatus');
      const button = document.getElementById('profileSaveBtn');
      return status && status.textContent.trim() === '资料已保存。' && status.classList.contains('is-success')
        && button && !button.disabled;
    }, null, {timeout: WAIT});
    check('界面保存发送一次 PUT 请求', putRequests === 1, 'putRequests=' + putRequests);
    check('保存成功后资料标题昵称更新', await text(page, '#profileNickname') === nicknameInUi, await text(page, '#profileNickname'));
    check('保存成功后表单昵称更新', await inputValue(page, '#editNickname') === nicknameInUi);
    check('保存成功后页头昵称立即更新', (await text(page, '.avatar-btn__name')) === nicknameInUi, await text(page, '.avatar-btn__name'));
    check('保存成功后学号仍为掩码', await text(page, '#profileStudentNo') === '2023**01');
    check('保存成功后角色与认证状态未变', await text(page, '#profileRoleLabel') === '学生' && await text(page, '#authBadge') === '已认证');
    const dbAfterUiSave = scalar("SELECT CONCAT_WS('|', nickname, campus, IFNULL(phone, ''), IFNULL(avatar, ''), student_no, auth_status, role) FROM t_user WHERE id=2");
    check('界面保存持久化昵称且未改学号/认证/角色', dbAfterUiSave === nicknameInUi + '|' + state.original.campus + '|' + (state.original.phone || '') + '|' + (state.original.avatar || '') + '|20230001|1|student', dbAfterUiSave);

    await page.reload({waitUntil: 'domcontentloaded'});
    await waitProfileReady(page);
    check('刷新页面后新昵称仍在', await text(page, '#profileNickname') === nicknameInUi, await text(page, '#profileNickname'));
    check('刷新页面后输入框回填新昵称', await inputValue(page, '#editNickname') === nicknameInUi);
    check('刷新页面后页头昵称同步', (await text(page, '.avatar-btn__name')) === nicknameInUi, await text(page, '.avatar-btn__name'));
    check('刷新页面后完整学号仍未泄露', !(await page.content()).includes('20230001'));

    // 用界面恢复，随后 finally 还会用 SQL 兜底。
    await page.locator('#editNickname').fill(state.original.nickname);
    await page.locator('#profileSaveBtn').click();
    await page.waitForFunction(() => {
      const status = document.getElementById('profileSaveStatus');
      const button = document.getElementById('profileSaveBtn');
      return status && status.textContent.trim() === '资料已保存。' && button && !button.disabled;
    }, null, {timeout: WAIT});
    check('界面可恢复原始昵称', await text(page, '#profileNickname') === state.original.nickname, await text(page, '#profileNickname'));
    await page.reload({waitUntil: 'domcontentloaded'});
    await waitProfileReady(page);
    check('刷新后原始昵称已恢复', await text(page, '#profileNickname') === state.original.nickname && await inputValue(page, '#editNickname') === state.original.nickname);

    console.log('\n-- 2.4 移动端响应式 --');
    await page.setViewportSize({width: 390, height: 844});
    await page.waitForFunction(() => {
      const list = document.getElementById('recordList');
      return list && list.getAttribute('aria-busy') === 'false';
    }, null, {timeout: WAIT});
    const mobileMetrics = await page.evaluate(() => {
      const tabs = document.querySelector('.record-tabs').getBoundingClientRect();
      const hero = document.querySelector('.profile-hero').getBoundingClientRect();
      const list = document.getElementById('recordList').getBoundingClientRect();
      return {
        scrollWidth: document.documentElement.scrollWidth,
        clientWidth: document.documentElement.clientWidth,
        tabsLeft: tabs.left,
        tabsRight: tabs.right,
        heroLeft: hero.left,
        heroRight: hero.right,
        listLeft: list.left,
        listRight: list.right
      };
    });
    check('390px 资料页无横向溢出', mobileMetrics.scrollWidth <= mobileMetrics.clientWidth + 1,
      JSON.stringify({scroll: mobileMetrics.scrollWidth, client: mobileMetrics.clientWidth}));
    check('390px 资料页核心区块在视口内',
      mobileMetrics.tabsLeft >= -1 && mobileMetrics.tabsRight <= 391
      && mobileMetrics.heroLeft >= -1 && mobileMetrics.heroRight <= 391
      && mobileMetrics.listLeft >= -1 && mobileMetrics.listRight <= 391);
    await page.screenshot({path: path.join(OUT, 'profile-mobile.png'), fullPage: true});
    await page.setViewportSize({width: 1440, height: 1000});
    await page.waitForFunction(() => document.documentElement.scrollWidth <= document.documentElement.clientWidth + 1, null, {timeout: WAIT});

    console.log('\n-- 2.5 信用档案页 --');
    const creditPage = await context.newPage();
    watchPage(creditPage, errors);
    const creditResponse = await creditPage.goto(base + '/credit', {waitUntil: 'domcontentloaded'});
    check('已认证用户信用档案页 HTTP 200', creditResponse && creditResponse.status() === 200);
    await creditPage.waitForSelector('#creditLogList', {state: 'visible', timeout: WAIT});
    await creditPage.waitForFunction(() => {
      const list = document.getElementById('creditLogList');
      return list && list.getAttribute('aria-busy') === 'false' && list.querySelectorAll('.credit-log-item').length > 0;
    }, null, {timeout: WAIT});
    check('信用档案 title 正确', (await creditPage.title()).includes('信用档案') && (await creditPage.title()).includes('CampusLoop'), await creditPage.title());
    check('信用档案页加载 profile.css', await creditPage.evaluate(() =>
      Array.from(document.styleSheets).some((sheet) => sheet.href && sheet.href.endsWith('/static/css/profile.css'))));
    check('信用档案页加载 credit.js', await creditPage.evaluate(() =>
      Array.from(document.scripts).some((script) => script.src && script.src.endsWith('/static/js/credit.js'))));
    check('信用档案分数为 100', await text(creditPage, '#creditScore') === '100', await text(creditPage, '#creditScore'));
    check('信用档案等级为 优秀', await text(creditPage, '#creditLevel') === '优秀', await text(creditPage, '#creditLevel'));
    check('信用分进度条 aria-valuenow=100', await creditPage.locator('.credit-progress').getAttribute('aria-valuenow') === '100');
    check('信用分进度条宽度为 100%', await creditPage.evaluate(() => {
      const bar = document.querySelector('.credit-progress__bar');
      return bar && (bar.style.width === '100%' || Math.round(bar.getBoundingClientRect().width) >= Math.round(bar.parentElement.getBoundingClientRect().width) - 2);
    }));
    check('信用流水总数为 6', await text(creditPage, '#creditLogTotal') === '共 6 条', await text(creditPage, '#creditLogTotal'));
    check('信用流水显示 6 条', await creditPage.locator('#creditLogList .credit-log-item').count() === 6);
    check('信用流水仅 1 页且翻页禁用',
      (await text(creditPage, '#creditLogPageInfo')) === '第 1 / 1 页'
      && await creditPage.locator('#creditLogPrev').isDisabled() && await creditPage.locator('#creditLogNext').isDisabled());
    const firstLogText = await text(creditPage, '#creditLogList .credit-log-item');
    check('信用流水展示中文规则名与分数', firstLogText.includes('完成流转（FINISH）') && firstLogText.includes('+5') && firstLogText.includes('结余 115 分'), firstLogText);
    check('信用流水展示关联单号与时间', firstLogText.includes('EX20261206000009') && firstLogText.includes('2026-12-06 12:07:49'), firstLogText);
    check('信用流水含负向扣分记录', (await text(creditPage, '#creditLogList')).includes('面交预约超时未核销 -10 分'));
    check('信用档案返回资料页链接正确', (await creditPage.locator('.credit-back-link').getAttribute('href') || '').endsWith('/profile'));
    const creditMetrics = await creditPage.evaluate(() => ({
      scrollWidth: document.documentElement.scrollWidth,
      clientWidth: document.documentElement.clientWidth,
      overview: document.querySelector('.credit-overview').getBoundingClientRect().toJSON(),
      logCard: document.querySelector('.credit-log-card').getBoundingClientRect().toJSON()
    }));
    check('信用档案桌面无横向溢出', creditMetrics.scrollWidth <= creditMetrics.clientWidth + 1,
      JSON.stringify({scroll: creditMetrics.scrollWidth, client: creditMetrics.clientWidth}));
    check('信用档案桌面为概览+流水双栏', creditMetrics.logCard.left >= creditMetrics.overview.right - 2,
      JSON.stringify({overview: creditMetrics.overview, logCard: creditMetrics.logCard}));
    await creditPage.screenshot({path: path.join(OUT, 'credit-desktop.png'), fullPage: true});
    await creditPage.setViewportSize({width: 390, height: 844});
    await creditPage.waitForFunction(() => {
      const list = document.getElementById('creditLogList');
      return list && list.getAttribute('aria-busy') === 'false';
    }, null, {timeout: WAIT});
    check('390px 信用档案无横向溢出', await creditPage.evaluate(() => document.documentElement.scrollWidth <= document.documentElement.clientWidth + 1));
    await creditPage.screenshot({path: path.join(OUT, 'credit-mobile.png'), fullPage: true});
    await creditPage.close();
  } finally {
    await context.close();
    state.context = null;
  }
  check('student01 两页无 JS 错误', errors.pageErrors.length === 0 && errors.consoleErrors.length === 0,
    errors.pageErrors.concat(errors.consoleErrors).join(' | '));
}

async function runUncertifiedChecks() {
  console.log('\n== 3. 未认证用户在资料页看到去认证引导 ==');
  const context = await newContext({viewport: {width: 1440, height: 1000}});
  const errors = {pageErrors: [], consoleErrors: []};
  const page = await context.newPage();
  watchPage(page, errors);
  try {
    await login(context, state.uncertAccount);
    await page.goto(base + '/profile', {waitUntil: 'domcontentloaded'});
    await waitProfileReady(page);
    check('未认证账号昵称渲染', await text(page, '#profileNickname') === 'E2E Uncertified', await text(page, '#profileNickname'));
    check('未认证徽标为 未认证', await text(page, '#authBadge') === '未认证', await text(page, '#authBadge'));
    check('未认证用户学号同样做掩码', await text(page, '#profileStudentNo') === '2023**99', await text(page, '#profileStudentNo'));
    check('未认证用户页面源码不含完整学号 20239999', !(await page.content()).includes('20239999'));
    check('未认证用户资料页显示去认证引导', await page.locator('#authGuide').isVisible());
    check('未认证用户不显示已认证说明', !(await page.locator('#authVerifiedNote').isVisible()));
    check('去认证按钮文案为 去认证', await text(page, '#authGuideBtn') === '去认证', await text(page, '#authGuideBtn'));
    check('去认证按钮 aria-expanded=false', await page.locator('#authGuideBtn').getAttribute('aria-expanded') === 'false');
    check('去认证引导初始不展开详情', !(await page.locator('#authGuideDetail').isVisible()));
    check('去认证引导标题为 完成学生认证', await text(page, '#authGuideTitle') === '完成学生认证');
    check('去认证引导说明非空', (await text(page, '#authGuideText')).length > 10);
    await page.screenshot({path: path.join(OUT, 'profile-uncertified.png'), fullPage: true});
    await page.locator('#authGuideBtn').click();
    check('点击去认证后展开认证指引', await page.locator('#authGuideDetail').isVisible());
    check('点击后 aria-expanded=true 且按钮变为收起',
      await page.locator('#authGuideBtn').getAttribute('aria-expanded') === 'true' && await text(page, '#authGuideBtn') === '收起');
    const detailText = await text(page, '#authGuideDetail');
    check('认证指引包含准备材料、提交认证、等待审核', detailText.includes('准备材料') && detailText.includes('提交认证') && detailText.includes('等待审核'), detailText);
    await page.screenshot({path: path.join(OUT, 'profile-uncertified-expanded.png'), fullPage: true});
    await page.locator('#authGuideBtn').click();
    check('再次点击后收起认证指引', !(await page.locator('#authGuideDetail').isVisible()) && await text(page, '#authGuideBtn') === '去认证');
  } finally {
    await context.close();
  }
  check('未认证用户资料页无 JS 错误', errors.pageErrors.length === 0 && errors.consoleErrors.length === 0,
    errors.pageErrors.concat(errors.consoleErrors).join(' | '));
}

async function main() {
  fs.mkdirSync(OUT, {recursive: true});
  try {
    browser = await chromium.launch({executablePath: EDGE, headless: true, args: ['--no-sandbox', '--disable-dev-shm-usage']});
  } catch (error) {
    console.error('浏览器启动失败: ' + (error && error.stack || error));
    process.exitCode = 1;
    return;
  }
  try {
    insertUncertifiedUser();
    await runGuestChecks();
    await runStudentChecks();
    await runUncertifiedChecks();
  } catch (error) {
    fail += 1;
    failures.push('uncaught: ' + (error && error.stack || error));
    console.error('\nUNCAUGHT: ' + (error && error.stack || error));
  } finally {
    try {
      cleanup();
    } finally {
      if (browser) await browser.close();
    }
  }
  console.log('\n== 汇总 ==');
  console.log('PASS ' + pass + ' / FAIL ' + fail);
  if (failures.length) {
    console.log('失败项：');
    for (const failure of failures) console.log(' - ' + failure);
  }
  console.log('截图输出：' + OUT);
  process.exitCode = fail ? 1 : 0;
}

main();
