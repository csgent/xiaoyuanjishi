(function (window, document, $) {
    'use strict';

    var $page = $('#searchPage');
    if (!$page.length) {
        return;
    }

    var PAGE_SIZE = 12;
    var MODE_TEXT = {exchange: '交换', consign: '寄售', charity: '公益'};
    var seq = 0;

    function esc(value) {
        return App.escapeHtml(value);
    }

    function fmtTime(value) {
        if (!value) {
            return '';
        }
        if (Object.prototype.toString.call(value) === '[object Array]') {
            return value[0] + '-' + ('0' + value[1]).slice(-2) + '-' + ('0' + value[2]).slice(-2)
                + ' ' + ('0' + value[3]).slice(-2) + ':' + ('0' + value[4]).slice(-2);
        }
        var text = String(value).replace('T', ' ');
        return text.length >= 10 ? text.substring(0, 10) : text;
    }

    function formatCondition(raw) {
        if (raw === null || raw === undefined) {
            return '';
        }
        var text = String(raw).trim();
        if (/^\d+$/.test(text)) {
            var level = parseInt(text, 10);
            if (level === 10) {
                return '全新';
            }
            if (level >= 1 && level <= 9) {
                return level + '成新';
            }
        }
        return text;
    }

    function formatPrice(price) {
        var n = Number(price);
        return isNaN(n) ? '0.00' : n.toFixed(2);
    }

    function imageUrl(value) {
        return App.imageUrl(value);
    }

    function readUrl() {
        var query = window.location.search || '';
        var q = {};
        $.each(query.replace(/^\?/, '').split('&'), function (_, pair) {
            if (!pair) {
                return;
            }
            var parts = pair.split('=');
            q[decodeURIComponent(parts[0])] = decodeURIComponent((parts.slice(1).join('=') || '').replace(/\+/g, ' '));
        });
        var sort = q.sort || 'latest';
        if (sort === 'priceAsc') {
            sort = 'price_asc';
        } else if (sort === 'credit') {
            sort = 'credit_desc';
        }
        return {
            keyword: q.keyword || '',
            categoryId: q.categoryId || '',
            conditionLevel: q.conditionLevel || '',
            minPrice: q.minPrice || '',
            maxPrice: q.maxPrice || '',
            campus: q.campus || '',
            sort: sort,
            pageNum: parseInt(q.pageNum, 10) > 0 ? parseInt(q.pageNum, 10) : 1
        };
    }

    var state = readUrl();

    function applyStateToForm() {
        $('#kw').val(state.keyword);
        $('#category').val(state.categoryId);
        if (state.categoryId && $('#category').val() !== state.categoryId) {
            $('#category').append($('<option></option>').val(state.categoryId).text('分类 #' + state.categoryId));
            $('#category').val(state.categoryId);
        }
        $('#condition').val(state.conditionLevel);
        if (state.conditionLevel && $('#condition').val() !== state.conditionLevel) {
            $('#condition').append($('<option></option>').val(state.conditionLevel).text(state.conditionLevel));
            $('#condition').val(state.conditionLevel);
        }
        $('#campus').val(state.campus);
        if (state.campus && $('#campus').val() !== state.campus) {
            $('#campus').append($('<option></option>').val(state.campus).text(state.campus));
            $('#campus').val(state.campus);
        }
        $('#minPrice').val(state.minPrice);
        $('#maxPrice').val(state.maxPrice);
        $('#searchSort').val(state.sort || 'latest');
    }

    function populateFilters(filters) {
        filters = filters || {};
        var $category = $('#category');
        $.each(filters.categories || [], function (_, category) {
            var label = category.label || ('分类 #' + category.id);
            if (category.parentId && category.parentId !== 0) {
                label = '　└ ' + label;
            }
            $category.append($('<option></option>').val(category.id).text(label));
        });
        var $condition = $('#condition');
        $.each(filters.conditions || [], function (_, option) {
            $condition.append($('<option></option>').val(option.value).text(option.label));
        });
        var $campus = $('#campus');
        $.each(filters.campuses || [], function (_, campus) {
            $campus.append($('<option></option>').val(campus).text(campus));
        });
        if (filters.keywordMaxLength && filters.keywordMaxLength > 0) {
            $('#kw').attr('maxlength', filters.keywordMaxLength);
        }
    }

    function buildParams() {
        var params = {pageNum: state.pageNum, pageSize: PAGE_SIZE};
        if (state.keyword) {
            params.keyword = state.keyword;
        }
        if (state.categoryId) {
            params.categoryId = state.categoryId;
        }
        if (state.conditionLevel) {
            params.conditionLevel = state.conditionLevel;
        }
        if (state.minPrice !== '') {
            params.minPrice = state.minPrice;
        }
        if (state.maxPrice !== '') {
            params.maxPrice = state.maxPrice;
        }
        if (state.campus) {
            params.campus = state.campus;
        }
        if (state.sort && state.sort !== 'latest') {
            params.sort = state.sort;
        }
        return params;
    }

    function syncUrl() {
        var params = buildParams();
        delete params.pageSize;
        if (params.sort === undefined) {
            delete params.sort;
        }
        var query = $.param(params);
        var next = window.location.pathname + (query ? '?' + query : '');
        if (window.history && window.history.replaceState) {
            window.history.replaceState(null, '', next);
        }
    }

    function cardHtml(item) {
        var mode = item.tradeMode || 'exchange';
        var modeKey = mode === 'exchange' ? 'swap' : mode;
        var price = mode === 'consign' ? '¥ ' + formatPrice(item.price) : (mode === 'charity' ? '免费' : '以物换物');
        var url = App.url('items/' + item.id);
        return '<article class="item-card">'
            + '<a class="item-card__media" href="' + esc(url) + '" data-track-item="' + esc(item.id) + '" data-track-action="view" aria-label="查看 ' + esc(item.title) + '">'
            + '<img src="' + esc(imageUrl(item.coverUrl)) + '" alt="' + esc(item.title) + '" loading="lazy">'
            + '<span class="mode-badge mode-badge--' + esc(modeKey) + '">' + esc(MODE_TEXT[mode] || '') + '</span>'
            + '</a>'
            + '<div class="item-card__body">'
            + '<div class="item-card__meta"><span class="condition-tag">' + esc(formatCondition(item.conditionLevel)) + '</span>'
            + '<span class="meta-dot" aria-hidden="true"></span><span>' + esc(item.campus || '') + '</span>'
            + '<span class="meta-dot" aria-hidden="true"></span><span>' + esc(fmtTime(item.createdAt)) + '</span></div>'
            + '<h3 class="item-card__title"><a href="' + esc(url) + '" data-track-item="' + esc(item.id) + '" data-track-action="view">' + esc(item.title) + '</a></h3>'
            + '<div class="item-card__meta" style="margin-bottom:8px"><span>' + esc(item.categoryName || '') + '</span></div>'
            + '<div class="item-card__footer"><div class="item-price"><strong>' + esc(price) + '</strong></div>'
            + '<div class="item-owner"><span class="avatar avatar--sm">' + esc((item.ownerName || '同').substring(0, 1)) + '</span>'
            + '<span>' + esc(item.ownerName || '') + '</span></div></div>'
            + '</div></article>';
    }

    function renderPager(data) {
        var $pager = $('#searchPager').empty();
        var totalPages = data.totalPages || 0;
        if (totalPages <= 1) {
            $pager.prop('hidden', true);
            return;
        }
        var current = data.pageNum || 1;
        if (data.hasPrevious) {
            $pager.append('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-page="' + (current - 1) + '">上一页</button>');
        }
        var start = Math.max(1, current - 2);
        var end = Math.min(totalPages, start + 4);
        start = Math.max(1, end - 4);
        for (var p = start; p <= end; p++) {
            $pager.append('<button type="button" class="btn-app btn-app--sm ' + (p === current ? 'btn-app--primary' : 'btn-app--ghost')
                + '" data-page="' + p + '">' + p + '</button>');
        }
        if (data.hasNext) {
            $pager.append('<button type="button" class="btn-app btn-app--ghost btn-app--sm" data-page="' + (current + 1) + '">下一页</button>');
        }
        $pager.append('<span class="search-summary">第 ' + current + ' / ' + totalPages + ' 页</span>');
        $pager.prop('hidden', false);
    }

    function render(data) {
        var items = data.list || [];
        var total = data.total || 0;
        $('#searchLoading').prop('hidden', true);
        $('#searchError').addClass('hidden').text('');

        if (!items.length) {
            $('#searchResults').empty();
            $('#searchPager').prop('hidden', true);
            $('#searchSummary').text('共找到 0 件闲置');
            var label = data.emptyReasonLabel || '没有找到匹配的物品';
            var text = data.emptyReason === 'FILTER_TOO_STRICT'
                ? '筛选条件有些严格，试试放宽分类、价格或成色。'
                : '换个关键词，或者看看全部闲置。';
            $('#searchEmptyTitle').text(label);
            $('#searchEmptyText').text(text);
            $('#searchEmpty').prop('hidden', false);
            return;
        }

        $('#searchEmpty').prop('hidden', true);
        var html = '';
        $.each(items, function (_, item) {
            html += cardHtml(item);
        });
        $('#searchResults').html(html);
        $('#searchSummary').text('共找到 ' + total + ' 件闲置' + (state.keyword ? '（关键词：' + state.keyword + '）' : ''));
        renderPager(data);
    }

    function load() {
        var token = ++seq;
        $('#searchLoading').prop('hidden', false);
        $('#searchEmpty').prop('hidden', true);
        $('#searchPager').prop('hidden', true);
        $('#searchError').addClass('hidden').text('');
        $('#searchResults').empty();
        syncUrl();
        App.get(App.url('api/items/search'), buildParams(), {silent: true})
            .then(function (data) {
                if (token !== seq) {
                    return;
                }
                render(data || {});
            })
            .catch(function (failure) {
                if (token !== seq) {
                    return;
                }
                $('#searchLoading').prop('hidden', true);
                $('#searchResults').empty();
                $('#searchSummary').text('搜索失败');
                $('#searchError').removeClass('hidden')
                    .text((failure && failure.message) || App.errorText(failure && failure.code) || '搜索失败，请稍后重试。');
            });
    }

    function readForm() {
        state.keyword = $.trim($('#kw').val() || '');
        state.categoryId = $('#category').val() || '';
        state.conditionLevel = $('#condition').val() || '';
        state.campus = $('#campus').val() || '';
        state.minPrice = $.trim($('#minPrice').val() || '');
        state.maxPrice = $.trim($('#maxPrice').val() || '');
        state.sort = $('#searchSort').val() || 'latest';
    }

    $('#searchForm').on('submit', function (event) {
        event.preventDefault();
        readForm();
        var min = state.minPrice === '' ? null : Number(state.minPrice);
        var max = state.maxPrice === '' ? null : Number(state.maxPrice);
        if (min !== null && (isNaN(min) || min < 0)) {
            App.toast('最低价格式不正确', 'warning');
            return;
        }
        if (max !== null && (isNaN(max) || max < 0)) {
            App.toast('最高价格式不正确', 'warning');
            return;
        }
        if (min !== null && max !== null && min > max) {
            App.toast('最低价不能高于最高价', 'warning');
            return;
        }
        state.pageNum = 1;
        load();
    });

    $('#searchSort').on('change', function () {
        readForm();
        state.pageNum = 1;
        load();
    });

    $('#searchPager').on('click', '[data-page]', function () {
        var page = parseInt($(this).attr('data-page'), 10);
        if (!page || page === state.pageNum) {
            return;
        }
        state.pageNum = page;
        load();
        if (window.scrollTo) {
            window.scrollTo({top: 0, behavior: 'smooth'});
        }
    });

    $(document).on('click.appSearchTrack', '[data-track-item]', function () {
        var id = $(this).attr('data-track-item');
        if (!id) {
            return;
        }
        try {
            if (navigator.sendBeacon && window.Blob) {
                var blob = new Blob([JSON.stringify({itemId: parseInt(id, 10), action: 'view'})], {type: 'application/json'});
                navigator.sendBeacon(App.url('api/track'), blob);
            }
        } catch (ignore) {
            // 忽略：上报失败不影响搜索。
        }
    });

    applyStateToForm();
    App.get(App.url('api/items/filters'), null, {silent: true})
        .then(populateFilters)
        .catch(function () { /* 筛选选项加载失败时仍可搜索 */ })
        .then(function () {
            applyStateToForm();
            load();
        });
})(window, document, window.jQuery);
