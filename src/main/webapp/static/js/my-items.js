(function (window, document, $) {
    'use strict';

    var App = window.App;
    var $list = $('#myItemsList');
    if (!$list.length || !App) {
        return;
    }

    var STATUS_TEXT = {0: '待审核', 1: '在售', 2: '已锁定', 3: '已下架', 4: '已删除'};
    var STATUS_CLASS = {0: 'tag--warn', 1: '', 2: 'tag--info', 3: 'tag--muted', 4: 'tag--muted'};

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

    function modeText(mode) {
        if (mode === 'consign') {
            return '寄售';
        }
        if (mode === 'charity') {
            return '公益捐赠';
        }
        return '以物换物';
    }

    function conditionText(value) {
        var text = String(value === null || value === undefined ? '' : value);
        if (text === '10') {
            return '全新';
        }
        if (/^[1-9]$/.test(text)) {
            return text + '成新';
        }
        return text || '成色未知';
    }

    function priceText(item) {
        if (item.tradeMode === 'exchange') {
            return item.expectItem ? ('期望换：' + item.expectItem) : '以物换物';
        }
        if (item.tradeMode === 'charity') {
            return '公益免费';
        }
        return item.price === null || item.price === undefined ? '价格待定' : ('¥ ' + Number(item.price).toFixed(2));
    }

    function statusTag(status) {
        var cls = STATUS_CLASS[status];
        return '<span class="tag ' + (cls || '') + '">' + esc(STATUS_TEXT[status] || ('状态 ' + status)) + '</span>';
    }

    function actionHtml(item) {
        var status = Number(item.status);
        var id = item.id;
        var actions = [];
        if (status !== 4) {
            actions.push('<a class="btn-app btn-app--ghost btn-app--sm" href="' + esc(App.url('items/' + id)) + '">查看详情</a>');
        }
        if (status === 0 || status === 1 || status === 3) {
            actions.push('<a class="btn-app btn-app--ghost btn-app--sm" href="' + esc(App.url('items/' + id + '/edit')) + '">编辑</a>');
        }
        if (status === 0) {
            actions.push('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-action="status" data-target="3" data-id="' + id + '">撤回审核</button>');
        } else if (status === 1) {
            actions.push('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-action="status" data-target="3" data-id="' + id + '">下架</button>');
        } else if (status === 3) {
            actions.push('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-action="status" data-target="1" data-id="' + id + '">重新上架</button>');
        }
        if (status === 0 || status === 1 || status === 3) {
            actions.push('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-action="delete" data-id="' + id + '">删除</button>');
        }
        if (!actions.length) {
            return '';
        }
        return '<div class="row-card__actions">' + actions.join('') + '</div>';
    }

    function renderItem(item) {
        var cover = item.coverUrl || (item.images && item.images[0]) || '';
        return '<article class="row-card" data-id="' + item.id + '">'
            + '<div class="row-card__main">'
            + '<img class="row-card__thumb" src="' + esc(App.imageUrl(cover)) + '" alt="' + esc(item.title) + '" loading="lazy">'
            + '<div class="row-card__body">'
            + '<h3 class="row-card__title"><a href="' + esc(App.url('items/' + item.id)) + '">' + esc(item.title) + '</a></h3>'
            + '<div class="row-card__meta">'
            + statusTag(item.status)
            + '<span class="mode-badge mode-badge--' + esc(item.tradeMode) + '">' + esc(modeText(item.tradeMode)) + '</span>'
            + '<span>' + esc(conditionText(item.conditionLevel)) + '</span>'
            + '<span>' + esc(item.categoryName || '未分类') + '</span>'
            + (item.campus ? '<span>' + esc(item.campus) + '</span>' : '')
            + '<span>' + esc(priceText(item)) + '</span>'
            + '<span>发布于 ' + esc(item.createdAt || '') + '</span>'
            + '</div>'
            + '</div>'
            + '</div>'
            + actionHtml(item)
            + '</article>';
    }

    function renderPager(data) {
        var $pager = $('#myItemsPager').empty();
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

    function showEmpty() {
        var titles = {
            '0': '没有待审核的物品',
            '1': '没有在售的物品',
            '2': '没有被锁定的物品',
            '3': '没有已下架的物品',
            '4': '没有已删除的物品'
        };
        $('#myItemsEmptyTitle').text(titles[state.status] || '这里还没有物品');
        $('#myItemsEmptyText').text(state.status === ''
            ? '发布你的第一件闲置，让它继续在校园里流动。'
            : '可以切换到其他状态看看，或发布一件新的闲置。');
        $('#myItemsEmpty').prop('hidden', false);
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

    function syncPills() {
        $('#myItemFilters [data-status]').each(function () {
            $(this).toggleClass('is-active', $(this).attr('data-status') === state.status);
        });
    }

    function load(pageNum) {
        if (pageNum) {
            state.pageNum = pageNum;
        }
        syncPills();
        $('#myItemsError').addClass('hidden').text('');
        $('#myItemsEmpty').prop('hidden', true);
        $('#myItemsLoading').prop('hidden', false);
        $list.prop('hidden', true);

        var params = {pageNum: state.pageNum};
        if (state.status !== '') {
            params.status = Number(state.status);
        }
        App.get(App.url('api/items/mine'), params, {silent: true})
            .then(function (data) {
                data = data || {};
                var items = data.list || [];
                $('#myItemsLoading').prop('hidden', true);
                $('#myItemsSummary').text('共 ' + (data.total || 0) + ' 件');
                if (!items.length && state.pageNum > 1 && data.total > 0) {
                    load(state.pageNum - 1);
                    return;
                }
                syncUrl();
                if (!items.length) {
                    $list.empty().prop('hidden', true);
                    showEmpty();
                    $('#myItemsPager').prop('hidden', true);
                    return;
                }
                $list.html(items.map(renderItem).join('')).prop('hidden', false);
                renderPager(data);
            })
            .catch(function (failure) {
                $('#myItemsLoading').prop('hidden', true);
                $('#myItemsPager').prop('hidden', true);
                var $error = $('#myItemsError');
                $error.removeClass('hidden').text((failure && failure.message) || App.errorText(failure && failure.code) || '加载失败，请稍后重试。');
            });
    }

    $('#myItemFilters').on('click', '[data-status]', function () {
        state.status = $(this).attr('data-status') || '';
        state.pageNum = 1;
        load(1);
    });

    $('#myItemsPager').on('click', '[data-page]', function () {
        var page = parseInt($(this).attr('data-page'), 10);
        if (page >= 1) {
            load(page);
        }
    });

    $list.on('click', '[data-action="status"]', function () {
        var $btn = $(this);
        var id = $btn.attr('data-id');
        var target = parseInt($btn.attr('data-target'), 10);
        var label = target === 1 ? '重新上架' : $btn.text();
        var text = target === 1
            ? '确认重新上架这件物品吗？上架后将重新出现在闲置集市中。'
            : ($btn.text() === '撤回审核'
                ? '确认撤回审核吗？撤回后物品将变为已下架，可随时重新上架。'
                : '确认下架这件物品吗？下架后买家将无法在集市中看到它。');
        App.confirm({title: label, text: text, confirmText: '确认' + label, danger: false})
            .then(function (confirmed) {
                if (!confirmed) {
                    return;
                }
                App.setBusy($btn, true);
                App.sendJson('PUT', App.url('api/items/' + id + '/status'), {status: target}, {silent: true})
                    .then(function () {
                        App.setBusy($btn, false);
                        App.toast(target === 1 ? '已重新上架' : '物品状态已更新', 'success');
                        load(state.pageNum);
                    })
                    .catch(function (failure) {
                        App.setBusy($btn, false);
                        App.toast((failure && failure.message) || App.errorText(failure && failure.code) || '操作失败，请稍后重试。', 'error');
                    });
            });
    });

    $list.on('click', '[data-action="delete"]', function () {
        var $btn = $(this);
        var id = $btn.attr('data-id');
        App.confirm({
            title: '删除物品',
            text: '删除后物品将不再显示，且无法恢复。确定要删除这件物品吗？',
            confirmText: '确认删除'
        }).then(function (confirmed) {
            if (!confirmed) {
                return;
            }
            App.setBusy($btn, true);
            App.del(App.url('api/items/' + id), null, {silent: true})
                .then(function () {
                    App.setBusy($btn, false);
                    App.toast('物品已删除', 'success');
                    load(state.pageNum);
                })
                .catch(function (failure) {
                    App.setBusy($btn, false);
                    App.toast((failure && failure.message) || App.errorText(failure && failure.code) || '删除失败，请稍后重试。', 'error');
                });
        });
    });

    load(state.pageNum);
})(window, document, window.jQuery);
