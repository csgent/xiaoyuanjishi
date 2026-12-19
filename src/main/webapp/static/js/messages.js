(function (window, document, $) {
    'use strict';

    var App = window.App;
    var $list = $('#messageList');
    if (!$list.length || !App) {
        return;
    }

    var TEMPLATE_LABEL = {
        ORDER_CONFIRMED: '流转确认',
        ORDER_MEET: '面交预约',
        ORDER_DONE: '流转完成',
        ORDER_CANCEL: '流转取消',
        ORDER_BREACH: '违约处理',
        AUDIT_RESULT: '审核结果',
        DONATION_RESULT: '捐赠结果',
        SKILL_INVITE: '技能邀约',
        REPORT_RESULT: '举报结果',
        REPORT_ACCEPTED: '举报处置',
        APPOINTMENT_REMINDER: '面交提醒',
        CREDIT_CHANGED: '信用变动'
    };

    function esc(value) {
        return App.escapeHtml(value);
    }

    function queryParam(name) {
        var match = new RegExp('[?&]' + name + '=([^&#]*)').exec(window.location.search || '');
        return match ? decodeURIComponent(match[1].replace(/\+/g, ' ')) : '';
    }

    var state = {
        read: queryParam('isRead'),
        pageNum: Math.max(1, parseInt(queryParam('pageNum'), 10) || 1)
    };

    function templateLabel(code) {
        return TEMPLATE_LABEL[code] || code || '系统消息';
    }

    function renderMessage(message) {
        var unread = Number(message.isRead) === 0;
        return '<article class="msg-item ' + (unread ? 'is-unread' : 'is-read') + '" data-id="' + message.id + '">'
            + '<span class="msg-item__dot" aria-hidden="true"></span>'
            + '<div class="msg-item__body">'
            + '<p class="msg-item__text">' + esc(message.content) + '</p>'
            + '<div class="msg-item__meta">'
            + '<span>' + esc(message.createdAt || '') + '</span>'
            + '<span>' + esc(templateLabel(message.templateCode)) + '</span>'
            + (message.bizNo ? '<span>单号 ' + esc(message.bizNo) + '</span>' : '')
            + '<span>' + (unread ? '未读' : '已读') + '</span>'
            + '</div>'
            + '</div>'
            + (unread ? '<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-read-id="' + message.id + '">标为已读</button>' : '')
            + '</article>';
    }

    function renderPager(data) {
        var $pager = $('#messagesPager').empty();
        var totalPages = data.totalPages || 0;
        var current = data.pageNum || 1;
        if (totalPages <= 1) {
            $pager.prop('hidden', true);
            return;
        }
        if (current > 1) {
            $pager.append('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-page="' + (current - 1) + '">上一页</button>');
        }
        var start = Math.max(1, current - 1);
        var end = Math.min(totalPages, start + 2);
        start = Math.max(1, end - 2);
        for (var page = start; page <= end; page++) {
            $pager.append('<button type="button" class="btn-app btn-app--sm ' + (page === current ? 'btn-app--primary' : 'btn-app--ghost')
                + '" data-page="' + page + '">' + page + '</button>');
        }
        if (current < totalPages) {
            $pager.append('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-page="' + (current + 1) + '">下一页</button>');
        }
        $pager.append('<span class="search-summary">第 ' + current + ' / ' + totalPages + ' 页</span>');
        $pager.prop('hidden', false);
    }

    function syncPills() {
        $('#messageFilters [data-read]').each(function () {
            $(this).toggleClass('is-active', $(this).attr('data-read') === state.read);
        });
    }

    function syncUrl() {
        if (!window.history || !window.history.replaceState) {
            return;
        }
        var params = [];
        if (state.read !== '') {
            params.push('isRead=' + encodeURIComponent(state.read));
        }
        if (state.pageNum > 1) {
            params.push('pageNum=' + state.pageNum);
        }
        window.history.replaceState(null, '', window.location.pathname + (params.length ? '?' + params.join('&') : ''));
    }

    function refreshHeaderBadge(unreadCount) {
        $('.icon-btn[data-action="messages"] .icon-btn__dot').remove();
        if (unreadCount > 0) {
            $('.icon-btn[data-action="messages"]').append('<span class="icon-btn__dot">' + unreadCount + '</span>');
        }
    }

    function load(pageNum) {
        if (pageNum) {
            state.pageNum = pageNum;
        }
        syncPills();
        $('#messagesError').addClass('hidden').text('');
        $('#messagesEmpty').prop('hidden', true);
        $('#messagesLoading').prop('hidden', false);
        $list.prop('hidden', true);

        var params = {pageNum: state.pageNum};
        if (state.read !== '') {
            params.isRead = Number(state.read);
        }
        App.get(App.url('api/messages'), params, {silent: true})
            .then(function (data) {
                data = data || {};
                var rows = data.list || [];
                var unreadCount = data.unreadCount || 0;
                var readCount = data.readCount || 0;
                $('#messagesLoading').prop('hidden', true);
                $('#messageCounts').text('未读 ' + unreadCount + ' 条 · 已读 ' + readCount + ' 条');
                $('#markAllReadBtn').prop('disabled', unreadCount === 0);
                refreshHeaderBadge(unreadCount);
                if (!rows.length && state.pageNum > 1 && data.total > 0) {
                    load(state.pageNum - 1);
                    return;
                }
                syncUrl();
                if (!rows.length) {
                    $list.empty().prop('hidden', true);
                    $('#messagesEmpty').prop('hidden', false);
                    var titles = {'0': '没有未读消息', '1': '还没有已读消息', '': '暂时没有消息'};
                    $('#messagesEmptyTitle').text(titles[state.read] || '暂时没有消息');
                    $('#messagesEmptyText').text(state.read === '0'
                        ? '所有消息都已经读过了。'
                        : (state.read === '1' ? '读过的消息会出现在这里。' : '有新的流转进度或审核结果时，我们会在这里通知你。'));
                    $('#messagesPager').prop('hidden', true);
                    return;
                }
                $list.html(rows.map(renderMessage).join('')).prop('hidden', false);
                renderPager(data);
            })
            .catch(function (failure) {
                $('#messagesLoading').prop('hidden', true);
                $('#messagesPager').prop('hidden', true);
                var $error = $('#messagesError');
                $error.removeClass('hidden').text((failure && failure.message) || App.errorText(failure && failure.code) || '加载失败，请稍后重试。');
            });
    }

    function markRead(ids, $button) {
        if (!ids || !ids.length) {
            return;
        }
        if ($button) {
            App.setBusy($button, true, '处理中…');
        }
        App.sendJson('PUT', App.url('api/messages/read'), {ids: ids}, {silent: true})
            .then(function () {
                App.toast('已标记为已读', 'success');
                load(state.pageNum);
            })
            .catch(function (failure) {
                if ($button) {
                    App.setBusy($button, false);
                }
                App.toast((failure && failure.message) || App.errorText(failure && failure.code) || '操作失败，请稍后重试。', 'error');
            });
    }

    $('#messageFilters').on('click', '[data-read]', function () {
        state.read = $(this).attr('data-read') || '';
        state.pageNum = 1;
        load(1);
    });

    $('#messagesPager').on('click', '[data-page]', function () {
        var page = parseInt($(this).attr('data-page'), 10);
        if (page >= 1) {
            load(page);
        }
    });

    $list.on('click', '[data-read-id]', function (event) {
        event.stopPropagation();
        var $button = $(this);
        markRead([parseInt($button.attr('data-read-id'), 10)], $button);
    });

    $list.on('click', '.msg-item.is-unread', function (event) {
        if ($(event.target).closest('button, a').length) {
            return;
        }
        markRead([parseInt($(this).attr('data-id'), 10)]);
    });

    $('#markAllReadBtn').on('click', function () {
        var $button = $(this);
        if ($button.prop('disabled')) {
            return;
        }
        App.setBusy($button, true, '处理中…');
        var guard = 0;

        function drain() {
            guard += 1;
            if (guard > 40) {
                throw {message: '未读消息较多，请稍后分批刷新处理。'};
            }
            return App.get(App.url('api/messages'), {isRead: 0, pageNum: 1, pageSize: 50}, {silent: true})
                .then(function (data) {
                    var rows = (data && data.list) || [];
                    if (!rows.length) {
                        return null;
                    }
                    var ids = [];
                    $.each(rows, function (_, row) {
                        if (row && row.id) {
                            ids.push(row.id);
                        }
                    });
                    if (!ids.length) {
                        return null;
                    }
                    return App.sendJson('PUT', App.url('api/messages/read'), {ids: ids}, {silent: true})
                        .then(function (result) {
                            if (!result || Number(result.updated) === 0) {
                                throw {message: '消息状态未更新，请刷新页面后重试。'};
                            }
                            return drain();
                        });
                });
        }

        Promise.resolve()
            .then(drain)
            .then(function () {
                App.setBusy($button, false);
                App.toast('未读消息已全部标为已读', 'success');
                load(state.pageNum);
            })
            .catch(function (failure) {
                App.setBusy($button, false);
                App.toast((failure && failure.message) || App.errorText(failure && failure.code) || '操作失败，请稍后重试。', 'error');
            });
    });

    load(state.pageNum);
})(window, document, window.jQuery);
