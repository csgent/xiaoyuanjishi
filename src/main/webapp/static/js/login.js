(function (window, document, $) {
    'use strict';

    var $form = $('#loginForm');
    if (!$form.length) {
        return;
    }

    function safeNext(raw) {
        if (!raw || typeof raw !== 'string') {
            return '';
        }
        // 只允许站内相对路径，避免开放重定向。
        if (raw.charAt(0) !== '/' || raw.charAt(1) === '/' || raw.charAt(1) === '\\') {
            return '';
        }
        return raw;
    }

    function showError(message) {
        $('#loginError').removeClass('hidden').text(message || '登录失败，请稍后重试。');
    }

    $('#loginForm').on('submit', function (event) {
        event.preventDefault();
        var account = $.trim($('#account').val() || '');
        var password = $('#password').val() || '';
        $('#loginError').addClass('hidden').text('');
        if (!account || !password) {
            showError('请输入账号和密码。');
            return;
        }
        var $submit = $('#loginSubmit');
        if ($submit.prop('disabled')) {
            return;
        }
        App.setBusy($submit, true, '登录中…');
        App.sendJson('POST', App.url('api/auth/login'), {account: account, password: password}, {silent: true})
            .then(function () {
                var next = safeNext($form.attr('data-next'));
                window.location.href = next ? App.url(next) : App.url('/');
            })
            .catch(function (failure) {
                App.setBusy($submit, false);
                var message = (failure && failure.message) || App.errorText(failure && failure.code) || '登录失败，请稍后重试。';
                showError(message);
            });
    });
})(window, document, window.jQuery);
