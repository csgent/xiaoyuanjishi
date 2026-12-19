(function (window, document, $) {
    'use strict';

    var App = window.App;
    var $list = $('#ordersList');
    if (!$list.length || !App) {
        return;
    }

    var STATUS_TEXT = {0: '待确认', 1: '已确认', 2: '待面交', 3: '已完成', 4: '已取消', 5: '已违约'};
    var STATUS_CLASS = {0: 'tag--warn', 1: 'tag--info', 2: 'tag--info', 3: '', 4: 'tag--muted', 5: 'tag--danger'};

    function esc(value) {
        return App.escapeHtml(value);
    }

    function queryParam(name) {
        var match = new RegExp('[?&]' + name + '=([^&#]*)').exec(window.location.search || '');
        return match ? decodeURIComponent(match[1].replace(/\+/g, ' ')) : '';
    }

    var state = {
        status: queryParam('status'),
        pageNum: Math.max(1, parseInt(queryParam('pageNum'), 10) || 1)
    };

    function pad2(value) {
        return (value < 10 ? '0' : '') + value;
    }

    function formatLocalDateTime(date) {
        return date.getFullYear() + '-' + pad2(date.getMonth() + 1) + '-' + pad2(date.getDate())
            + 'T' + pad2(date.getHours()) + ':' + pad2(date.getMinutes());
    }

    function defaultSlot() {
        var start = new Date();
        start.setMinutes(start.getMinutes() + 60, 0, 0);
        start.setMinutes(Math.ceil(start.getMinutes() / 30) * 30, 0, 0);
        var end = new Date(start.getTime() + 30 * 60000);
        return {start: formatLocalDateTime(start), end: formatLocalDateTime(end)};
    }

    function statusTag(status) {
        var cls = STATUS_CLASS[status];
        return '<span class="tag ' + (cls || '') + '">' + esc(STATUS_TEXT[status] || ('状态 ' + status)) + '</span>';
    }

    function itemRow(label, title) {
        return '<div class="order-item"><span>' + esc(label) + '</span><b>' + esc(title || '—') + '</b></div>';
    }

    function itemsHtml(order) {
        var isInitiator = order.role === 'initiator';
        if (Number(order.mode) === 1) {
            return itemRow(isInitiator ? '想获得的寄售物品' : '我寄售的物品', order.targetItemTitle);
        }
        return itemRow('我拿出的物品', isInitiator ? order.myItemTitle : order.targetItemTitle)
            + itemRow('对方拿出的物品', isInitiator ? order.targetItemTitle : order.myItemTitle);
    }

    function appointmentFormHtml(order) {
        var slot = defaultSlot();
        return '<form class="panel appointment-form hidden" data-appointment-form data-order-id="' + order.id + '" hidden>'
            + '<h4 style="margin:0 0 10px;font-size:15px">预约面交</h4>'
            + '<div class="form-grid">'
            + '<div class="field"><label class="field__label" for="slotStart-' + order.id + '">开始时间<span class="req">*</span></label>'
            + '<input type="datetime-local" class="control" id="slotStart-' + order.id + '" name="slotStart" required value="' + slot.start + '"></div>'
            + '<div class="field"><label class="field__label" for="slotEnd-' + order.id + '">结束时间<span class="req">*</span></label>'
            + '<input type="datetime-local" class="control" id="slotEnd-' + order.id + '" name="slotEnd" required value="' + slot.end + '"></div>'
            + '<div class="field field--full"><label class="field__label" for="place-' + order.id + '">面交地点<span class="req">*</span></label>'
            + '<input type="text" class="control" id="place-' + order.id + '" name="place" maxlength="50" required placeholder="例如：校本部图书馆一楼大厅"></div>'
            + '</div>'
            + '<p class="field__hint">开始时间需晚于当前时间，结束时间需晚于开始时间。建议选择校内公共场所面交，并携带物品按时到场。</p>'
            + '<div class="form-actions"><button type="submit" class="btn-app btn-app--primary btn-app--sm">提交预约</button>'
            + '<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-action="toggle-appointment">收起</button></div>'
            + '</form>';
    }

    function actionHtml(order) {
        var status = Number(order.orderStatus);
        var actions = [];
        if (status === 0 && order.role === 'receiver') {
            actions.push('<button type="button" class="btn-app btn-app--primary btn-app--sm" data-action="confirm" data-id="' + order.id + '">确认流转</button>');
        }
        if (status === 1) {
            actions.push('<button type="button" class="btn-app btn-app--primary btn-app--sm" data-action="toggle-appointment" data-id="' + order.id + '">预约面交</button>');
        }
        if (status === 2) {
            actions.push('<a class="btn-app btn-app--primary btn-app--sm" href="' + esc(App.url('appointments')) + '">去面交核销</a>');
        }
        if (status === 0 || status === 1 || status === 2) {
            actions.push('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-action="cancel" data-id="' + order.id + '">取消流转</button>');
        }
        if (!actions.length) {
            return '';
        }
        return '<div class="row-card__actions">' + actions.join('') + '</div>';
    }

    function renderOrder(order) {
        var status = Number(order.orderStatus);
        var isInitiator = order.role === 'initiator';
        var modeText = Number(order.mode) === 1 ? '寄售' : '以物换物';
        var html = '<article class="row-card" data-order-id="' + order.id + '">'
            + '<div class="row-card__main">'
            + '<div class="row-card__body">'
            + '<h3 class="row-card__title">流转单 ' + esc(order.orderNo || ('#' + order.id)) + '</h3>'
            + '<div class="row-card__meta">'
            + statusTag(status)
            + '<span>' + esc(isInitiator ? '我发起' : '我接收') + '</span>'
            + '<span>' + esc(modeText) + '</span>'
            + '<span>创建于 ' + esc(order.createdAt || '') + '</span>'
            + (order.finishTime ? '<span>结束于 ' + esc(order.finishTime) + '</span>' : '')
            + '</div>'
            + '<div class="order-items">' + itemsHtml(order) + '</div>'
            + (order.endReason ? '<p class="field__hint" style="margin:10px 0 0">结束原因：' + esc(order.endReason) + '</p>' : '')
            + '</div>'
            + '</div>'
            + actionHtml(order)
            + (status === 1 ? appointmentFormHtml(order) : '')
            + '</article>';
        return html;
    }

    function renderPager(data) {
        var $pager = $('#ordersPager').empty();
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
        $('#orderFilters [data-status]').each(function () {
            $(this).toggleClass('is-active', $(this).attr('data-status') === state.status);
        });
    }

    function syncUrl() {
        if (!window.history || !window.history.replaceState) {
            return;
        }
        var params = [];
        if (state.status !== '') {
            params.push('status=' + encodeURIComponent(state.status));
        }
        if (state.pageNum > 1) {
            params.push('pageNum=' + state.pageNum);
        }
        window.history.replaceState(null, '', window.location.pathname + (params.length ? '?' + params.join('&') : ''));
    }

    function load(pageNum) {
        if (pageNum) {
            state.pageNum = pageNum;
        }
        syncPills();
        $('#ordersError').addClass('hidden').text('');
        $('#ordersEmpty').prop('hidden', true);
        $('#ordersLoading').prop('hidden', false);
        $list.prop('hidden', true);

        var params = {pageNum: state.pageNum};
        if (state.status !== '') {
            params.status = Number(state.status);
        }
        App.get(App.url('api/orders/mine'), params, {silent: true})
            .then(function (data) {
                data = data || {};
                var orders = data.list || [];
                $('#ordersLoading').prop('hidden', true);
                $('#ordersSummary').text('共 ' + (data.total || 0) + ' 张流转单');
                if (!orders.length && state.pageNum > 1 && data.total > 0) {
                    load(state.pageNum - 1);
                    return;
                }
                syncUrl();
                if (!orders.length) {
                    $list.empty().prop('hidden', true);
                    $('#ordersEmpty').prop('hidden', false);
                    $('#ordersEmptyTitle').text(state.status === '' ? '还没有流转单' : '该状态下没有流转单');
                    $('#ordersEmptyText').text(state.status === ''
                        ? '在闲置集市看中合适的物品后，可以在物品详情页发起交换或寄售。'
                        : '可以切换到其他状态看看。');
                    $('#ordersPager').prop('hidden', true);
                    return;
                }
                $list.html(orders.map(renderOrder).join('')).prop('hidden', false);
                renderPager(data);
            })
            .catch(function (failure) {
                $('#ordersLoading').prop('hidden', true);
                $('#ordersPager').prop('hidden', true);
                var $error = $('#ordersError');
                $error.removeClass('hidden').text((failure && failure.message) || App.errorText(failure && failure.code) || '加载失败，请稍后重试。');
            });
    }

    $('#orderFilters').on('click', '[data-status]', function () {
        state.status = $(this).attr('data-status') || '';
        state.pageNum = 1;
        load(1);
    });

    $('#ordersPager').on('click', '[data-page]', function () {
        var page = parseInt($(this).attr('data-page'), 10);
        if (page >= 1) {
            load(page);
        }
    });

    $list.on('click', '[data-action="confirm"]', function () {
        var $btn = $(this);
        var id = $btn.attr('data-id');
        App.confirm({
            title: '确认流转',
            text: '确认后流转单进入“已确认”，请与对方约定面交时间与地点。',
            confirmText: '确认流转',
            danger: false
        }).then(function (confirmed) {
            if (!confirmed) {
                return;
            }
            App.setBusy($btn, true, '确认中…');
            App.sendJson('POST', App.url('api/orders/' + id + '/confirm'), {}, {silent: true})
                .then(function () {
                    App.setBusy($btn, false);
                    App.toast('已确认流转，请预约面交', 'success');
                    load(state.pageNum);
                })
                .catch(function (failure) {
                    App.setBusy($btn, false);
                    App.toast((failure && failure.message) || App.errorText(failure && failure.code) || '确认失败，请稍后重试。', 'error');
                });
        });
    });

    $list.on('click', '[data-action="cancel"]', function () {
        var $btn = $(this);
        var id = $btn.attr('data-id');
        var reason = window.prompt('请填写取消原因（最多 255 个字）：', '协商一致取消');
        if (reason === null) {
            return;
        }
        reason = $.trim(reason);
        if (!reason) {
            reason = '用户取消';
        }
        if (reason.length > 255) {
            App.toast('取消原因不能超过 255 个字', 'warning');
            return;
        }
        App.confirm({
            title: '取消流转单',
            text: '确认取消这张流转单吗？取消后占用的物品将恢复在售' + (reason ? '，取消原因：“' + reason + '”。' : '。'),
            confirmText: '确认取消'
        }).then(function (confirmed) {
            if (!confirmed) {
                return;
            }
            App.setBusy($btn, true, '取消中…');
            App.sendJson('POST', App.url('api/orders/' + id + '/cancel'), {reason: reason}, {silent: true})
                .then(function () {
                    App.setBusy($btn, false);
                    App.toast('流转单已取消', 'success');
                    load(state.pageNum);
                })
                .catch(function (failure) {
                    App.setBusy($btn, false);
                    App.toast((failure && failure.message) || App.errorText(failure && failure.code) || '取消失败，请稍后重试。', 'error');
                });
        });
    });

    $list.on('click', '[data-action="toggle-appointment"]', function () {
        var $trigger = $(this);
        var $card = $trigger.closest('.row-card');
        var $form = $card.find('[data-appointment-form]');
        if (!$form.length) {
            return;
        }
        var willShow = $form.hasClass('hidden');
        $list.find('[data-appointment-form]').addClass('hidden').attr('hidden', 'hidden');
        if (willShow) {
            $form.removeClass('hidden').removeAttr('hidden');
            $form.find('input[name="place"]').trigger('focus');
            if ($form.find('input[name="slotStart"]').val() === '') {
                var slot = defaultSlot();
                $form.find('input[name="slotStart"]').val(slot.start);
                $form.find('input[name="slotEnd"]').val(slot.end);
            }
        }
    });

    $list.on('submit', '[data-appointment-form]', function (event) {
        event.preventDefault();
        var $form = $(this);
        var orderId = parseInt($form.attr('data-order-id'), 10);
        var slotStart = $.trim($form.find('input[name="slotStart"]').val() || '');
        var slotEnd = $.trim($form.find('input[name="slotEnd"]').val() || '');
        var place = $.trim($form.find('input[name="place"]').val() || '');
        if (!slotStart || !slotEnd) {
            App.toast('请填写完整的开始与结束时间', 'warning');
            return;
        }
        if (slotEnd <= slotStart) {
            App.toast('结束时间必须晚于开始时间', 'warning');
            return;
        }
        if (new Date(slotStart).getTime() <= Date.now()) {
            App.toast('开始时间必须晚于当前时间', 'warning');
            return;
        }
        if (!place) {
            App.toast('请填写面交地点', 'warning');
            return;
        }
        if (place.length > 50) {
            App.toast('面交地点不能超过 50 个字', 'warning');
            return;
        }
        var $submit = $form.find('button[type="submit"]');
        App.setBusy($submit, true, '提交中…');
        App.sendJson('POST', App.url('api/appointments'), {
            orderId: orderId,
            slotStart: slotStart,
            slotEnd: slotEnd,
            place: place
        }, {silent: true})
            .then(function () {
                App.setBusy($submit, false);
                App.toast('面交预约已创建，请按约定时间到场', 'success');
                load(state.pageNum);
            })
            .catch(function (failure) {
                App.setBusy($submit, false);
                App.toast((failure && failure.message) || App.errorText(failure && failure.code) || '预约失败，请稍后重试。', 'error');
            });
    });

    load(state.pageNum);
})(window, document, window.jQuery);
