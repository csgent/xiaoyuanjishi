/* ==========================================================================
   CampusLoop · 公共前端脚本
   依赖：jQuery 3.x、Bootstrap 5 bundle
   ========================================================================== */
(function (window, document, $) {
    'use strict';

    if (!$) {
        window.console && window.console.error('CampusLoop: jQuery 未加载。');
        return;
    }

    var body = document.body;
    var contextPath = (body && body.getAttribute('data-context-path')) || '';
    var bootModal = window.bootstrap && window.bootstrap.Modal;

    /* ----------------------------------------------------------------------
       错误码文案：页面只按 code 分支，不展示后端 message 原文
       ---------------------------------------------------------------------- */
    var ERROR_TEXT = {
        10001: '登录状态已失效，请重新登录',
        10002: '没有权限执行该操作',
        10003: '账号或密码不正确',
        10004: '账号已被停用，请联系管理员',
        10005: '原密码不正确',
        10006: '尝试次数过多，请 15 分钟后再试',
        20001: '提交内容有误，请检查后重试',
        20002: '图片格式不支持，请上传 JPG、PNG 或 WebP',
        20003: '图片超过 5MB，请压缩后重试',
        30001: '物品不存在或已下架',
        30002: '当前物品状态不允许该操作',
        30003: '物品已被锁定，请稍后再试',
        30004: '发布数量已达上限',
        40001: '流转单不存在',
        40002: '当前流转状态不允许该操作',
        40003: '物品已被抢先',
        40004: '不能邀请自己',
        50000: '系统开小差了，请稍后重试',
        50001: '该时段预约已满，请选择其他时间',
        50002: '核销码不正确或已失效',
        50003: '预约不存在',
        50004: '开始前一小时内不可取消预约',
        60001: '凭证号冲突，请稍后重试',
        60002: '无权审核其他社团的申请',
        60003: '捐赠申请或凭证不存在',
        70001: '该流转单已经评价过了',
        70002: '评价已超过可评价期限',
        80001: '技能不存在或已关闭',
        80002: '不能邀约自己',
        80003: '请先发布可提供技能'
    };

    var NETWORK_ERROR_TEXT = '网络连接失败，请检查网络后重试';
    var RESPONSE_ERROR_TEXT = '服务响应异常，请稍后重试';

    function errorText(code) {
        if (code === -1) {
            return NETWORK_ERROR_TEXT;
        }
        if (code === -2 || code === -3) {
            return RESPONSE_ERROR_TEXT;
        }
        return ERROR_TEXT[code] || '操作未完成，请稍后重试';
    }

    /* ----------------------------------------------------------------------
       Toast
       ---------------------------------------------------------------------- */
    function toast(message, type, duration) {
        var stack = document.getElementById('toastStack');
        if (!stack) {
            return;
        }

        var kind = type || 'info';
        var icons = {success: '✓', error: '!', warning: '!', info: 'i'};
        var node = document.createElement('div');
        node.className = 'app-toast app-toast--' + kind;
        node.setAttribute('role', kind === 'error' ? 'alert' : 'status');

        var icon = document.createElement('span');
        icon.className = 'app-toast__icon';
        icon.setAttribute('aria-hidden', 'true');
        icon.textContent = icons[kind] || icons.info;

        var text = document.createElement('span');
        text.className = 'app-toast__text';
        text.textContent = String(message == null ? '' : message);

        node.appendChild(icon);
        node.appendChild(text);
        stack.appendChild(node);

        while (stack.children.length > 3) {
            stack.removeChild(stack.firstElementChild);
        }

        var life = typeof duration === 'number' ? duration : 2800;
        window.setTimeout(function () {
            node.classList.add('is-leaving');
            window.setTimeout(function () {
                if (node.parentNode) {
                    node.parentNode.removeChild(node);
                }
            }, 220);
        }, life);
    }

    /* ----------------------------------------------------------------------
       AJAX：统一 X-Requested-With + Result 解析
       ---------------------------------------------------------------------- */
    function normalizeResult(raw) {
        var result = raw;
        if (typeof raw === 'string') {
            if (!raw) {
                return null;
            }
            try {
                result = JSON.parse(raw);
            } catch (e) {
                return null;
            }
        }
        if (!result || typeof result !== 'object' || typeof result.code === 'undefined') {
            return null;
        }
        return result;
    }

    function request(options) {
        var opts = options || {};
        var method = (opts.method || opts.type || 'GET').toUpperCase();

        return new Promise(function (resolve, reject) {
            var headers = $.extend({}, opts.headers, {'X-Requested-With': 'XMLHttpRequest'});

            var ajaxOptions = {
                url: opts.url,
                method: method,
                data: opts.data,
                dataType: 'text',
                cache: opts.cache === true,
                headers: headers,
                timeout: opts.timeout || 15000,
                beforeSend: opts.beforeSend,
                success: function (raw) {
                    var result = normalizeResult(raw);
                    if (!result) {
                        var malformed = {code: -2, message: RESPONSE_ERROR_TEXT};
                        if (!opts.silent) {
                            toast(errorText(-2), 'error');
                        }
                        if (typeof opts.error === 'function') {
                            opts.error(malformed);
                        }
                        reject(malformed);
                        return;
                    }

                    if (Number(result.code) === 0) {
                        if (typeof opts.success === 'function') {
                            opts.success(result.data, result);
                        }
                        resolve(result.data);
                        return;
                    }

                    var failure = {
                        code: Number(result.code),
                        message: result.message,
                        traceId: result.traceId,
                        result: result
                    };
                    if (!opts.silent) {
                        toast(errorText(failure.code), 'error');
                    }
                    if (typeof opts.error === 'function') {
                        opts.error(failure);
                    }
                    reject(failure);
                },
                error: function (xhr, status) {
                    var failure = {
                        code: -1,
                        status: status,
                        httpStatus: xhr ? xhr.status : 0,
                        message: NETWORK_ERROR_TEXT
                    };
                    if (!opts.silent) {
                        toast(NETWORK_ERROR_TEXT, 'error');
                    }
                    if (typeof opts.error === 'function') {
                        opts.error(failure);
                    }
                    reject(failure);
                }
            };
            if (opts.contentType) {
                ajaxOptions.contentType = opts.contentType;
            }
            if (typeof opts.processData === 'boolean') {
                ajaxOptions.processData = opts.processData;
            }
            $.ajax(ajaxOptions);
        });
    }

    function get(url, data, options) {
        return request($.extend({}, options, {url: url, method: 'GET', data: data}));
    }

    function post(url, data, options) {
        return request($.extend({}, options, {url: url, method: 'POST', data: data}));
    }

    function sendJson(method, path, data, options) {
        return request($.extend({}, options, {
            url: path,
            method: method,
            contentType: 'application/json',
            data: data === undefined ? undefined : JSON.stringify(data)
        }));
    }

    function put(path, data, options) {
        return sendJson('PUT', path, data, options);
    }

    function del(path, data, options) {
        return sendJson('DELETE', path, data, options);
    }

    function escapeHtml(value) {
        return String(value === null || value === undefined ? '' : value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function goLogin() {
        var next = window.location.pathname + window.location.search;
        window.location.href = url('login') + '?next=' + encodeURIComponent(next);
    }

    /* ----------------------------------------------------------------------
       二次确认弹窗
       ---------------------------------------------------------------------- */
    var activeConfirmResolve = null;

    function settleConfirm(value) {
        if (activeConfirmResolve) {
            var resolve = activeConfirmResolve;
            activeConfirmResolve = null;
            resolve(value);
        }
    }

    function confirmDialog(options) {
        var opts = typeof options === 'string' ? {text: options} : (options || {});
        var $modal = $('#confirmModal');

        if (!$modal.length || !bootModal) {
            return Promise.resolve(window.confirm(opts.text || '确定执行该操作吗？'));
        }

        return new Promise(function (resolve) {
            settleConfirm(false);
            activeConfirmResolve = resolve;

            var modalElement = $modal[0];
            var instance = bootModal.getOrCreateInstance(modalElement);

            $('#confirmTitle').text(opts.title || '确认操作');
            $('#confirmText').text(opts.text || '确定执行该操作吗？');
            $('#confirmIcon').text(opts.danger === false ? '?' : '!');

            var $ok = $('#confirmOk');
            $ok.text(opts.confirmText || '确认')
                .removeClass('btn-app--danger btn-app--primary')
                .addClass(opts.danger === false ? 'btn-app--primary' : 'btn-app--danger');

            $modal.off('.appConfirm');
            $ok.off('.appConfirm');

            $modal.on('hidden.bs.modal.appConfirm', function () {
                settleConfirm(false);
            });

            $ok.on('click.appConfirm', function () {
                settleConfirm(true);
                instance.hide();
            });

            instance.show();
        });
    }

    /* ----------------------------------------------------------------------
       URL / 小工具
       ---------------------------------------------------------------------- */
    function url(path) {
        if (!path) {
            return contextPath || '/';
        }
        if (/^(https?:)?\/\//.test(path) || path.charAt(0) === '#') {
            return path;
        }
        return (contextPath + '/' + path).replace(/\/{2,}/g, '/');
    }

    function imageUrl(path) {
        if (!path) {
            return url('/static/img/empty-box.svg');
        }
        if (/^(https?:)?\/\//.test(path) || path.indexOf('data:') === 0) {
            return path;
        }
        if (contextPath && (path === contextPath || path.indexOf(contextPath + '/') === 0)) {
            return path;
        }
        return url(path);
    }

    function debounce(fn, wait) {
        var timer = null;
        return function () {
            var args = arguments;
            var self = this;
            window.clearTimeout(timer);
            timer = window.setTimeout(function () {
                fn.apply(self, args);
            }, wait || 200);
        };
    }

    function setBusy(button, busy, busyText) {
        var $btn = $(button);
        if (!$btn.length) {
            return;
        }
        if (busy) {
            if (!$btn.data('app-original-text')) {
                $btn.data('app-original-text', $btn.html());
            }
            $btn.prop('disabled', true).addClass('is-busy')
                .html('<span class="spinner"></span>' +
                    '<span>' + (busyText || '处理中…') + '</span>');
        } else {
            var original = $btn.data('app-original-text');
            if (original) {
                $btn.html(original);
            }
            $btn.prop('disabled', false).removeClass('is-busy');
        }
    }

    /* ----------------------------------------------------------------------
       公共交互
       ---------------------------------------------------------------------- */
    function bindGlobalActions() {
        $(document)
            .on('click.app', '[data-dismiss-alert]', function () {
                var $alert = $(this).closest('.app-alert');
                $alert.fadeOut(160, function () {
                    $alert.remove();
                });
            })
            .on('click.app', '[data-action="messages"]', function () {
                window.location.href = url('messages');
            })
            .on('click.app', '[data-action="logout"]', function () {
                confirmDialog({
                    title: '退出登录',
                    text: '退出后需要重新登录才能继续发布和接收流转。',
                    confirmText: '退出登录'
                }).then(function (confirmed) {
                    if (!confirmed) {
                        return;
                    }
                    post(url('api/auth/logout')).then(function () {
                        window.location.href = url('/');
                    }, function (error) {
                        if (error && error.code === 10001) {
                            window.location.href = url('/');
                        }
                    });
                });
            })
            .on('submit.app', '#heroSearch', function (event) {
                event.preventDefault();
                var keyword = $.trim($('#heroKeyword').val() || '');
                if (!keyword) {
                    toast('先输入想找的物品或关键词。', 'warning');
                    return;
                }
                window.location.href = url('search') + '?keyword=' + encodeURIComponent(keyword);
            })
            .on('change.app', '#sortSelect', function () {
                var value = $(this).val();
                window.location.href = url('search') + '?sort=' + encodeURIComponent(value);
            })
            .on('click.app', '[data-pager] a[data-page]', function (event) {
                var href = $(this).attr('href') || '';
                var page = $(this).attr('data-page');
                if (!page || href.charAt(0) !== '?') {
                    return;
                }
                event.preventDefault();
                var params = new URLSearchParams(window.location.search);
                params.set('pageNum', page);
                window.location.search = params.toString();
            });
    }

    window.App = {
        ctx: contextPath,
        url: url,
        imageUrl: imageUrl,
        request: request,
        get: get,
        post: post,
        put: put,
        del: del,
        sendJson: sendJson,
        escapeHtml: escapeHtml,
        goLogin: goLogin,
        toast: toast,
        confirm: confirmDialog,
        errorText: errorText,
        debounce: debounce,
        setBusy: setBusy,
        ERROR_TEXT: ERROR_TEXT
    };

    $(bindGlobalActions);
})(window, document, window.jQuery);
