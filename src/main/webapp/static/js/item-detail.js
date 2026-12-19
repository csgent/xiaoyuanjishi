(function (window, document, $) {
    'use strict';

    var $root = $('#itemDetail');
    if (!$root.length) {
        return;
    }

    var itemId = parseInt($root.attr('data-item-id'), 10);
    var currentUserId = parseInt(document.body.getAttribute('data-user-id'), 10) || 0;
    var currentRole = document.body.getAttribute('data-user-role') || '';
    var item = null;

    var STATUS_TEXT = {0: '待审核', 1: '在售', 2: '已锁定', 3: '已下架', 4: '已删除'};
    var MODE_TEXT = {exchange: '交换', consign: '寄售', charity: '公益'};

    function esc(value) {
        return App.escapeHtml(value);
    }

    function fmtTime(value) {
        if (!value) {
            return '';
        }
        if (Object.prototype.toString.call(value) === '[object Array]') {
            var parts = $.map(value, function (v) { return ('0' + v).slice(-2); });
            return value[0] + '-' + parts[1] + '-' + parts[2] + ' ' + parts[3] + ':' + parts[4];
        }
        var text = String(value).replace('T', ' ');
        return text.length >= 16 ? text.substring(0, 16) : text;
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
        if (isNaN(n)) {
            return '0.00';
        }
        return n.toFixed(2);
    }

    function priceHtml(data) {
        if (data.tradeMode === 'consign') {
            return '<strong>¥ ' + esc(formatPrice(data.price)) + '</strong><small>寄售价格</small>';
        }
        if (data.tradeMode === 'charity') {
            return '<strong>免费</strong><small>公益捐赠</small>';
        }
        return '<strong>以物换物</strong><small>用你的闲置来交换</small>';
    }

    function imageUrl(value) {
        return App.imageUrl(value);
    }

    function showError(failure) {
        $('#detailLoading').prop('hidden', true);
        $('#detailContent').prop('hidden', true);
        $('#detailError').prop('hidden', false);
        var code = failure && failure.code;
        var text = code === 30001
            ? '物品不存在，或已下架、被锁定，暂时无法查看。'
            : (failure && failure.message) || App.errorText(code) || '加载失败，请稍后重试。';
        $('#detailErrorText').text(text);
    }

    function track(id, action) {
        var payload = JSON.stringify({itemId: parseInt(id, 10), action: action || 'view'});
        try {
            if (navigator.sendBeacon && window.Blob) {
                var blob = new Blob([payload], {type: 'application/json'});
                if (navigator.sendBeacon(App.url('api/track'), blob)) {
                    return;
                }
            }
        } catch (ignore) {
            // 忽略：上报失败不影响浏览。
        }
        App.sendJson('POST', App.url('api/track'), {itemId: parseInt(id, 10), action: action || 'view'})
            .catch(function () { /* 忽略 */ });
    }

    function renderGallery(data) {
        var images = $.isArray(data.images) ? data.images.slice() : [];
        if (!images.length && data.coverUrl) {
            images.push(data.coverUrl);
        }
        if (!images.length) {
            images.push('/static/img/empty-box.svg');
        }
        var $main = $('#detailMainImage');
        $main.attr('src', imageUrl(images[0])).attr('alt', data.title || '物品图片');
        $main.off('error').on('error', function () {
            $(this).off('error').attr('src', App.url('/static/img/empty-box.svg'));
        });
        var $thumbs = $('#detailThumbs').empty();
        if (images.length > 1) {
            $.each(images, function (index, url) {
                var $btn = $('<button type="button" class="detail-thumb" aria-label="查看第 ' + (index + 1) + ' 张图片"></button>');
                $btn.toggleClass('is-active', index === 0);
                var $img = $('<img alt="">').attr('src', imageUrl(url));
                $btn.append($img).on('click', function () {
                    $thumbs.find('.detail-thumb').removeClass('is-active');
                    $btn.addClass('is-active');
                    $main.attr('src', imageUrl(url));
                });
                $thumbs.append($btn);
            });
        }
    }

    function actionLink(href, label, extraClass) {
        return '<a class="btn-app ' + (extraClass || 'btn-app--ghost') + '" href="' + esc(App.url(href)) + '">'
            + esc(label) + '</a>';
    }

    function renderActions(data) {
        var $actions = $('#detailActions').empty();
        var isOwner = currentUserId && currentUserId === data.ownerId;
        var status = data.status;

        function addButton(label, cls, handler) {
            var $btn = $('<button type="button" class="btn-app ' + cls + '"></button>').text(label);
            $btn.on('click', handler);
            $actions.append($btn);
            return $btn;
        }

        function changeStatus(targetStatus, okText) {
            App.sendJson('PUT', App.url('api/items/' + itemId + '/status'), {status: targetStatus})
                .then(function () {
                    App.toast(okText, 'success');
                    load();
                }, function (failure) {
                    App.toast((failure && failure.message) || App.errorText(failure && failure.code), 'error');
                });
        }

        if (isOwner) {
            if (status === 1) {
                $actions.append(actionLink('/items/' + itemId + '/edit', '编辑物品', 'btn-app--ghost'));
                addButton('下架', 'btn-app--ghost', function () {
                    App.confirm({
                        title: '下架物品',
                        text: '下架后其他同学将无法看到这件物品，你可以随时重新上架。',
                        confirmText: '确认下架'
                    }).then(function (ok) {
                        if (ok) {
                            changeStatus(3, '已下架');
                        }
                    });
                });
            } else if (status === 3) {
                $actions.append(actionLink('/items/' + itemId + '/edit', '编辑物品', 'btn-app--ghost'));
                addButton('重新上架', 'btn-app--primary', function () {
                    changeStatus(1, '已重新上架');
                });
            } else if (status === 0) {
                $actions.append(actionLink('/items/' + itemId + '/edit', '编辑物品', 'btn-app--ghost'));
            } else if (status === 2) {
                $actions.append(actionLink('/orders', '去流转单处理', 'btn-app--primary'));
            }
            if (currentRole === 'ADMIN') {
                $actions.append(actionLink('/admin', '进入管理后台', 'btn-app--ghost'));
            }
            return;
        }

        if (currentRole === 'ADMIN' && status === 0) {
            $actions.append(actionLink('/admin', '前往审核', 'btn-app--primary'));
        }

        if (status === 1) {
            if (!currentUserId) {
                addButton('登录后发起流转', 'btn-app--primary', function () {
                    App.goLogin();
                });
            } else {
                var label = data.tradeMode === 'exchange' ? '发起交换' : '我想要';
                addButton(label, 'btn-app--primary', openOrderOverlay);
                $actions.append('<span class="muted" style="align-self:center;font-size:12.5px">面交确认后完成流转</span>');
            }
        }
    }

    function renderStatusNote(data) {
        var $note = $('#detailStatusNote').prop('hidden', true).text('');
        var isOwner = currentUserId && currentUserId === data.ownerId;
        var status = data.status;
        var notes = {
            0: '这件物品正在等待管理员审核，审核通过后才会在集市展示。',
            1: '这件物品正在集市展示中。',
            2: '这件物品已被流转单锁定，完成或取消流转后会自动回到在售。',
            3: '这件物品已下架，仅你本人和管理员可以查看。'
        };
        if (isOwner || currentRole === 'ADMIN') {
            if (notes[status]) {
                $note.text(notes[status]).prop('hidden', false);
            }
        }
    }

    function render(data) {
        item = data;
        document.title = (data.title || '物品详情') + ' · CampusLoop';
        $('#detailLoading').prop('hidden', true);
        $('#detailError').prop('hidden', true);
        $('#detailContent').prop('hidden', false);

        renderGallery(data);

        var mode = data.tradeMode || 'exchange';
        $('#detailModeBadge').attr('class', 'mode-badge mode-badge--' + (mode === 'exchange' ? 'swap' : mode))
            .text(MODE_TEXT[mode] || '交换');
        $('#detailCondition').text(formatCondition(data.conditionLevel));
        $('#detailStatus').text(STATUS_TEXT[data.status] || '');
        $('#detailTitle').text(data.title || '');
        $('#detailPrice').html(priceHtml(data));
        $('#detailCategory').text(data.categoryName || '未分类');
        $('#detailCampus').text(data.campus || '不限');
        $('#detailPlace').text(data.tradePlace || '双方约定');
        $('#detailTime').text(fmtTime(data.createdAt));
        $('#detailViews').text((data.viewCount === null || data.viewCount === undefined ? 0 : data.viewCount) + ' 次');
        if (data.expectItem) {
            $('#detailExpectRow').prop('hidden', false);
            $('#detailExpect').text(data.expectItem);
        } else {
            $('#detailExpectRow').prop('hidden', true);
        }
        $('#detailDescription').text(data.description || '卖家暂未填写描述。');
        $('#detailSellerAvatar').text((data.sellerNickname || '同').substring(0, 1));
        $('#detailSellerName').text(data.sellerNickname || '同学');
        var credit = '信用分 ' + (data.sellerCreditScore === null || data.sellerCreditScore === undefined ? '—' : data.sellerCreditScore);
        if (data.sellerCreditLevel) {
            credit += ' · ' + data.sellerCreditLevel;
        }
        $('#detailSellerCredit').text(credit);

        renderActions(data);
        renderStatusNote(data);
        renderRecommendations(data.recommendations || []);
    }

    function renderRecommendations(list) {
        var $section = $('#detailRecommendationSection');
        var $grid = $('#detailRecommendations').empty();
        if (!list.length) {
            $section.prop('hidden', true);
            return;
        }
        var html = '';
        $.each(list, function (_, rec) {
            var mode = rec.tradeMode || 'exchange';
            var modeKey = mode === 'exchange' ? 'swap' : mode;
            var price = mode === 'consign' ? '¥ ' + formatPrice(rec.price) : (mode === 'charity' ? '免费' : '以物换物');
            var url = App.url('items/' + rec.id);
            html += '<article class="item-card">'
                + '<a class="item-card__media" href="' + esc(url) + '" data-detail-track="' + esc(rec.id) + '">'
                + '<img src="' + esc(imageUrl(rec.coverUrl)) + '" alt="' + esc(rec.title) + '" loading="lazy">'
                + '<span class="mode-badge mode-badge--' + esc(modeKey) + '">' + esc(MODE_TEXT[mode] || '') + '</span>'
                + '</a>'
                + '<div class="item-card__body">'
                + '<div class="item-card__meta"><span class="condition-tag">' + esc(formatCondition(rec.conditionLevel)) + '</span>'
                + '<span class="meta-dot" aria-hidden="true"></span><span>' + esc(rec.campus || '') + '</span></div>'
                + '<h3 class="item-card__title"><a href="' + esc(url) + '" data-detail-track="' + esc(rec.id) + '">' + esc(rec.title) + '</a></h3>'
                + '<div class="item-card__footer"><div class="item-price"><strong>' + esc(price) + '</strong></div>'
                + '<div class="item-owner"><span class="avatar avatar--sm">' + esc((rec.ownerName || '同').substring(0, 1)) + '</span>'
                + '<span>' + esc(rec.ownerName || '') + '</span></div></div>'
                + '</div></article>';
        });
        $grid.html(html);
        $section.prop('hidden', false);
    }

    function load() {
        App.get(App.url('api/items/' + itemId), null, {silent: true})
            .then(render)
            .catch(showError);
    }

    /* ------------------------------ 流转弹层 ------------------------------ */

    function openOverlay(title, text) {
        $('#orderOverlayTitle').text(title);
        $('#orderOverlayText').text(text || '');
        $('#orderOverlayBody').empty();
        $('#orderOverlayActions').empty();
        $('#orderOverlay').prop('hidden', false);
        $('body').css('overflow', 'hidden');
    }

    function closeOverlay() {
        $('#orderOverlay').prop('hidden', true);
        $('body').css('overflow', '');
    }

    function showOrderSuccess(order) {
        openOverlay('流转单已创建', '订单号：' + (order && order.orderNo ? order.orderNo : '—'));
        $('#orderOverlayBody').html('<div class="status-panel">已提交申请，等待对方确认。你可以在“流转单”中查看进展、取消或继续确认。</div>');
        var $actions = $('#orderOverlayActions');
        $actions.append('<a class="btn-app btn-app--primary" href="' + esc(App.url('orders')) + '">去流转单查看</a>');
        $actions.append('<button type="button" class="btn-app btn-app--ghost" id="orderSuccessClose">继续逛逛</button>');
        $('#orderSuccessClose').on('click', function () {
            window.location.href = App.url('items');
        });
    }

    function submitOrder(path, payload, $btn) {
        $btn.prop('disabled', true);
        App.sendJson('POST', App.url(path), payload, {silent: true})
            .then(showOrderSuccess, function (failure) {
                $btn.prop('disabled', false);
                var message = (failure && failure.message) || App.errorText(failure && failure.code) || '发起失败，请稍后重试。';
                $('#orderOverlayBody').prepend('<div class="form-alert" role="alert"></div>')
                    .find('.form-alert').first().text(message);
            });
    }

    function openConsignOverlay() {
        openOverlay('确认发起流转', '物品「' + (item.title || '') + '」的流转价格为 ¥ ' + formatPrice(item.price)
            + '。确认后将生成流转单，等待对方确认。');
        $('#orderOverlayBody').html('<div class="status-panel">寄售物品：' + esc(item.title || '')
            + '<br>价格：¥ ' + esc(formatPrice(item.price))
            + '<br>发起后可在“流转单”中查看进展或取消。</div>');
        var $actions = $('#orderOverlayActions');
        $actions.append('<button type="button" class="btn-app btn-app--ghost" id="orderCancel">取消</button>');
        var $submit = $('<button type="button" class="btn-app btn-app--primary">确认发起</button>');
        $actions.append($submit);
        $('#orderCancel').on('click', closeOverlay);
        $submit.on('click', function () {
            submitOrder('api/orders/consign', {targetItemId: itemId}, $submit);
        });
    }

    function openExchangeOverlay() {
        openOverlay('发起交换', '选择你的一件在售物品来交换「' + (item.title || '') + '」。发起后双方物品会被锁定，等待对方确认。');
        $('#orderOverlayBody').html('<div class="state-box"><span class="spinner" aria-hidden="true"></span> 正在加载你的在售物品…</div>');
        var $actions = $('#orderOverlayActions');
        $actions.append('<button type="button" class="btn-app btn-app--ghost" id="orderCancel">取消</button>');
        $('#orderCancel').on('click', closeOverlay);

        App.get(App.url('api/items/mine'), {status: 1, pageNum: 1}, {silent: true}).then(function (data) {
            var mine = $.grep((data && data.list) || [], function (row) {
                return row.tradeMode === 'exchange' && row.id !== itemId;
            });
            var $body = $('#orderOverlayBody').empty();
            if (!mine.length) {
                $body.html('<div class="state-box"><strong>你还没有可用于交换的在售物品</strong>'
                    + '<p>以物换物需要先用一件在售物品作为交换标的。</p>'
                    + '<a class="btn-app btn-app--primary btn-app--sm" href="' + esc(App.url('items/new')) + '">去发布闲置</a></div>');
                return;
            }
            var html = '<div class="exchange-pick" role="radiogroup" aria-label="选择交换物品">';
            $.each(mine, function (_, row) {
                html += '<label class="exchange-option">'
                    + '<input type="radio" name="myExchangeItem" value="' + esc(row.id) + '">'
                    + '<span><strong>' + esc(row.title) + '</strong><small>'
                    + esc(formatCondition(row.conditionLevel)) + ' · ' + esc(row.campus || '') + '</small></span>'
                    + '</label>';
            });
            html += '</div>';
            $body.html(html);
            var $submit = $('<button type="button" class="btn-app btn-app--primary">确认交换</button>');
            $actions.append($submit);
            $submit.on('click', function () {
                var picked = $('input[name="myExchangeItem"]:checked').val();
                if (!picked) {
                    App.toast('请先选择你要交换的物品', 'warning');
                    return;
                }
                submitOrder('api/orders/exchange', {myItemId: parseInt(picked, 10), targetItemId: itemId}, $submit);
            });
        }).catch(function (failure) {
            $('#orderOverlayBody').html('<div class="form-alert">'
                + esc((failure && failure.message) || '加载失败，请稍后重试。') + '</div>');
        });
    }

    function openOrderOverlay() {
        if (!currentUserId) {
            App.goLogin();
            return;
        }
        if (!item) {
            return;
        }
        if (item.tradeMode === 'exchange') {
            openExchangeOverlay();
        } else {
            openConsignOverlay();
        }
    }

    $('#orderOverlay').on('click', function (event) {
        if (event.target === this) {
            closeOverlay();
        }
    });
    $(document).on('keydown.app', function (event) {
        if (event.key === 'Escape') {
            closeOverlay();
        }
    });
    $(document).on('click.app', '[data-detail-track]', function () {
        track($(this).attr('data-detail-track'), 'view');
    });

    load();
})(window, document, window.jQuery);
