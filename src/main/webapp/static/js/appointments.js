(function (window, document, $) {
    'use strict';

    var App = window.App;
    var $list = $('#appointmentsList');
    if (!$list.length || !App) {
        return;
    }

    var STATUS_TEXT = {0: '待核销', 1: '已核销', 2: '已取消'};
    var STATUS_CLASS = {0: 'tag--warn', 1: '', 2: 'tag--muted'};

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

    function statusTag(status) {
        var cls = STATUS_CLASS[status];
        return '<span class="tag ' + (cls || '') + '">' + esc(STATUS_TEXT[status] || ('状态 ' + status)) + '</span>';
    }

    function renderAppointment(item) {
        var status = Number(item.status);
        var html = '<article class="row-card" data-appointment-id="' + item.id + '">'
            + '<div class="row-card__main">'
            + '<div class="row-card__body">'
            + '<h3 class="row-card__title">流转单 ' + esc(item.orderNo || ('#' + item.orderId)) + '</h3>'
            + '<div class="row-card__meta">'
            + statusTag(status)
            + '<span>面交时间：' + esc(item.slotStart || '') + ' ~ ' + esc(item.slotEnd || '') + '</span>'
            + '<span>创建于 ' + esc(item.createdAt || '') + '</span>'
            + '</div>'
            + '<div class="order-items">'
            + '<div class="order-item"><span>面交地点</span><b>' + esc(item.place || '—') + '</b></div>'
            + (status === 0
                ? '<div class="order-item"><span>核销码（请出示给对方）</span><b class="verify-code" data-verify-code>' + esc(item.verifyCode || '—') + '</b></div>'
                : '')
            + '</div>'
            + '</div>'
            + '</div>';
        if (status === 0) {
            html += '<div class="row-card__actions">'
                + '<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-action="cancel" data-id="' + item.id + '">取消预约</button>'
                + '</div>';
        }
        html += '</article>';
        return html;
    }

    function renderPager(data) {
        var $pager = $('#appointmentsPager').empty();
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
        $('#appointmentFilters [data-status]').each(function () {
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
        $('#appointmentsError').addClass('hidden').text('');
        $('#appointmentsEmpty').prop('hidden', true);
        $('#appointmentsLoading').prop('hidden', false);
        $list.prop('hidden', true);

        var params = {pageNum: state.pageNum};
        if (state.status !== '') {
            params.status = Number(state.status);
        }
        App.get(App.url('api/appointments/mine'), params, {silent: true})
            .then(function (data) {
                data = data || {};
                var rows = data.list || [];
                $('#appointmentsLoading').prop('hidden', true);
                $('#appointmentsSummary').text('共 ' + (data.total || 0) + ' 条预约');
                if (!rows.length && state.pageNum > 1 && data.total > 0) {
                    load(state.pageNum - 1);
                    return;
                }
                syncUrl();
                if (!rows.length) {
                    $list.empty().prop('hidden', true);
                    $('#appointmentsEmpty').prop('hidden', false);
                    $('#appointmentsEmptyTitle').text(state.status === '' ? '还没有面交预约' : '该状态下没有预约');
                    $('#appointmentsEmptyText').text(state.status === ''
                        ? '流转单被对方确认后，可以在流转单里预约面交时间与地点。'
                        : '可以切换到其他状态看看。');
                    $('#appointmentsPager').prop('hidden', true);
                    return;
                }
                $list.html(rows.map(renderAppointment).join('')).prop('hidden', false);
                renderPager(data);
            })
            .catch(function (failure) {
                $('#appointmentsLoading').prop('hidden', true);
                $('#appointmentsPager').prop('hidden', true);
                var $error = $('#appointmentsError');
                $error.removeClass('hidden').text((failure && failure.message) || App.errorText(failure && failure.code) || '加载失败，请稍后重试。');
            });
    }

    $('#appointmentFilters').on('click', '[data-status]', function () {
        state.status = $(this).attr('data-status') || '';
        state.pageNum = 1;
        load(1);
    });

    $('#appointmentsPager').on('click', '[data-page]', function () {
        var page = parseInt($(this).attr('data-page'), 10);
        if (page >= 1) {
            load(page);
        }
    });

    $list.on('click', '[data-action="cancel"]', function () {
        var $btn = $(this);
        var id = $btn.attr('data-id');
        App.confirm({
            title: '取消预约',
            text: '取消后预约名额会被释放，流转单也会按当前状态处理。距开始时间不足 1 小时的预约不能取消，确定继续吗？',
            confirmText: '确认取消预约'
        }).then(function (confirmed) {
            if (!confirmed) {
                return;
            }
            App.setBusy($btn, true, '取消中…');
            App.sendJson('POST', App.url('api/appointments/' + id + '/cancel'), {}, {silent: true})
                .then(function () {
                    App.setBusy($btn, false);
                    App.toast('预约已取消', 'success');
                    load(state.pageNum);
                })
                .catch(function (failure) {
                    App.setBusy($btn, false);
                    App.toast((failure && failure.message) || App.errorText(failure && failure.code) || '取消失败，请稍后重试。', 'error');
                });
        });
    });

    $('#verifyForm').on('submit', function (event) {
        event.preventDefault();
        var $form = $(this);
        var verifyCode = $.trim($('#verifyCode').val() || '');
        var $error = $('#verifyError');
        $error.addClass('hidden').text('');
        if (!verifyCode) {
            $error.removeClass('hidden').text('请输入对方提供的核销码。');
            $('#verifyCode').trigger('focus');
            return;
        }
        var $btn = $('#verifyBtn');
        App.setBusy($btn, true, '核销中…');
        App.sendJson('POST', App.url('api/appointments/verify'), {verifyCode: verifyCode}, {silent: true})
            .then(function () {
                App.setBusy($btn, false);
                $form[0].reset();
                App.toast('核销成功，流转单已完成', 'success');
                load(state.pageNum);
            })
            .catch(function (failure) {
                App.setBusy($btn, false);
                $error.removeClass('hidden').text((failure && failure.message) || App.errorText(failure && failure.code) || '核销失败，请核对核销码后重试。');
            });
    });

    load(state.pageNum);
})(window, document, window.jQuery);
