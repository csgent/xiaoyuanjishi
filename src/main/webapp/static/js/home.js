/* ==========================================================================
   CampusLoop · 首页
   服务端渲染首屏，分页/筛选走 /api/items
   ========================================================================== */
(function (window, document, $) {
    'use strict';

    if (!$ || !window.App) {
        return;
    }

    var state = {
        pageNum: 1,
        mode: 'all',
        categoryId: 0,
        pendingPage: 1,
        hasContent: false,
        loading: false,
        seq: 0
    };

    var $grid = $('#itemGrid');
    var $pagerWrap = $('#pagerWrap');
    var $empty = $('#emptyState');
    var $error = $('#listError');
    var $errorDetail = $error.find('[data-error-detail]');
    var $skeleton = $('#listLoading');
    var $loadingBar = $('#listLoadingBar');
    var $retry = $('#retryLoad');
    var cardTemplate = document.getElementById('itemCardTemplate');

    if (!$grid.length) {
        return;
    }

    var PAGE_SIZE = parseInt($grid.attr('data-page-size'), 10) || 6;
    state.pageNum = parseInt($grid.attr('data-page'), 10) || 1;
    state.mode = $grid.attr('data-mode') || 'all';
    state.categoryId = parseInt($grid.attr('data-category'), 10) || 0;
    state.pendingPage = state.pageNum;
    state.hasContent = $grid.find('.item-card').length > 0;
    setMode(state.mode);
    setCategory(state.categoryId);

    if (!state.hasContent) {
        $grid.prop('hidden', true);
        $empty.prop('hidden', false);
        $pagerWrap.prop('hidden', true);
    }

    /* ----------------------------------------------------------------------
       卡片
       ---------------------------------------------------------------------- */
    function createCard(item) {
        var $card = $($(cardTemplate).html().trim());
        var detailUrl = App.url('/items/' + item.id);

        $card.find('[data-item-link]').attr('href', detailUrl).attr('data-item-link', item.id);
        $card.find('[data-item-link]')
            .attr('data-track-item', item.id)
            .attr('data-track-action', 'view');
        $card.find('.item-card__media').attr('aria-label', '查看 ' + (item.title || '闲置'));

        var $img = $card.find('.item-card__media img');
        $img.attr('src', App.imageUrl(item.coverUrl))
            .attr('alt', item.title || '闲置物品');
        $img.on('error', function () {
            $(this).off('error').attr('src', App.url('/static/img/empty-box.svg'));
        });

        $card.find('.mode-badge')
            .addClass('mode-badge--' + (item.modeKey || 'swap'))
            .text(item.modeLabel || '');

        $card.find('.condition-tag').text(item.conditionLevel || '');
        $card.find('.js-campus').text(item.campus || '');
        $card.find('.js-time').text(item.timeLabel || '');

        $card.find('.item-card__title a').text(item.title || '未命名闲置');
        $card.find('.item-price')
            .addClass(item.priceClass || '')
            .find('strong').text(item.priceLabel || '');
        $card.find('.item-price__note').text(item.priceNote || '');
        $card.find('.item-owner .avatar').text(item.ownerInitial || '同');
        $card.find('.js-owner').text(item.ownerName || '');

        return $card;
    }

    function renderCards(items) {
        var fragment = document.createDocumentFragment();
        $.each(items || [], function (_, item) {
            fragment.appendChild(createCard(item)[0]);
        });
        $grid.empty().append(fragment);
    }

    /* ----------------------------------------------------------------------
       分页
       ---------------------------------------------------------------------- */
    function buildPageButton(label, page) {
        var a = document.createElement('a');
        a.className = 'pager__page';
        a.href = '?pageNum=' + page;
        a.setAttribute('data-page', String(page));
        a.textContent = String(label);
        return a;
    }

    function buildPager(pageNum, totalPages, total) {
        var nav = document.createElement('nav');
        nav.className = 'pager';
        nav.setAttribute('data-pager', '');
        nav.setAttribute('aria-label', '列表分页');

        if (pageNum > 1) {
            var prev = document.createElement('a');
            prev.className = 'pager__btn';
            prev.href = '?pageNum=' + (pageNum - 1);
            prev.setAttribute('data-page', String(pageNum - 1));
            prev.setAttribute('rel', 'prev');
            prev.innerHTML = '<svg width="15" height="15" viewBox="0 0 16 16" fill="none" aria-hidden="true">' +
                '<path d="m9.5 3.5-4 4.5 4 4.5" stroke="currentColor" stroke-width="1.6" ' +
                'stroke-linecap="round" stroke-linejoin="round"/></svg>上一页';
            nav.appendChild(prev);
        } else {
            var prevDisabled = document.createElement('span');
            prevDisabled.className = 'pager__btn is-disabled';
            prevDisabled.setAttribute('aria-disabled', 'true');
            prevDisabled.textContent = '上一页';
            nav.appendChild(prevDisabled);
        }

        var pages = document.createElement('div');
        pages.className = 'pager__pages';

        var start = Math.max(1, pageNum - 2);
        var end = Math.min(totalPages, start + 4);
        if (end - start < 4) {
            start = Math.max(1, end - 4);
        }

        if (start > 1) {
            pages.appendChild(buildPageButton(1, 1));
            if (start > 2) {
                var leftGap = document.createElement('span');
                leftGap.className = 'pager__ellipsis';
                leftGap.textContent = '…';
                pages.appendChild(leftGap);
            }
        }

        for (var p = start; p <= end; p += 1) {
            if (p === pageNum) {
                var current = document.createElement('span');
                current.className = 'pager__page is-active';
                current.setAttribute('aria-current', 'page');
                current.textContent = String(p);
                pages.appendChild(current);
            } else {
                pages.appendChild(buildPageButton(p, p));
            }
        }

        if (end < totalPages) {
            if (end < totalPages - 1) {
                var rightGap = document.createElement('span');
                rightGap.className = 'pager__ellipsis';
                rightGap.textContent = '…';
                pages.appendChild(rightGap);
            }
            pages.appendChild(buildPageButton(totalPages, totalPages));
        }

        nav.appendChild(pages);

        if (pageNum < totalPages) {
            var next = document.createElement('a');
            next.className = 'pager__btn';
            next.href = '?pageNum=' + (pageNum + 1);
            next.setAttribute('data-page', String(pageNum + 1));
            next.setAttribute('rel', 'next');
            next.innerHTML = '下一页<svg width="15" height="15" viewBox="0 0 16 16" fill="none" aria-hidden="true">' +
                '<path d="m6.5 3.5 4 4.5-4 4.5" stroke="currentColor" stroke-width="1.6" ' +
                'stroke-linecap="round" stroke-linejoin="round"/></svg>';
            nav.appendChild(next);
        } else {
            var nextDisabled = document.createElement('span');
            nextDisabled.className = 'pager__btn is-disabled';
            nextDisabled.setAttribute('aria-disabled', 'true');
            nextDisabled.textContent = '下一页';
            nav.appendChild(nextDisabled);
        }

        var meta = document.createElement('span');
        meta.className = 'pager__meta';
        meta.textContent = '共 ' + total + ' 件';
        nav.appendChild(meta);

        $pagerWrap.empty().append(nav).prop('hidden', false);
    }

    /* ----------------------------------------------------------------------
       状态
       ---------------------------------------------------------------------- */
    function showLoading() {
        $error.prop('hidden', true);
        $empty.prop('hidden', true);

        if (state.hasContent) {
            $loadingBar.prop('hidden', false);
            $skeleton.prop('hidden', true);
            $grid.prop('hidden', false);
        } else {
            $loadingBar.prop('hidden', true);
            $skeleton.prop('hidden', false);
            $grid.prop('hidden', true);
            $pagerWrap.prop('hidden', true);
        }
        $retry.prop('disabled', true);
    }

    function hideLoading() {
        $loadingBar.prop('hidden', true);
        $skeleton.prop('hidden', true);
        $retry.prop('disabled', false);
    }

    function showError(failure) {
        hideLoading();
        state.loading = false;

        $error.prop('hidden', false);
        $errorDetail.text(App.errorText(failure && failure.code));

        if (state.hasContent) {
            $grid.prop('hidden', false);
            $empty.prop('hidden', true);
            $pagerWrap.prop('hidden', false);
        } else {
            $grid.prop('hidden', true);
            $empty.prop('hidden', true);
            $pagerWrap.prop('hidden', true);
        }
    }

    function showEmpty() {
        hideLoading();
        $error.prop('hidden', true);
        $grid.prop('hidden', true).empty();
        $empty.prop('hidden', false);
        $pagerWrap.prop('hidden', true).empty();
        state.hasContent = false;
    }

    function renderPage(data, requestedPage) {
        var items = (data && data.list) || [];
        var total = Number(data && data.total) || 0;
        var pageNum = Number(data && data.pageNum) || requestedPage;
        var totalPages = Number(data && data.totalPages) || (total > 0 ? Math.ceil(total / PAGE_SIZE) : 0);

        hideLoading();
        $error.prop('hidden', true);
        state.loading = false;

        if (!items.length || total === 0) {
            state.pageNum = pageNum;
            state.pendingPage = pageNum;
            showEmpty();
            return;
        }

        state.pageNum = pageNum;
        state.pendingPage = pageNum;
        state.hasContent = true;

        renderCards(items);
        $grid.attr('data-page', pageNum).prop('hidden', false);
        $empty.prop('hidden', true);

        buildPager(pageNum, totalPages, total);
        $pagerWrap.prop('hidden', false);
    }

    /* ----------------------------------------------------------------------
       加载
       ---------------------------------------------------------------------- */
    function load(pageNum) {
        var target = Math.max(1, parseInt(pageNum, 10) || 1);
        var seq = state.seq + 1;
        state.seq = seq;
        state.pendingPage = target;
        state.loading = true;

        showLoading();

        var params = {
            pageNum: target,
            pageSize: PAGE_SIZE,
            mode: state.mode
        };
        if (state.categoryId > 0) {
            params.categoryId = state.categoryId;
        }

        App.get(App.url('api/items'), params, {silent: true})
            .then(function (data) {
                if (seq !== state.seq) {
                    return;
                }
                if (!data || !data.list) {
                    showError({code: -2});
                    return;
                }
                renderPage(data, target);
            })
            .catch(function (failure) {
                if (seq !== state.seq) {
                    return;
                }
                showError(failure);
            });
    }

    function setMode(mode) {
        state.mode = mode || 'all';
        $('.trade-tab').each(function () {
            var $tab = $(this);
            var active = $tab.attr('data-mode') === state.mode;
            $tab.toggleClass('is-active', active).attr('aria-selected', active ? 'true' : 'false');
        });
        $grid.attr('data-mode', state.mode);
    }

    function setCategory(categoryId) {
        state.categoryId = parseInt(categoryId, 10) || 0;
        $('.category-chip').each(function () {
            var $chip = $(this);
            $chip.toggleClass('is-active', (parseInt($chip.attr('data-category'), 10) || 0) === state.categoryId);
        });
        $grid.attr('data-category', state.categoryId);
    }

    /* ----------------------------------------------------------------------
       行为上报：浏览/收藏由页面点击触发，失败静默降级，不影响正常使用
       ---------------------------------------------------------------------- */
    function reportBehavior(itemId, action) {
        var id = parseInt(itemId, 10);
        if (!id) {
            return;
        }
        var payload = JSON.stringify({itemId: id, action: action || 'view'});
        var endpoint = App.url('api/track');

        if (navigator.sendBeacon && window.Blob) {
            try {
                var blob = new Blob([payload], {type: 'application/json'});
                if (navigator.sendBeacon(endpoint, blob)) {
                    return;
                }
            } catch (ignore) {
                // 旧浏览器或不支持 sendBeacon 的环境走 AJAX。
            }
        }

        App.request({
            method: 'POST',
            url: endpoint,
            data: payload,
            contentType: 'application/json',
            processData: false,
            silent: true
        }).catch(function () {
            // 行为上报失败不打断浏览，下一次访问首页自动回落热门榜。
        });
    }

    /* ----------------------------------------------------------------------
       事件
       ---------------------------------------------------------------------- */
    $pagerWrap.on('click.app', 'a[data-page]', function (event) {
        event.preventDefault();
        var page = parseInt($(this).attr('data-page'), 10);
        if (!page || page === state.pageNum || state.loading) {
            return;
        }
        load(page);
        var listing = document.querySelector('.listing');
        if (listing && listing.scrollIntoView) {
            listing.scrollIntoView({behavior: 'smooth', block: 'start'});
        }
    });

    $retry.on('click.app', function () {
        if (state.loading) {
            return;
        }
        load(state.pendingPage || state.pageNum);
    });

    $(document).on('click.app', '.trade-tab', function () {
        var mode = $(this).attr('data-mode') || 'all';
        if (mode === state.mode && state.pageNum === 1) {
            return;
        }
        setMode(mode);
        load(1);
    });

    $(document).on('click.app', '.category-chip', function () {
        var categoryId = parseInt($(this).attr('data-category'), 10) || 0;
        if (categoryId === state.categoryId && state.pageNum === 1) {
            return;
        }
        setCategory(categoryId);
        load(1);
    });

    $(document).on('click.app', '[data-action="reset-list"]', function () {
        setMode('all');
        setCategory(0);
        load(1);
    });

    $(function () {
        $(document).on('click.appTrack', '[data-track-item]', function () {
            var $target = $(this);
            reportBehavior($target.attr('data-track-item'),
                $target.attr('data-track-action') || 'view');
        });

    });

    /* 首屏分页的当前页可能与 data-page 不一致时，以服务端为准 */
    if (window.history && window.history.replaceState) {
        try {
            var currentUrl = new URL(window.location.href);
            if (state.pageNum > 1) {
                currentUrl.searchParams.set('pageNum', String(state.pageNum));
                window.history.replaceState(null, '', currentUrl.toString());
            }
        } catch (ignore) {
            // 老浏览器忽略
        }
    }
})(window, document, window.jQuery);
