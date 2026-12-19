(function (window, document, $) {
    'use strict';

    var $form = $('#itemForm');
    if (!$form.length) {
        return;
    }

    var MAX_IMAGES = 6;
    var itemId = $.trim($form.attr('data-item-id') || '');
    var editing = !!itemId;
    var images = [];

    function esc(value) {
        return App.escapeHtml(value);
    }

    function currentMode() {
        return $('input[name="tradeMode"]:checked').val() || 'exchange';
    }

    function isLocked() {
        return editing && $('#submitItemBtn').data('locked') === true;
    }

    function renderImages() {
        var $list = $('#imageList').empty();
        if (!images.length) {
            $('#imageEmpty').removeClass('hidden');
            return;
        }
        $('#imageEmpty').addClass('hidden');
        $.each(images, function (index, url) {
            var html = '<div class="image-preview">'
                + '<img src="' + esc(App.imageUrl(url)) + '" alt="物品图片 ' + (index + 1) + '">'
                + (index === 0 ? '<span class="image-preview__badge">封面</span>' : '')
                + '<button type="button" class="image-preview__remove" data-remove="' + index
                + '" aria-label="移除第 ' + (index + 1) + ' 张图片">×</button>'
                + '</div>';
            $list.append(html);
        });
    }

    function addImage(url) {
        var value = $.trim(url || '');
        if (!value) {
            return;
        }
        if (images.length >= MAX_IMAGES) {
            App.toast('最多添加 6 张图片', 'warning');
            return;
        }
        if (images.indexOf(value) !== -1) {
            return;
        }
        images.push(value);
        renderImages();
    }

    function syncMode() {
        var mode = currentMode();
        $('#expectRow').toggle(mode === 'exchange');
        $('#priceRow').toggle(mode !== 'exchange');
        $('#priceHint').text(mode === 'charity'
            ? '公益物品展示为免费，但仍需填写一个参考价（大于 0，仅作平台统计）。'
            : '最多两位小数；交换模式无需填写。');
        $('#expectReq').toggle(mode === 'exchange');
    }

    function setError(message) {
        var $error = $('#itemFormError');
        if (message) {
            $error.removeClass('hidden').text(message);
        } else {
            $error.addClass('hidden').text('');
        }
    }

    function addOption(selectId, value, label) {
        var $select = $(selectId);
        if ($select.find('option[value="' + String(value).replace(/"/g, '\\"') + '"]').length === 0) {
            $select.append($('<option></option>').val(value).text(label));
        }
    }

    function populateFilters(filters) {
        filters = filters || {};
        var $category = $('#categoryId').empty().append('<option value="">请选择分类</option>');
        $.each(filters.categories || [], function (_, category) {
            var label = category.label || ('分类 #' + category.id);
            if (category.parentId && category.parentId !== 0) {
                label = '　└ ' + label;
            }
            $category.append($('<option></option>').val(category.id).text(label));
        });
        var $condition = $('#conditionLevel').empty().append('<option value="">请选择成色</option>');
        $.each(filters.conditions || [], function (_, option) {
            $condition.append($('<option></option>').val(option.value).text(option.label));
        });
        var $campus = $('#campus').empty().append('<option value="">请选择校区</option>');
        $.each(filters.campuses || [], function (_, campus) {
            $campus.append($('<option></option>').val(campus).text(campus));
        });
    }

    function fillItem(item) {
        $('#title').val(item.title || '');
        addOption('#categoryId', item.categoryId, item.categoryName || ('分类 #' + item.categoryId));
        $('#categoryId').val(String(item.categoryId));
        addOption('#conditionLevel', item.conditionLevel, conditionLabel(item.conditionLevel));
        $('#conditionLevel').val(String(item.conditionLevel));
        var mode = item.tradeMode || 'exchange';
        $('input[name="tradeMode"][value="' + mode + '"]').prop('checked', true);
        syncMode();
        $('#expectItem').val(item.expectItem || '');
        $('#price').val(item.price === null || item.price === undefined ? '' : Number(item.price).toFixed(2));
        addOption('#campus', item.campus, item.campus);
        $('#campus').val(item.campus || '');
        $('#tradePlace').val(item.tradePlace || '');
        $('#description').val(item.description || '');
        images = (item.images && item.images.length) ? item.images.slice(0) : (item.coverUrl ? [item.coverUrl] : []);
        renderImages();
        if (Number(item.status) === 2) {
            $('#submitItemBtn').data('locked', true).prop('disabled', true);
            setError('物品已锁定（有进行中的流转单），暂时不能编辑。请先到流转单处理相关订单。');
        }
    }

    function conditionLabel(raw) {
        var value = String(raw === null || raw === undefined ? '' : raw);
        if (value === '10') {
            return '全新';
        }
        if (/^[1-9]$/.test(value)) {
            return value + '成新';
        }
        return value;
    }

    function collect() {
        var mode = currentMode();
        var payload = {
            title: $.trim($('#title').val() || ''),
            categoryId: parseInt($('#categoryId').val(), 10) || null,
            conditionLevel: $('#conditionLevel').val() || null,
            tradeMode: mode,
            expectItem: mode === 'exchange' ? $.trim($('#expectItem').val() || '') : null,
            campus: $('#campus').val() || null,
            tradePlace: $.trim($('#tradePlace').val() || ''),
            description: $.trim($('#description').val() || ''),
            images: images.slice(0)
        };
        if (mode !== 'exchange') {
            payload.price = $.trim($('#price').val() || '');
        }
        return payload;
    }

    function validate(payload) {
        var title = payload.title || '';
        if (title.length < 4 || title.length > 60) {
            return '标题需为 4-60 个字。';
        }
        if (!payload.categoryId) {
            return '请选择物品分类。';
        }
        if (!payload.conditionLevel) {
            return '请选择成色。';
        }
        if (!payload.campus) {
            return '请选择校区。';
        }
        if (payload.tradeMode === 'exchange' && !payload.expectItem) {
            return '交换模式必须填写期望换取的物品。';
        }
        if (payload.tradeMode !== 'exchange') {
            var priceText = payload.price;
            if (!priceText) {
                return payload.tradeMode === 'consign' ? '寄售模式必须填写价格。' : '请填写公益物品的参考价格。';
            }
            if (!/^\d+(\.\d{1,2})?$/.test(priceText)) {
                return '价格需为数字，最多保留两位小数。';
            }
            if (Number(priceText) <= 0) {
                return '价格必须大于 0。';
            }
        }
        return '';
    }

    $('#imageList').on('click', '[data-remove]', function () {
        var index = parseInt($(this).attr('data-remove'), 10);
        if (index >= 0 && index < images.length) {
            images.splice(index, 1);
            renderImages();
        }
    });

    $('#addImageBtn').on('click', function () {
        var url = $.trim($('#imageUrlInput').val() || '');
        if (!url) {
            App.toast('请先输入图片地址', 'warning');
            return;
        }
        if (!/^(https?:)?\/\//.test(url) && url.charAt(0) !== '/') {
            App.toast('图片地址需以 http(s):// 或 / 开头', 'warning');
            return;
        }
        addImage(url);
        $('#imageUrlInput').val('');
    });

    $('#imageUrlInput').on('keydown', function (event) {
        if (event.which === 13) {
            event.preventDefault();
            $('#addImageBtn').trigger('click');
        }
    });

    $('#imageFiles').on('change', function () {
        var files = this.files;
        var input = this;
        if (!files || !files.length) {
            return;
        }
        if (images.length + files.length > MAX_IMAGES) {
            App.toast('最多添加 6 张图片，请减少选择数量', 'warning');
            input.value = '';
            return;
        }
        var formData = new FormData();
        $.each(files, function (_, file) {
            formData.append('files', file);
        });
        App.toast('正在上传图片…', 'info', 1200);
        $.ajax({
            url: App.url('api/upload/images'),
            method: 'POST',
            data: formData,
            processData: false,
            contentType: false,
            dataType: 'text',
            headers: {'X-Requested-With': 'XMLHttpRequest'},
            timeout: 30000,
            success: function (raw) {
                var result = null;
                try {
                    result = typeof raw === 'string' ? JSON.parse(raw) : raw;
                } catch (ignore) {
                    result = null;
                }
                if (result && Number(result.code) === 0) {
                    $.each(result.data || [], function (_, url) {
                        addImage(url);
                    });
                    App.toast('图片上传成功', 'success');
                } else {
                    App.toast((result && result.message) || '图片上传失败', 'error');
                }
            },
            error: function () {
                App.toast('图片上传失败，请检查网络或图片格式', 'error');
            },
            complete: function () {
                input.value = '';
            }
        });
    });

    $form.on('change', 'input[name="tradeMode"]', syncMode);

    $form.on('submit', function (event) {
        event.preventDefault();
        if (isLocked()) {
            return;
        }
        setError('');
        var payload = collect();
        var message = validate(payload);
        if (message) {
            setError(message);
            return;
        }
        var $submit = $('#submitItemBtn');
        App.setBusy($submit, true, editing ? '保存中…' : '提交中…');
        var path = editing ? App.url('api/items/' + itemId) : App.url('api/items');
        App.sendJson(editing ? 'PUT' : 'POST', path, payload, {silent: true})
            .then(function (newId) {
                App.toast(editing ? '修改已保存' : '发布成功，等待管理员审核', 'success');
                window.location.href = editing ? App.url('items/' + itemId) : App.url('my-items');
                if (!editing && newId) {
                    window.setTimeout(function () {
                        window.location.href = App.url('my-items');
                    }, 600);
                }
            })
            .catch(function (failure) {
                App.setBusy($submit, false);
                setError((failure && failure.message) || App.errorText(failure && failure.code) || '提交失败，请稍后重试。');
            });
    });

    syncMode();
    renderImages();

    App.get(App.url('api/items/filters'), null, {silent: true})
        .then(function (filters) {
            populateFilters(filters || {});
            if (!editing) {
                return null;
            }
            return App.get(App.url('api/items/' + itemId), null, {silent: true});
        })
        .then(function (item) {
            if (!editing) {
                return;
            }
            if (!item) {
                setError('物品不存在或已被删除。');
                return;
            }
            var currentUserId = parseInt(document.body.getAttribute('data-user-id') || '', 10);
            if (!isNaN(currentUserId) && item.ownerId !== currentUserId) {
                setError('只能编辑自己发布的物品。');
                return;
            }
            fillItem(item);
        })
        .catch(function (failure) {
            setError((failure && failure.message) || App.errorText(failure && failure.code) || '加载物品信息失败，请稍后重试。');
        });
})(window, document, window.jQuery);
