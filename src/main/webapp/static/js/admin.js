/* ==========================================================================
   CampusLoop · 管理端审核工作台
   依赖：jQuery 3.x、Bootstrap 5 bundle、公共 app.js（window.App）
   列表、审核与举报处置全部调用受管理员角色保护的 /api/admin/** 接口
   ========================================================================== */
(function (window, document, $) {
    'use strict';

    if (!$ || !window.App) {
        window.console && window.console.error('CampusLoop: 管理端依赖脚本未加载。');
        return;
    }

    var App = window.App;
    var contextPath = (document.body && document.body.getAttribute('data-context-path')) || '';
    var els = {};

    var state = {
        user: null,
        pageNum: 1,
        pageSize: 10,
        total: 0,
        totalPages: 1,
        list: [],
        selected: {},
        loading: false,
        busy: false,
        pendingApprove: null,
        pendingReject: null
    };

    function byId(id) {
        return document.getElementById(id);
    }

    function cacheElements() {
        [
            'bootState', 'authGate', 'authHint', 'authAlert', 'loginForm', 'loginAccount',
            'loginPassword', 'loginBtn', 'adminApp', 'refreshBtn', 'statTotal', 'statSelected',
            'statPage', 'statPages', 'selectAllToggle', 'selectAllHead', 'batchApproveBtn',
            'batchCount', 'loadingState', 'emptyState', 'errorState', 'loadErrorText', 'retryBtn',
            'tableWrap', 'pendingTbody', 'prevPageBtn', 'nextPageBtn', 'pageInfo', 'pagesInfo',
            'reportForm', 'reportId', 'reportReason', 'reportError', 'reportSubmitBtn',
            'logoutBtn', 'adminUserChip', 'adminUserName', 'approveDialog', 'approveDialogTitle',
            'approveDialogText', 'approveReason', 'approveError', 'approveConfirmBtn',
            'rejectDialog', 'rejectDialogText', 'rejectReason', 'rejectError', 'rejectConfirmBtn',
            'rejectTarget3'
        ].forEach(function (id) {
            els[id] = byId(id);
        });
        els.selectAlls = document.querySelectorAll('[data-select-all]');
    }

    function toInt(value, fallback) {
        var number = Number(value);
        if (!isFinite(number)) {
            return fallback;
        }
        return number < 0 ? Math.ceil(number) : Math.floor(number);
    }

    function trim(value) {
        return value == null ? '' : String(value).replace(/^\s+|\s+$/g, '');
    }

    function displayName(user) {
        if (!user) {
            return '管理员';
        }
        return user.nickname || user.account || '管理员';
    }

    function messageOf(failure) {
        if (failure && failure.message) {
            return failure.message;
        }
        if (failure && failure.code !== undefined) {
            return App.errorText(failure.code);
        }
        return '操作未完成，请稍后重试。';
    }

    /* ----------------------------------------------------------------------
       请求：静默调用，页面自己决定错误提示的位置
       ---------------------------------------------------------------------- */
    function api(method, path, body) {
        var options = {
            url: App.url(path),
            method: method,
            silent: true
        };
        if (body !== undefined) {
            options.data = JSON.stringify(body);
            options.contentType = 'application/json; charset=UTF-8';
        }
        return App.request(options);
    }

    function apiGetPending() {
        return api('GET', '/api/admin/items?pageNum=' + state.pageNum + '&pageSize=' + state.pageSize);
    }

    /* ----------------------------------------------------------------------
       登录态与门禁
       ---------------------------------------------------------------------- */
    function closeAllDialogs() {
        closeDialog(els.approveDialog);
        closeDialog(els.rejectDialog);
    }

    function resetGateFieldsKeepAccount() {
        els.authAlert.hidden = true;
        els.authAlert.textContent = '';
        els.loginPassword.value = '';
    }

    function showGate(options) {
        var opts = options || {};
        state.user = null;
        state.loading = false;
        state.busy = false;
        state.pendingApprove = null;
        state.pendingReject = null;
        state.list = [];
        state.selected = {};
        closeAllDialogs();
        App.setBusy(els.loginBtn, false);
        App.setBusy(els.logoutBtn, false);
        App.setBusy(els.approveConfirmBtn, false);
        App.setBusy(els.rejectConfirmBtn, false);
        els.bootState.hidden = true;
        els.adminApp.hidden = true;
        els.authGate.hidden = false;
        els.adminUserChip.hidden = true;
        els.logoutBtn.hidden = true;
        els.authHint.textContent = opts.hint || '请使用管理员账号登录后再进行审核操作。';
        if (opts.alert) {
            els.authAlert.textContent = opts.alert;
            els.authAlert.hidden = false;
        } else {
            els.authAlert.hidden = true;
            els.authAlert.textContent = '';
        }
        resetGateFieldsKeepAccount();
    }

    function showApp(user) {
        state.user = user;
        state.loading = false;
        state.busy = false;
        els.bootState.hidden = true;
        els.authGate.hidden = true;
        els.adminApp.hidden = false;
        els.authAlert.hidden = true;
        els.adminUserName.textContent = displayName(user);
        els.adminUserChip.hidden = false;
        els.logoutBtn.hidden = false;
        loadPending(false);
    }

    function handleSessionFailure(failure) {
        if (!failure) {
            return false;
        }
        if (failure.code === 10001) {
            showGate({alert: '登录状态已失效，请重新登录。'});
            return true;
        }
        if (failure.code === 10002) {
            showGate({alert: '当前账号没有管理员权限，请使用管理员账号登录。'});
            return true;
        }
        return false;
    }

    function loadSession() {
        els.bootState.hidden = false;
        els.authGate.hidden = true;
        els.adminApp.hidden = true;
        App.request({
            url: App.url('/api/auth/me'),
            method: 'GET',
            silent: true
        }).then(function (user) {
            if (!user) {
                showGate({hint: '请使用管理员账号登录后再进行审核操作。'});
                return;
            }
            if (user.role !== 'admin') {
                showGate({
                    hint: '当前登录账号：' + displayName(user) + '。',
                    alert: '当前登录账号不是管理员，请使用管理员账号登录。'
                });
                return;
            }
            showApp(user);
        }).catch(function (failure) {
            if (failure && (failure.code === 10001 || failure.code === 10002)) {
                showGate({
                    hint: failure.code === 10002 ? '当前登录账号没有管理员权限。' : '请使用管理员账号登录后再进行审核操作。',
                    alert: failure.code === 10002 ? '当前登录账号不是管理员，请使用管理员账号登录。' : ''
                });
                return;
            }
            showGate({alert: messageOf(failure)});
        });
    }

    function onLoginSubmit(event) {
        event.preventDefault();
        if (state.busy) {
            return;
        }
        var account = trim(els.loginAccount.value);
        var password = els.loginPassword.value || '';
        els.authAlert.hidden = true;
        els.authAlert.textContent = '';

        if (!account) {
            showAuthAlert('请输入管理员账号。');
            els.loginAccount.focus();
            return;
        }
        if (!password) {
            showAuthAlert('请输入登录密码。');
            els.loginPassword.focus();
            return;
        }

        state.busy = true;
        App.setBusy(els.loginBtn, true, '登录中…');
        api('POST', '/api/auth/login', {account: account, password: password}).then(function (user) {
            state.busy = false;
            App.setBusy(els.loginBtn, false);
            els.loginPassword.value = '';
            if (!user || user.role !== 'admin') {
                showAuthAlert('该账号不是管理员，请使用管理员账号登录。');
                return;
            }
            showApp(user);
            App.toast('已登录，欢迎 ' + displayName(user) + '。', 'success');
        }).catch(function (failure) {
            state.busy = false;
            App.setBusy(els.loginBtn, false);
            showAuthAlert(messageOf(failure));
        });
    }

    function showAuthAlert(message) {
        els.authAlert.textContent = message;
        els.authAlert.hidden = false;
    }

    function onLogoutClick() {
        if (state.busy) {
            return;
        }
        state.busy = true;
        App.setBusy(els.logoutBtn, true, '退出中…');
        api('POST', '/api/auth/logout').then(function () {
            finishLogout('已退出登录，请使用管理员账号重新登录。');
            App.toast('已退出登录。', 'info');
        }).catch(function (failure) {
            if (failure && failure.code === -1) {
                state.busy = false;
                App.setBusy(els.logoutBtn, false);
                App.toast(messageOf(failure), 'error');
                return;
            }
            finishLogout('已退出登录，请使用管理员账号重新登录。');
        });
    }

    function finishLogout(hint) {
        App.setBusy(els.logoutBtn, false);
        showGate({hint: hint});
        els.loginAccount.value = '';
        els.loginPassword.value = '';
        els.authAlert.hidden = true;
        els.authAlert.textContent = '';
    }

    /* ----------------------------------------------------------------------
       待审列表
       ---------------------------------------------------------------------- */
    function loadPending(keepSelection) {
        if (state.loading) {
            return;
        }
        if (!keepSelection) {
            state.selected = {};
        }
        state.loading = true;
        els.loadingState.hidden = false;
        els.emptyState.hidden = true;
        els.errorState.hidden = true;
        els.tableWrap.hidden = true;
        syncSelectionUI();
        updatePagination();

        apiGetPending().then(function (page) {
            state.loading = false;
            var data = page && typeof page === 'object' ? page : {};
            state.total = toInt(data.total, 0);
            state.pageSize = Math.max(1, toInt(data.pageSize, state.pageSize));
            state.pageNum = Math.max(1, toInt(data.pageNum, state.pageNum));
            state.totalPages = Math.max(1, toInt(data.totalPages, Math.ceil(state.total / state.pageSize)));
            state.list = Array.isArray(data.list) ? data.list : [];

            // 审核后页数变少时自动回到上一页，避免停留在空页
            if (state.list.length === 0 && state.total > 0 && state.pageNum > 1) {
                state.pageNum = Math.min(state.pageNum - 1, state.totalPages);
                state.loading = false;
                loadPending(false);
                return;
            }

            var present = {};
            state.list.forEach(function (item) {
                present[String(item.id)] = true;
            });
            Object.keys(state.selected).forEach(function (key) {
                if (!present[key]) {
                    delete state.selected[key];
                }
            });

            renderPendingList();
            els.loadingState.hidden = true;
            if (state.list.length === 0) {
                els.emptyState.hidden = false;
                els.tableWrap.hidden = true;
            } else {
                els.emptyState.hidden = true;
                els.tableWrap.hidden = false;
            }
            syncSelectionUI();
            updatePagination();
        }).catch(function (failure) {
            state.loading = false;
            if (handleSessionFailure(failure)) {
                return;
            }
            els.loadingState.hidden = true;
            els.emptyState.hidden = true;
            els.tableWrap.hidden = true;
            els.errorState.hidden = false;
            els.loadErrorText.textContent = '待审列表加载失败：' + messageOf(failure);
            syncSelectionUI();
            updatePagination();
        });
    }

    function placeholderNode() {
        var span = document.createElement('span');
        span.className = 'admin-thumb-placeholder';
        span.textContent = '暂无封面';
        return span;
    }

    function coverSrc(url) {
        if (/^(https?:)?\/\//i.test(url)) {
            return url;
        }
        if (url.charAt(0) === '/') {
            return contextPath + url;
        }
        return contextPath + '/' + url;
    }

    function createCover(item) {
        var wrap = document.createElement('div');
        wrap.className = 'admin-thumb-wrap';
        var url = item && typeof item.coverUrl === 'string' ? trim(item.coverUrl) : '';
        if (!url) {
            wrap.appendChild(placeholderNode());
            return wrap;
        }
        var img = document.createElement('img');
        img.className = 'admin-thumb';
        img.alt = '';
        img.loading = 'lazy';
        img.addEventListener('error', function () {
            while (wrap.firstChild) {
                wrap.removeChild(wrap.firstChild);
            }
            wrap.appendChild(placeholderNode());
        });
        img.src = coverSrc(url);
        wrap.appendChild(img);
        return wrap;
    }

    function buildActionButton(action, item, text, className) {
        var button = document.createElement('button');
        button.type = 'button';
        button.className = className;
        button.setAttribute('data-action', action);
        button.setAttribute('data-item-id', String(item.id));
        button.textContent = text;
        return button;
    }

    function renderPendingList() {
        var body = els.pendingTbody;
        while (body.firstChild) {
            body.removeChild(body.firstChild);
        }

        state.list.forEach(function (item) {
            var tr = document.createElement('tr');
            var idKey = String(item.id);
            tr.setAttribute('data-item-id', idKey);
            if (state.selected[idKey]) {
                tr.classList.add('is-selected');
            }

            var tdCheck = document.createElement('td');
            var checkbox = document.createElement('input');
            checkbox.type = 'checkbox';
            checkbox.className = 'admin-row-check';
            checkbox.setAttribute('data-item-id', idKey);
            checkbox.checked = !!state.selected[idKey];
            checkbox.setAttribute('aria-label', '选择物品：' + (item.title || ('编号 ' + item.id)));
            tdCheck.appendChild(checkbox);
            tr.appendChild(tdCheck);

            var tdItem = document.createElement('td');
            var cell = document.createElement('div');
            cell.className = 'admin-item-cell';
            cell.appendChild(createCover(item));
            var info = document.createElement('div');
            info.className = 'admin-item-info';
            var title = document.createElement('span');
            title.className = 'admin-item-title';
            title.textContent = item.title || ('（未命名物品 #' + item.id + '）');
            var meta = document.createElement('div');
            meta.className = 'admin-item-meta';
            var metaParts = ['#' + item.id];
            if (item.categoryName) {
                metaParts.push(item.categoryName);
            }
            if (item.campus) {
                metaParts.push(item.campus);
            }
            meta.textContent = metaParts.join(' · ');
            info.appendChild(title);
            info.appendChild(meta);
            cell.appendChild(info);
            tdItem.appendChild(cell);
            tr.appendChild(tdItem);

            var tdTime = document.createElement('td');
            var time = document.createElement('span');
            time.className = 'admin-time';
            time.textContent = item.createdAt || '—';
            tdTime.appendChild(time);
            tr.appendChild(tdTime);

            var tdCredit = document.createElement('td');
            var credit = document.createElement('span');
            var hasCredit = item.publisherCreditScore !== null && item.publisherCreditScore !== undefined
                && item.publisherCreditScore !== '';
            credit.className = 'admin-credit' + (hasCredit ? '' : ' admin-credit--empty');
            credit.textContent = hasCredit ? String(item.publisherCreditScore) : '—';
            tdCredit.appendChild(credit);
            tr.appendChild(tdCredit);

            var tdViolation = document.createElement('td');
            var violation = document.createElement('span');
            var violationCount = toInt(item.violationCount, 0);
            violation.className = 'admin-violation' + (violationCount > 0 ? ' admin-violation--has' : '');
            violation.textContent = String(violationCount);
            tdViolation.appendChild(violation);
            tr.appendChild(tdViolation);

            var tdActions = document.createElement('td');
            tdActions.className = 'admin-col-actions';
            var actions = document.createElement('div');
            actions.className = 'admin-row-actions';
            actions.appendChild(buildActionButton('approve', item, '通过',
                'btn-app btn-app--primary btn-app--sm'));
            actions.appendChild(buildActionButton('reject', item, '驳回',
                'btn-app btn-app--ghost btn-app--sm admin-btn-danger'));
            tdActions.appendChild(actions);
            tr.appendChild(tdActions);

            body.appendChild(tr);
        });
    }

    function selectedIds() {
        var ids = [];
        state.list.forEach(function (item) {
            if (state.selected[String(item.id)]) {
                ids.push(item.id);
            }
        });
        return ids;
    }

    function syncSelectionUI() {
        var ids = state.list.map(function (item) {
            return String(item.id);
        });
        var selectedCount = 0;
        ids.forEach(function (id) {
            if (state.selected[id]) {
                selectedCount++;
            }
        });

        els.statSelected.textContent = String(selectedCount);
        els.batchCount.textContent = String(selectedCount);
        els.batchApproveBtn.disabled = selectedCount === 0 || state.loading || state.busy;

        var allSelected = ids.length > 0 && selectedCount === ids.length;
        var partiallySelected = selectedCount > 0 && selectedCount < ids.length;
        Array.prototype.forEach.call(els.selectAlls, function (checkbox) {
            checkbox.checked = allSelected;
            checkbox.indeterminate = partiallySelected;
            checkbox.disabled = ids.length === 0 || state.loading || state.busy;
        });

        Array.prototype.forEach.call(els.pendingTbody.querySelectorAll('.admin-row-check'), function (checkbox) {
            var id = checkbox.getAttribute('data-item-id');
            checkbox.checked = !!state.selected[id];
            checkbox.disabled = state.loading || state.busy;
            var row = checkbox.parentNode && checkbox.parentNode.parentNode;
            if (row && row.classList) {
                row.classList.toggle('is-selected', checkbox.checked);
            }
        });

        els.refreshBtn.disabled = state.loading || state.busy;
        els.retryBtn.disabled = state.loading || state.busy;
    }

    function updatePagination() {
        els.statTotal.textContent = String(state.total);
        els.statPage.textContent = String(state.pageNum);
        els.statPages.textContent = String(state.totalPages);
        els.pageInfo.textContent = String(state.pageNum);
        els.pagesInfo.textContent = String(state.totalPages);
        els.prevPageBtn.disabled = state.loading || state.busy || state.pageNum <= 1;
        els.nextPageBtn.disabled = state.loading || state.busy || state.pageNum >= state.totalPages;
    }

    function setBusy(busy) {
        state.busy = busy;
        syncSelectionUI();
        updatePagination();
    }

    function findItem(itemId) {
        for (var i = 0; i < state.list.length; i++) {
            if (String(state.list[i].id) === String(itemId)) {
                return state.list[i];
            }
        }
        return null;
    }

    function goPage(delta) {
        if (state.loading || state.busy) {
            return;
        }
        var target = state.pageNum + delta;
        if (target < 1 || target > state.totalPages) {
            return;
        }
        state.pageNum = target;
        state.selected = {};
        loadPending(false);
    }

    /* ----------------------------------------------------------------------
       审核通过弹窗
       ---------------------------------------------------------------------- */
    function dialogSupported(dialog) {
        return dialog && typeof dialog.showModal === 'function';
    }

    function openDialog(dialog) {
        if (!dialog) {
            return;
        }
        if (dialogSupported(dialog)) {
            if (!dialog.open) {
                dialog.showModal();
            }
        } else {
            dialog.setAttribute('open', 'open');
        }
    }

    function closeDialog(dialog) {
        if (!dialog || !dialog.open) {
            return;
        }
        if (typeof dialog.close === 'function') {
            dialog.close();
        } else {
            dialog.removeAttribute('open');
        }
    }

    function clearFieldError(element) {
        element.hidden = true;
        element.textContent = '';
    }

    function showFieldError(element, message) {
        element.textContent = message;
        element.hidden = false;
    }

    function openApproveDialog(ids, label) {
        if (state.busy || state.loading || !ids || !ids.length) {
            return;
        }
        state.pendingApprove = {
            ids: ids.slice(),
            label: label || ''
        };
        clearFieldError(els.approveError);
        if (ids.length === 1) {
            els.approveDialogTitle.textContent = '通过物品审核';
            els.approveDialogText.textContent = '确认通过物品' +
                (label ? '《' + label + '》' : ' #' + ids[0]) +
                '吗？通过后物品将进入在售状态。';
        } else {
            els.approveDialogTitle.textContent = '批量通过审核';
            els.approveDialogText.textContent = '将一次通过已选 ' + ids.length +
                ' 件物品。批量通过在同一事务内逐条条件更新，任一条状态已变化会整批回滚。';
        }
        els.approveReason.value = '审核通过';
        openDialog(els.approveDialog);
        window.setTimeout(function () {
            if (els.approveDialog.open) {
                els.approveReason.focus();
                els.approveReason.select();
            }
        }, 0);
    }

    function onApproveConfirm() {
        if (state.busy || !state.pendingApprove) {
            return;
        }
        var reason = trim(els.approveReason.value);
        clearFieldError(els.approveError);
        if (!reason) {
            showFieldError(els.approveError, '审核理由不能为空。');
            els.approveReason.focus();
            return;
        }
        if (reason.length > 255) {
            showFieldError(els.approveError, '审核理由不能超过 255 字。');
            els.approveReason.focus();
            return;
        }

        var pending = state.pendingApprove;
        var single = pending.ids.length === 1;
        setBusy(true);
        App.setBusy(els.approveConfirmBtn, true, single ? '通过中…' : '批量通过中…');

        var request;
        if (single) {
            request = api('POST', '/api/admin/items/' + encodeURIComponent(String(pending.ids[0])) + '/audit', {
                approved: true,
                reason: reason
            });
        } else {
            request = api('POST', '/api/admin/items/batch-approve', {
                itemIds: pending.ids,
                reason: reason
            });
        }

        request.then(function () {
            setBusy(false);
            App.setBusy(els.approveConfirmBtn, false);
            state.pendingApprove = null;
            closeDialog(els.approveDialog);
            App.toast(single ? '已通过该物品。' : '已通过 ' + pending.ids.length + ' 件物品。', 'success');
            loadPending(false);
        }).catch(function (failure) {
            setBusy(false);
            App.setBusy(els.approveConfirmBtn, false);
            if (handleSessionFailure(failure)) {
                return;
            }
            showFieldError(els.approveError, messageOf(failure));
            if (failure && failure.code === 30002) {
                // 状态已变化的物品不再有效，后台刷新列表供管理员核对
                loadPending(true);
            }
        });
    }

    /* ----------------------------------------------------------------------
       驳回弹窗
       ---------------------------------------------------------------------- */
    function openRejectDialog(item) {
        if (state.busy || state.loading || !item) {
            return;
        }
        state.pendingReject = {
            id: item.id,
            title: item.title || ('#' + item.id)
        };
        clearFieldError(els.rejectError);
        els.rejectReason.value = '';
        els.rejectTarget3.checked = true;
        els.rejectDialogText.textContent = '确认驳回《' + state.pendingReject.title +
            '》吗？请选择驳回后的物品状态，并填写驳回理由（必填）。';
        openDialog(els.rejectDialog);
        window.setTimeout(function () {
            if (els.rejectDialog.open) {
                els.rejectReason.focus();
            }
        }, 0);
    }

    function onRejectConfirm() {
        if (state.busy || !state.pendingReject) {
            return;
        }
        var reason = trim(els.rejectReason.value);
        clearFieldError(els.rejectError);
        if (!reason) {
            showFieldError(els.rejectError, '驳回理由不能为空。');
            els.rejectReason.focus();
            return;
        }
        if (reason.length > 255) {
            showFieldError(els.rejectError, '驳回理由不能超过 255 字。');
            els.rejectReason.focus();
            return;
        }

        var targetInput = document.querySelector('input[name="rejectTarget"]:checked');
        var targetStatus = targetInput ? Number(targetInput.value) : 3;
        if (targetStatus !== 3 && targetStatus !== 4) {
            showFieldError(els.rejectError, '驳回后状态只能为下架（3）或删除（4）。');
            return;
        }

        var pending = state.pendingReject;
        setBusy(true);
        App.setBusy(els.rejectConfirmBtn, true, '驳回中…');
        api('POST', '/api/admin/items/' + encodeURIComponent(String(pending.id)) + '/reject', {
            reason: reason,
            targetStatus: targetStatus
        }).then(function () {
            setBusy(false);
            App.setBusy(els.rejectConfirmBtn, false);
            state.pendingReject = null;
            closeDialog(els.rejectDialog);
            App.toast('已驳回《' + pending.title + '》，物品已' +
                (targetStatus === 4 ? '删除' : '下架') + '。', 'success');
            loadPending(false);
        }).catch(function (failure) {
            setBusy(false);
            App.setBusy(els.rejectConfirmBtn, false);
            if (handleSessionFailure(failure)) {
                return;
            }
            showFieldError(els.rejectError, messageOf(failure));
            if (failure && failure.code === 30002) {
                loadPending(true);
            }
        });
    }

    /* ----------------------------------------------------------------------
       举报处置
       ---------------------------------------------------------------------- */
    function onReportSubmit(event) {
        event.preventDefault();
        if (state.busy || state.loading) {
            return;
        }
        clearFieldError(els.reportError);

        var reportIdRaw = trim(els.reportId.value);
        if (!/^[1-9]\d*$/.test(reportIdRaw) || Number(reportIdRaw) > 2147483647) {
            showFieldError(els.reportError, '请输入有效的举报编号（正整数）。');
            els.reportId.focus();
            return;
        }
        var reason = trim(els.reportReason.value);
        if (!reason) {
            showFieldError(els.reportError, '处置理由不能为空。');
            els.reportReason.focus();
            return;
        }
        if (reason.length > 255) {
            showFieldError(els.reportError, '处置理由不能超过 255 字。');
            els.reportReason.focus();
            return;
        }
        var acceptedInput = document.querySelector('input[name="reportAccepted"]:checked');
        var accepted = !!(acceptedInput && acceptedInput.value === 'true');

        setBusy(true);
        App.setBusy(els.reportSubmitBtn, true, '提交中…');
        api('POST', '/api/admin/reports/' + encodeURIComponent(reportIdRaw) + '/handle', {
            accepted: accepted,
            reason: reason
        }).then(function () {
            setBusy(false);
            App.setBusy(els.reportSubmitBtn, false);
            els.reportId.value = '';
            els.reportReason.value = '';
            App.toast(accepted
                ? '举报已处置为成立：物品已下架，发布人已扣除 15 分。'
                : '举报已处置为不成立：举报已关闭，举报人已收到通知。', 'success', 3600);
            loadPending(false);
        }).catch(function (failure) {
            setBusy(false);
            App.setBusy(els.reportSubmitBtn, false);
            if (handleSessionFailure(failure)) {
                return;
            }
            showFieldError(els.reportError, messageOf(failure));
        });
    }

    /* ----------------------------------------------------------------------
       事件绑定
       ---------------------------------------------------------------------- */
    function bindEvents() {
        els.loginForm.addEventListener('submit', onLoginSubmit);
        els.logoutBtn.addEventListener('click', onLogoutClick);
        els.refreshBtn.addEventListener('click', function () {
            loadPending(false);
        });
        els.retryBtn.addEventListener('click', function () {
            loadPending(false);
        });
        els.prevPageBtn.addEventListener('click', function () {
            goPage(-1);
        });
        els.nextPageBtn.addEventListener('click', function () {
            goPage(1);
        });

        Array.prototype.forEach.call(els.selectAlls, function (checkbox) {
            checkbox.addEventListener('change', function () {
                if (state.loading || state.busy) {
                    return;
                }
                if (checkbox.checked) {
                    state.list.forEach(function (item) {
                        state.selected[String(item.id)] = true;
                    });
                } else {
                    state.selected = {};
                }
                syncSelectionUI();
            });
        });

        els.pendingTbody.addEventListener('change', function (event) {
            var target = event.target;
            if (!target || !target.classList || !target.classList.contains('admin-row-check')) {
                return;
            }
            var id = target.getAttribute('data-item-id');
            if (target.checked) {
                state.selected[id] = true;
            } else {
                delete state.selected[id];
            }
            syncSelectionUI();
        });

        els.pendingTbody.addEventListener('click', function (event) {
            var target = event.target;
            var button = target && target.closest ? target.closest('button[data-action]') : null;
            if (!button || state.loading || state.busy) {
                return;
            }
            var itemId = button.getAttribute('data-item-id');
            var item = findItem(itemId);
            if (!item) {
                return;
            }
            var action = button.getAttribute('data-action');
            if (action === 'approve') {
                openApproveDialog([item.id], item.title || ('#' + item.id));
            } else if (action === 'reject') {
                openRejectDialog(item);
            }
        });

        els.batchApproveBtn.addEventListener('click', function () {
            var ids = selectedIds();
            if (!ids.length) {
                return;
            }
            openApproveDialog(ids, '');
        });

        els.approveConfirmBtn.addEventListener('click', onApproveConfirm);
        els.rejectConfirmBtn.addEventListener('click', onRejectConfirm);
        els.reportForm.addEventListener('submit', onReportSubmit);

        Array.prototype.forEach.call(document.querySelectorAll('[data-close-dialog]'), function (button) {
            button.addEventListener('click', function () {
                if (state.busy) {
                    return;
                }
                closeDialog(button.closest('dialog'));
            });
        });

        [els.approveDialog, els.rejectDialog].forEach(function (dialog) {
            dialog.addEventListener('cancel', function (event) {
                if (state.busy) {
                    event.preventDefault();
                }
            });
            dialog.addEventListener('click', function (event) {
                if (event.target !== dialog || state.busy) {
                    return;
                }
                var rect = dialog.getBoundingClientRect();
                var inside = event.clientX >= rect.left && event.clientX <= rect.right &&
                    event.clientY >= rect.top && event.clientY <= rect.bottom;
                if (!inside) {
                    closeDialog(dialog);
                }
            });
        });

        els.approveDialog.addEventListener('close', function () {
            if (!state.busy) {
                state.pendingApprove = null;
                clearFieldError(els.approveError);
            }
        });
        els.rejectDialog.addEventListener('close', function () {
            if (!state.busy) {
                state.pendingReject = null;
                clearFieldError(els.rejectError);
            }
        });
    }

    function init() {
        cacheElements();
        bindEvents();
        loadSession();
    }

    $(init);
})(window, document, window.jQuery);
