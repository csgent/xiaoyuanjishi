<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#0F8A6A">
    <title>审核工作台 · CampusLoop 管理端</title>
    <link rel="stylesheet" href="${ctx}/static/vendor/bootstrap.min.css">
    <link rel="stylesheet" href="${ctx}/static/css/app.css">
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
</head>
<body class="admin-body" data-context-path="${ctx}">
<a class="skip-link" href="#adminMain">跳到主要内容</a>

<header class="admin-topbar">
    <div class="admin-topbar__inner">
        <a class="brand" href="${ctx}/" aria-label="CampusLoop 首页">
            <span class="brand__mark" aria-hidden="true">
                <svg width="34" height="34" viewBox="0 0 40 40" fill="none">
                    <rect width="40" height="40" rx="12" fill="#0F8A6A"/>
                    <path d="M13 22.5c0-5.2 4.2-9.5 9.4-9.5 2.3 0 4.4.8 6 2.2"
                          stroke="#D9F3E9" stroke-width="3" stroke-linecap="round"/>
                    <path d="M27 17.5c0 5.2-4.2 9.5-9.4 9.5-2.3 0-4.4-.8-6-2.2"
                          stroke="#FFE7A8" stroke-width="3" stroke-linecap="round"/>
                    <circle cx="29.5" cy="11.5" r="2.5" fill="#FFE7A8"/>
                </svg>
            </span>
            <span class="brand__text">Campus<span>Loop</span></span>
        </a>
        <span class="admin-topbar__tag">管理端 · 审核工作台</span>
        <div class="admin-topbar__right">
            <span class="admin-user" id="adminUserChip" hidden>
                <span class="admin-user__dot" aria-hidden="true"></span>
                <span id="adminUserName"></span>
                <span class="admin-user__role">管理员</span>
            </span>
            <a class="admin-top-link" href="${ctx}/">返回首页</a>
            <button class="btn-app btn-app--ghost btn-app--sm" id="logoutBtn" type="button" hidden>退出登录</button>
        </div>
    </div>
</header>

<main id="adminMain" class="admin-main">
    <div id="bootState" class="admin-state admin-boot" role="status">正在校验登录状态…</div>

    <section id="authGate" class="admin-auth" aria-labelledby="authTitle" hidden>
        <div class="admin-auth__card">
            <p class="admin-eyebrow">ADMIN CONSOLE</p>
            <h1 id="authTitle">管理员登录</h1>
            <p id="authHint" class="admin-muted">请使用管理员账号登录后再进行审核操作。</p>
            <p id="authAlert" class="admin-alert" role="alert" hidden></p>
            <form id="loginForm" novalidate>
                <div class="admin-auth__field">
                    <label class="admin-label" for="loginAccount">管理员账号</label>
                    <input class="form-control admin-input" id="loginAccount" name="account" type="text"
                           autocomplete="username" maxlength="50" placeholder="请输入账号" required>
                </div>
                <div class="admin-auth__field">
                    <label class="admin-label" for="loginPassword">密码</label>
                    <input class="form-control admin-input" id="loginPassword" name="password" type="password"
                           autocomplete="current-password" maxlength="100" placeholder="请输入密码" required>
                </div>
                <button class="btn-app btn-app--primary admin-auth__submit" id="loginBtn" type="submit">登录</button>
            </form>
            <p class="admin-hint admin-auth__foot">仅管理员账号可进入审核工作台；普通账号登录后不会获得审核权限。</p>
        </div>
    </section>

    <section id="adminApp" aria-label="审核工作台内容" hidden>
        <div class="admin-heading">
            <div>
                <p class="admin-eyebrow">REVIEW DESK</p>
                <h1>审核工作台</h1>
                <p class="admin-muted">待审物品按提交时间升序排列，先到先审。批量通过在同一事务内逐条条件更新，任一条状态已变化会整批回滚。</p>
            </div>
            <button class="btn-app btn-app--ghost" id="refreshBtn" type="button">刷新列表</button>
        </div>

        <div class="admin-stats" aria-label="待审概况">
            <div class="admin-stat">
                <span class="admin-stat__label">待审核总数</span>
                <strong id="statTotal">0</strong>
            </div>
            <div class="admin-stat">
                <span class="admin-stat__label">本页已选</span>
                <strong id="statSelected">0</strong>
            </div>
            <div class="admin-stat">
                <span class="admin-stat__label">当前页 / 总页数</span>
                <strong><span id="statPage">1</span><span class="admin-stat__sep"> / </span><span id="statPages">1</span></strong>
            </div>
        </div>

        <section class="admin-panel" aria-labelledby="pendingTitle">
            <div class="admin-panel__head">
                <div>
                    <h2 id="pendingTitle">待审核物品</h2>
                    <p class="admin-muted admin-panel__desc">审核结论会写入审核日志并通知发布人；管理员本人不会因此产生信用分变动。</p>
                </div>
                <div class="admin-toolbar">
                    <label class="admin-check">
                        <input type="checkbox" id="selectAllToggle" data-select-all>
                        <span>全选本页</span>
                    </label>
                    <button class="btn-app btn-app--primary btn-app--sm" id="batchApproveBtn" type="button" disabled>
                        批量通过 <span id="batchCount">0</span>
                    </button>
                </div>
            </div>

            <div id="loadingState" class="admin-state" role="status">正在加载待审列表…</div>
            <div id="emptyState" class="admin-state" hidden>当前没有待审核物品。</div>
            <div id="errorState" class="admin-state admin-state--error" role="alert" hidden>
                <p id="loadErrorText">待审列表加载失败。</p>
                <button class="btn-app btn-app--ghost btn-app--sm" id="retryBtn" type="button">重新加载</button>
            </div>

            <div id="tableWrap" class="admin-table-wrap" hidden>
                <table class="admin-table">
                    <caption class="visually-hidden">待审核物品列表，按提交时间升序</caption>
                    <thead>
                    <tr>
                        <th scope="col" class="admin-col-check">
                            <input type="checkbox" id="selectAllHead" data-select-all aria-label="全选本页待审物品">
                        </th>
                        <th scope="col">物品</th>
                        <th scope="col">提交时间</th>
                        <th scope="col">发布人信用分</th>
                        <th scope="col">历史违规次数</th>
                        <th scope="col" class="admin-col-actions">操作</th>
                    </tr>
                    </thead>
                    <tbody id="pendingTbody"></tbody>
                </table>
            </div>

            <div class="admin-pagination">
                <button class="btn-app btn-app--ghost btn-app--sm" id="prevPageBtn" type="button" disabled>上一页</button>
                <span class="admin-pagination__info">第 <span id="pageInfo">1</span> 页 / 共 <span id="pagesInfo">1</span> 页</span>
                <button class="btn-app btn-app--ghost btn-app--sm" id="nextPageBtn" type="button" disabled>下一页</button>
            </div>
        </section>

        <section class="admin-panel" aria-labelledby="reportTitle">
            <div class="admin-panel__head">
                <div>
                    <h2 id="reportTitle">举报处置</h2>
                    <p class="admin-muted admin-panel__desc">按举报编号处置：成立将扣除发布人 15 分并下架物品；不成立将关闭举报并通知举报人。处置理由必填。</p>
                </div>
            </div>
            <form id="reportForm" class="admin-report-form" novalidate>
                <div class="admin-field">
                    <label class="admin-label" for="reportId">举报编号</label>
                    <input class="form-control admin-input" id="reportId" name="reportId" type="number" min="1" step="1"
                           inputmode="numeric" placeholder="例如 12" required>
                </div>
                <fieldset class="admin-field admin-field--radio">
                    <legend class="admin-label">处置结论 <span class="admin-required" aria-hidden="true">*</span></legend>
                    <div class="admin-radio-row">
                        <label class="admin-radio"><input type="radio" name="reportAccepted" value="true" checked> 举报成立</label>
                        <label class="admin-radio"><input type="radio" name="reportAccepted" value="false"> 举报不成立</label>
                    </div>
                </fieldset>
                <div class="admin-field admin-field--grow">
                    <label class="admin-label" for="reportReason">处置理由 <span class="admin-required" aria-hidden="true">*</span></label>
                    <textarea class="form-control admin-input admin-textarea" id="reportReason" name="reason" rows="2"
                              maxlength="255" placeholder="必填，最多 255 字" required></textarea>
                </div>
                <button class="btn-app btn-app--primary admin-report-form__submit" id="reportSubmitBtn" type="submit">提交处置</button>
                <p class="admin-form-error admin-report-form__error" id="reportError" role="alert" hidden></p>
            </form>
        </section>
    </section>
</main>

<div class="toast-stack" id="toastStack" aria-live="polite" aria-atomic="false"></div>

<dialog id="approveDialog" class="admin-dialog" aria-labelledby="approveDialogTitle">
    <div class="admin-dialog__head">
        <div>
            <p class="admin-eyebrow">审核确认</p>
            <h2 id="approveDialogTitle">审核通过</h2>
        </div>
        <button class="admin-dialog__close" type="button" data-close-dialog aria-label="关闭审核通过弹窗">&times;</button>
    </div>
    <p class="admin-dialog__text" id="approveDialogText"></p>
    <label class="admin-label" for="approveReason">审核理由 <span class="admin-required" aria-hidden="true">*</span></label>
    <textarea class="form-control admin-input admin-textarea" id="approveReason" rows="3" maxlength="255"
              placeholder="请填写审核理由（必填）"></textarea>
    <p class="admin-hint">理由会写入审核日志并随审核结果通知发布人。</p>
    <p class="admin-form-error" id="approveError" role="alert" hidden></p>
    <div class="admin-dialog__actions">
        <button class="btn-app btn-app--ghost" type="button" data-close-dialog>取消</button>
        <button class="btn-app btn-app--primary" id="approveConfirmBtn" type="button">确认通过</button>
    </div>
</dialog>

<dialog id="rejectDialog" class="admin-dialog" aria-labelledby="rejectDialogTitle">
    <div class="admin-dialog__head">
        <div>
            <p class="admin-eyebrow">驳回确认</p>
            <h2 id="rejectDialogTitle">驳回物品</h2>
        </div>
        <button class="admin-dialog__close" type="button" data-close-dialog aria-label="关闭驳回弹窗">&times;</button>
    </div>
    <p class="admin-dialog__text" id="rejectDialogText"></p>
    <fieldset class="admin-field admin-field--radio admin-reject-target">
        <legend class="admin-label">驳回后状态 <span class="admin-required" aria-hidden="true">*</span></legend>
        <div class="admin-radio-row">
            <label class="admin-radio"><input type="radio" name="rejectTarget" id="rejectTarget3" value="3" checked> 下架（状态 3）</label>
            <label class="admin-radio"><input type="radio" name="rejectTarget" id="rejectTarget4" value="4"> 删除（状态 4）</label>
        </div>
        <p class="admin-hint">下架与删除都会记录驳回理由、通知发布人并写入审核日志。</p>
    </fieldset>
    <label class="admin-label" for="rejectReason">驳回理由 <span class="admin-required" aria-hidden="true">*</span></label>
    <textarea class="form-control admin-input admin-textarea" id="rejectReason" rows="3" maxlength="255"
              placeholder="必填，最多 255 字"></textarea>
    <p class="admin-form-error" id="rejectError" role="alert" hidden></p>
    <div class="admin-dialog__actions">
        <button class="btn-app btn-app--ghost" type="button" data-close-dialog>取消</button>
        <button class="btn-app btn-app--danger" id="rejectConfirmBtn" type="button">确认驳回</button>
    </div>
</dialog>

<script src="${ctx}/static/vendor/jquery.min.js"></script>
<script src="${ctx}/static/vendor/bootstrap.bundle.min.js"></script>
<script src="${ctx}/static/js/app.js"></script>
<script src="${ctx}/static/js/admin.js"></script>
</body>
</html>
