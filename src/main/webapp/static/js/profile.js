(function (window, document) {
    'use strict';

    var App = window.App;
    if (!App) {
        return;
    }

    var RECORD_PAGE_SIZE = 5;
    var RECORD_TYPES = ['item', 'order', 'donation', 'skill'];
    var RECORD_TYPE_LABELS = {
        item: '闲置物品',
        order: '流转单',
        donation: '公益捐赠',
        skill: '技能'
    };
    var RECORD_TYPE_ICONS = {
        item: '物',
        order: '单',
        donation: '捐',
        skill: '技'
    };
    var RECORD_EMPTY_COPY = {
        item: {
            title: '还没有闲置物品记录',
            text: '发布一件闲置，让它继续在校园里流转。'
        },
        order: {
            title: '还没有流转单记录',
            text: '发起或接收一次流转后，记录会出现在这里。'
        },
        donation: {
            title: '还没有公益捐赠记录',
            text: '参与一次公益捐赠，让爱心在校园里传递。'
        },
        skill: {
            title: '还没有技能记录',
            text: '写下你能提供的技能或想学会的技能，等待一次互助匹配。'
        }
    };
    var AUTH_TEXT = {
        0: '未认证',
        1: '已认证',
        2: '审核驳回'
    };
    var AVATAR_PATTERN = /^(https?:\/\/[^\s]+|\/(?!\/)[^\s]*)$/i;
    var FIELD_ERRORS = {
        editNickname: 'editNicknameError',
        editCampus: 'editCampusError',
        editAvatar: 'editAvatarError',
        editPhone: 'editPhoneError'
    };

    var state = {
        profile: null,
        activeType: 'item',
        pages: {item: 1, order: 1, donation: 1, skill: 1},
        totalPages: {item: 0, order: 0, donation: 0, skill: 0},
        sequence: 0,
        loading: false,
        saving: false,
        dirty: false
    };

    function byId(id) {
        return document.getElementById(id);
    }

    function trimmed(value) {
        if (value === null || value === undefined) {
            return '';
        }
        return String(value).trim();
    }

    function toNumber(value, fallback) {
        var number = Number(value);
        return isFinite(number) ? number : fallback;
    }

    function isSafeUrl(value) {
        var url = trimmed(value);
        return url !== '' && AVATAR_PATTERN.test(url);
    }

    function avatarInitial(nickname) {
        var text = trimmed(nickname);
        if (!text) {
            return '我';
        }
        if (typeof Array.from === 'function') {
            var first = Array.from(text)[0];
            if (first) {
                return first.toUpperCase();
            }
        }
        return text.charAt(0).toUpperCase();
    }

    function setText(id, value, fallback) {
        var element = byId(id);
        if (!element) {
            return;
        }
        if (value === null || value === undefined || value === '') {
            element.textContent = fallback || '';
        } else {
            element.textContent = String(value);
        }
    }

    function setInputValue(id, value) {
        var input = byId(id);
        if (input) {
            input.value = value === null || value === undefined ? '' : String(value);
        }
    }

    /* ------------------------------------------------------------------
       个人资料渲染
       ------------------------------------------------------------------ */
    function renderAvatar(profile) {
        var host = byId('profileAvatar');
        if (!host) {
            return;
        }
        host.textContent = '';
        var initial = avatarInitial(profile.nickname);
        if (isSafeUrl(profile.avatar)) {
            var image = document.createElement('img');
            image.alt = '';
            image.decoding = 'async';
            image.addEventListener('error', function () {
                host.textContent = '';
                var text = document.createElement('span');
                text.textContent = initial;
                host.appendChild(text);
            });
            image.src = trimmed(profile.avatar);
            host.appendChild(image);
        } else {
            var text = document.createElement('span');
            text.textContent = initial;
            host.appendChild(text);
        }
    }

    function renderHeader(profile) {
        var displayName = trimmed(profile.nickname) || '未设置昵称';
        var initial = avatarInitial(profile.nickname);
        var names = document.querySelectorAll('.avatar-btn__name, .profile-menu__head strong');
        var avatars = document.querySelectorAll('.avatar--header, .profile-menu__head .avatar');
        var scores = document.querySelectorAll('.credit-chip strong');
        var chip = document.querySelector('.credit-chip');
        var i;

        for (i = 0; i < names.length; i++) {
            names[i].textContent = displayName;
        }
        for (i = 0; i < avatars.length; i++) {
            avatars[i].textContent = initial;
        }
        for (i = 0; i < scores.length; i++) {
            scores[i].textContent = String(profile.creditScore);
        }
        if (chip) {
            chip.setAttribute('title', '信用分 ' + profile.creditScore + '，点击查看规则');
        }
    }

    function authStatusClass(status) {
        if (status === 1) {
            return 'is-approved';
        }
        if (status === 2) {
            return 'is-rejected';
        }
        if (status === 0) {
            return 'is-pending';
        }
        return 'is-unknown';
    }

    function renderProfile(profile) {
        var data = profile || {};
        state.profile = data;

        setText('profileNickname', data.nickname, '未设置昵称');
        setText('profileAccount', data.account, '');
        setText('profileCollege', data.college, '未填写学院');
        setText('profileRoleLabel', data.roleLabel, '');
        setText('profileCreditScore', data.creditScore, '0');
        setText('profileLevel', data.level, '');
        setText('profileStudentNo', data.studentNo, '未填写');
        setInputValue('readonlyStudentNo', data.studentNo || '');
        setInputValue('readonlyAuthStatus', data.authStatusText || '');

        var status = data.authStatus === null || data.authStatus === undefined
            ? -1
            : toNumber(data.authStatus, -1);
        var badge = byId('authBadge');
        if (badge) {
            badge.className = 'profile-badge ' + authStatusClass(status);
            badge.textContent = trimmed(data.authStatusText) || AUTH_TEXT[status] || '未知状态';
        }

        var guide = byId('authGuide');
        var verifiedNote = byId('authVerifiedNote');
        var guideButton = byId('authGuideBtn');
        var guideDetail = byId('authGuideDetail');

        if (guide) {
            guide.hidden = status === 1;
        }
        if (verifiedNote) {
            verifiedNote.hidden = status !== 1;
        }
        if (status === 1 && guideDetail) {
            guideDetail.hidden = true;
            if (guideButton) {
                guideButton.setAttribute('aria-expanded', 'false');
            }
        }
        setText('authGuideTitle',
            status === 2 ? '重新提交学生认证' : '完成学生认证',
            '完成学生认证');
        setText('authGuideText',
            status === 2
                ? '认证申请未通过，请核对学号与学院信息后重新提交。'
                : '完成认证后将点亮校园身份标识，并解锁更多流转权益。',
            '完成认证后将点亮校园身份标识，并解锁更多流转权益。');
        if (guideButton) {
            guideButton.textContent = guideDetail && !guideDetail.hidden ? '收起' : '去认证';
        }

        renderAvatar(data);
        renderHeader(data);
    }

    function fillForm(profile) {
        var data = profile || {};
        setInputValue('editNickname', data.nickname);
        setInputValue('editCampus', data.campus);
        setInputValue('editAvatar', data.avatar);
        setInputValue('editPhone', data.phone);
        setInputValue('readonlyStudentNo', data.studentNo);
        setInputValue('readonlyAuthStatus', data.authStatusText);
    }

    function loadProfile() {
        return App.get(App.url('api/profile'), null, {silent: true})
            .then(function (data) {
                if (!data) {
                    return;
                }
                renderProfile(data);
                if (!state.dirty) {
                    fillForm(data);
                }
            })
            .catch(function (failure) {
                var message = failure && failure.message
                    ? failure.message
                    : '个人资料加载失败，请稍后重试。';
                App.toast(message, 'error');
                setSaveStatus('个人资料加载失败，请刷新页面后重试。', 'error');
            });
    }

    /* ------------------------------------------------------------------
       学生认证引导
       ------------------------------------------------------------------ */
    function bindAuthGuide() {
        var button = byId('authGuideBtn');
        var detail = byId('authGuideDetail');
        if (!button || !detail) {
            return;
        }
        button.addEventListener('click', function () {
            var willOpen = detail.hidden;
            detail.hidden = !willOpen;
            button.setAttribute('aria-expanded', willOpen ? 'true' : 'false');
            button.textContent = willOpen ? '收起' : '去认证';
        });
    }

    /* ------------------------------------------------------------------
       编辑资料表单
       ------------------------------------------------------------------ */
    function setSaveStatus(message, kind) {
        var element = byId('profileSaveStatus');
        if (!element) {
            return;
        }
        element.textContent = message || '';
        element.classList.remove('is-success', 'is-error');
        if (kind === 'success') {
            element.classList.add('is-success');
        } else if (kind === 'error') {
            element.classList.add('is-error');
        }
    }

    function setFieldError(inputId, errorId, message) {
        var input = byId(inputId);
        var error = byId(errorId);
        if (input) {
            input.setAttribute('aria-invalid', 'true');
        }
        if (error) {
            error.textContent = message;
        }
    }

    function clearFieldErrors() {
        var inputs = Object.keys(FIELD_ERRORS);
        var i;
        for (i = 0; i < inputs.length; i++) {
            var input = byId(inputs[i]);
            var error = byId(FIELD_ERRORS[inputs[i]]);
            if (input) {
                input.removeAttribute('aria-invalid');
            }
            if (error) {
                error.textContent = '';
            }
        }
    }

    function validateProfileForm() {
        clearFieldErrors();
        var nickname = trimmed(byId('editNickname').value);
        var campus = trimmed(byId('editCampus').value);
        var avatar = trimmed(byId('editAvatar').value);
        var phone = trimmed(byId('editPhone').value);
        var valid = true;

        if (!nickname) {
            setFieldError('editNickname', 'editNicknameError', '请输入昵称');
            valid = false;
        } else if (nickname.length > 50) {
            setFieldError('editNickname', 'editNicknameError', '昵称不能超过 50 个字');
            valid = false;
        }

        if (!campus) {
            setFieldError('editCampus', 'editCampusError', '请输入校区');
            valid = false;
        } else if (campus.length > 30) {
            setFieldError('editCampus', 'editCampusError', '校区不能超过 30 个字');
            valid = false;
        }

        if (avatar.length > 255) {
            setFieldError('editAvatar', 'editAvatarError', '头像地址不能超过 255 个字符');
            valid = false;
        } else if (avatar && !AVATAR_PATTERN.test(avatar)) {
            setFieldError('editAvatar', 'editAvatarError', '头像地址需以 http://、https:// 或 / 开头，且不能包含空格');
            valid = false;
        }

        if (phone.length > 20) {
            setFieldError('editPhone', 'editPhoneError', '联系方式不能超过 20 个字符');
            valid = false;
        }

        if (!valid) {
            return null;
        }
        return {
            nickname: nickname,
            avatar: avatar,
            campus: campus,
            phone: phone
        };
    }

    function saveProfile() {
        if (state.saving) {
            return;
        }
        var payload = validateProfileForm();
        if (!payload) {
            setSaveStatus('请检查表单中标出的问题后再保存。', 'error');
            var firstInvalid = document.querySelector('#profileForm [aria-invalid="true"]');
            if (firstInvalid) {
                firstInvalid.focus();
            }
            return;
        }

        var button = byId('profileSaveBtn');
        state.saving = true;
        if (button) {
            button.disabled = true;
            button.textContent = '保存中…';
        }
        setSaveStatus('正在保存…', '');

        App.request({
            url: App.url('api/profile'),
            method: 'PUT',
            contentType: 'application/json; charset=utf-8',
            processData: false,
            data: JSON.stringify(payload),
            silent: true
        }).then(function (data) {
            state.dirty = false;
            renderProfile(data);
            fillForm(data);
            setSaveStatus('资料已保存。', 'success');
            App.toast('个人资料已更新', 'success');
        }).catch(function (failure) {
            var message = failure && failure.message
                ? failure.message
                : '保存失败，请稍后重试。';
            setSaveStatus(message, 'error');
        }).then(function () {
            state.saving = false;
            if (button) {
                button.disabled = false;
                button.textContent = '保存修改';
            }
        });
    }

    function bindProfileForm() {
        var form = byId('profileForm');
        if (!form) {
            return;
        }

        form.addEventListener('submit', function (event) {
            event.preventDefault();
            saveProfile();
        });

        form.addEventListener('input', function (event) {
            state.dirty = true;
            var target = event.target;
            if (target && target.id && FIELD_ERRORS[target.id]) {
                target.removeAttribute('aria-invalid');
                var error = byId(FIELD_ERRORS[target.id]);
                if (error) {
                    error.textContent = '';
                }
            }
            setSaveStatus('', '');
        });

        var resetButton = byId('profileResetBtn');
        if (resetButton) {
            resetButton.addEventListener('click', function () {
                clearFieldErrors();
                setSaveStatus('', '');
                if (state.profile) {
                    fillForm(state.profile);
                }
                state.dirty = false;
                var nicknameInput = byId('editNickname');
                if (nicknameInput) {
                    nicknameInput.focus();
                }
            });
        }
    }

    /* ------------------------------------------------------------------
       四类业务记录
       ------------------------------------------------------------------ */
    function createStateBox(title, text, extraClass) {
        var box = document.createElement('div');
        box.className = 'record-state' + (extraClass ? ' ' + extraClass : '');
        if (title) {
            var strong = document.createElement('strong');
            strong.textContent = title;
            box.appendChild(strong);
        }
        if (text) {
            var paragraph = document.createElement('p');
            paragraph.textContent = text;
            box.appendChild(paragraph);
        }
        return box;
    }

    function addMeta(meta, label, value) {
        var text = trimmed(value);
        if (!text) {
            return;
        }
        var item = document.createElement('span');
        item.className = 'record-card__meta-item';
        var labelElement = document.createElement('span');
        labelElement.className = 'record-card__meta-label';
        labelElement.textContent = label + '：';
        var valueElement = document.createElement('span');
        valueElement.textContent = text;
        item.appendChild(labelElement);
        item.appendChild(valueElement);
        meta.appendChild(item);
    }

    function buildRecordCard(rawItem, type) {
        var item = rawItem || {};
        var card = document.createElement('article');
        card.className = 'record-card record-card--' + type;
        card.setAttribute('role', 'listitem');

        var icon = document.createElement('div');
        icon.className = 'record-card__icon';
        icon.setAttribute('aria-hidden', 'true');
        if (type === 'item' && isSafeUrl(item.coverUrl)) {
            var image = document.createElement('img');
            image.alt = '';
            image.loading = 'lazy';
            image.addEventListener('error', function () {
                if (image.parentNode === icon) {
                    icon.removeChild(image);
                }
                icon.textContent = RECORD_TYPE_ICONS[type] || '记';
            });
            image.src = trimmed(item.coverUrl);
            icon.appendChild(image);
        } else {
            icon.textContent = RECORD_TYPE_ICONS[type] || '记';
        }

        var body = document.createElement('div');
        body.className = 'record-card__body';

        var top = document.createElement('div');
        top.className = 'record-card__top';
        var title = document.createElement('h3');
        title.className = 'record-card__title';
        title.textContent = trimmed(item.title) || (RECORD_TYPE_LABELS[type] + '记录');
        top.appendChild(title);

        var statusText = trimmed(item.statusText);
        if (statusText) {
            var status = document.createElement('span');
            status.className = 'record-card__status';
            status.textContent = statusText;
            top.appendChild(status);
        }
        body.appendChild(top);

        var subtitleText = trimmed(item.subtitle);
        if (subtitleText) {
            var subtitle = document.createElement('p');
            subtitle.className = 'record-card__subtitle';
            subtitle.textContent = subtitleText;
            body.appendChild(subtitle);
        }

        var meta = document.createElement('div');
        meta.className = 'record-card__meta';

        if (type === 'order') {
            addMeta(meta, '换出物品', item.myItemTitle);
            addMeta(meta, '目标物品', item.targetItemTitle);
        } else if (type === 'donation') {
            addMeta(meta, '凭证号', item.credentialNo);
            addMeta(meta, '捐赠用途', item.purpose);
        } else if (type === 'skill') {
            addMeta(meta, '联系渠道', item.channels);
        }

        var createdAt = trimmed(item.createdAt);
        if (createdAt) {
            var time = document.createElement('span');
            time.className = 'record-card__time';
            time.textContent = createdAt;
            meta.appendChild(time);
        }
        if (meta.childNodes.length > 0) {
            body.appendChild(meta);
        }

        card.appendChild(icon);
        card.appendChild(body);
        return card;
    }

    function updateRecordTabs() {
        var tabs = document.querySelectorAll('[data-record-type]');
        var i;
        for (i = 0; i < tabs.length; i++) {
            var selected = tabs[i].getAttribute('data-record-type') === state.activeType;
            if (selected) {
                tabs[i].classList.add('is-active');
            } else {
                tabs[i].classList.remove('is-active');
            }
            tabs[i].setAttribute('aria-selected', selected ? 'true' : 'false');
            tabs[i].setAttribute('tabindex', selected ? '0' : '-1');
        }
    }

    function switchRecordType(type) {
        if (!Object.prototype.hasOwnProperty.call(RECORD_TYPE_LABELS, type) || type === state.activeType) {
            return;
        }
        state.activeType = type;
        updateRecordTabs();
        var panel = byId('recordPanel');
        if (panel) {
            panel.setAttribute('aria-labelledby', 'recordTab-' + type);
        }
        loadRecords();
    }

    function bindRecordTabs() {
        var tabs = document.querySelectorAll('[data-record-type]');
        var i;
        for (i = 0; i < tabs.length; i++) {
            (function (tab) {
                tab.addEventListener('click', function () {
                    switchRecordType(tab.getAttribute('data-record-type'));
                });
                tab.addEventListener('keydown', function (event) {
                    var key = event.key;
                    var currentType = tab.getAttribute('data-record-type');
                    var index = RECORD_TYPES.indexOf(currentType);
                    if (index < 0) {
                        return;
                    }
                    var nextIndex;
                    if (key === 'ArrowRight' || key === 'ArrowDown') {
                        nextIndex = (index + 1) % RECORD_TYPES.length;
                    } else if (key === 'ArrowLeft' || key === 'ArrowUp') {
                        nextIndex = (index - 1 + RECORD_TYPES.length) % RECORD_TYPES.length;
                    } else if (key === 'Home') {
                        nextIndex = 0;
                    } else if (key === 'End') {
                        nextIndex = RECORD_TYPES.length - 1;
                    } else {
                        return;
                    }
                    event.preventDefault();
                    var nextTab = document.querySelector('[data-record-type="' + RECORD_TYPES[nextIndex] + '"]');
                    if (nextTab) {
                        nextTab.focus();
                        switchRecordType(RECORD_TYPES[nextIndex]);
                    }
                });
            })(tabs[i]);
        }
    }

    function disableRecordPager() {
        var previous = byId('recordPrev');
        var next = byId('recordNext');
        if (previous) {
            previous.disabled = true;
        }
        if (next) {
            next.disabled = true;
        }
    }

    function updateRecordPager(pageNum, totalPages) {
        var previous = byId('recordPrev');
        var next = byId('recordNext');
        var info = byId('recordPageInfo');
        if (previous) {
            previous.disabled = pageNum <= 1;
        }
        if (next) {
            next.disabled = totalPages === 0 || pageNum >= totalPages;
        }
        if (info) {
            info.textContent = totalPages === 0
                ? '暂无记录'
                : '第 ' + pageNum + ' / ' + totalPages + ' 页';
        }
    }

    function renderRecordPage(type, data) {
        var host = byId('recordList');
        if (!host) {
            return;
        }
        var list = data && Array.isArray(data.list) ? data.list : [];
        var total = Math.max(0, toNumber(data && data.total, 0));
        var totalPages = Math.max(0, toNumber(data && data.totalPages,
            total > 0 ? Math.ceil(total / RECORD_PAGE_SIZE) : 0));
        if (total > 0 && totalPages === 0) {
            totalPages = Math.ceil(total / RECORD_PAGE_SIZE);
        }
        var pageNum = Math.max(1, toNumber(data && data.pageNum, state.pages[type] || 1));

        if (totalPages > 0 && pageNum > totalPages) {
            state.pages[type] = totalPages;
            loadRecords();
            return;
        }
        if (totalPages === 0) {
            pageNum = 1;
        }

        state.pages[type] = pageNum;
        state.totalPages[type] = totalPages;
        host.setAttribute('aria-busy', 'false');
        host.textContent = '';

        if (list.length === 0) {
            var emptyCopy = RECORD_EMPTY_COPY[type];
            host.appendChild(createStateBox(emptyCopy.title, emptyCopy.text));
        } else {
            var i;
            for (i = 0; i < list.length; i++) {
                host.appendChild(buildRecordCard(list[i], type));
            }
        }

        setText('recordTotal', '共 ' + total + ' 条');
        updateRecordPager(pageNum, totalPages);
    }

    function renderRecordError(failure) {
        var host = byId('recordList');
        if (!host) {
            return;
        }
        host.setAttribute('aria-busy', 'false');
        host.textContent = '';
        var message = failure && failure.message
            ? failure.message
            : '记录加载失败，请稍后重试。';
        var box = createStateBox('记录加载失败', message, 'record-state--error');
        var retry = document.createElement('button');
        retry.type = 'button';
        retry.className = 'btn-app btn-app--ghost btn-app--sm';
        retry.textContent = '重新加载';
        retry.addEventListener('click', function () {
            loadRecords();
        });
        box.appendChild(retry);
        host.appendChild(box);
        setText('recordTotal', '加载失败');
        var info = byId('recordPageInfo');
        if (info) {
            info.textContent = '—';
        }
        disableRecordPager();
    }

    function loadRecords() {
        var host = byId('recordList');
        if (!host) {
            return;
        }
        var type = state.activeType;
        var page = state.pages[type] || 1;
        var sequence = ++state.sequence;
        state.loading = true;
        host.setAttribute('aria-busy', 'true');
        host.textContent = '';
        host.appendChild(createStateBox('', '正在加载' + RECORD_TYPE_LABELS[type] + '记录…'));
        disableRecordPager();

        App.get(App.url('api/profile/records'), {
            type: type,
            pageNum: page,
            pageSize: RECORD_PAGE_SIZE
        }, {silent: true}).then(function (data) {
            if (sequence !== state.sequence) {
                return;
            }
            state.loading = false;
            renderRecordPage(type, data || {});
        }).catch(function (failure) {
            if (sequence !== state.sequence) {
                return;
            }
            state.loading = false;
            renderRecordError(failure);
        });
    }

    function bindRecordPager() {
        var previous = byId('recordPrev');
        var next = byId('recordNext');
        if (previous) {
            previous.addEventListener('click', function () {
                if (state.loading) {
                    return;
                }
                var type = state.activeType;
                var page = state.pages[type] || 1;
                if (page > 1) {
                    state.pages[type] = page - 1;
                    loadRecords();
                }
            });
        }
        if (next) {
            next.addEventListener('click', function () {
                if (state.loading) {
                    return;
                }
                var type = state.activeType;
                var page = state.pages[type] || 1;
                if (page < (state.totalPages[type] || 0)) {
                    state.pages[type] = page + 1;
                    loadRecords();
                }
            });
        }
    }

    function init() {
        if (!byId('profileApp')) {
            return;
        }
        bindAuthGuide();
        bindProfileForm();
        bindRecordTabs();
        bindRecordPager();
        updateRecordTabs();
        loadProfile();
        loadRecords();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})(window, document);
