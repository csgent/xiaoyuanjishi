(function (window, document) {
    'use strict';

    var App = window.App;
    if (!App) {
        return;
    }

    var PAGE_SIZE = 8;
    var RULE_LABELS = {
        PUBLISH: '发布闲置',
        FINISH: '完成流转',
        GOOD_REVIEW: '获得好评',
        NO_SHOW: '面交爽约',
        REPORT_VALID: '举报核实成立',
        TIMEOUT: '超时未处理'
    };

    var state = {
        pageNum: 1,
        totalPages: 0,
        sequence: 0,
        loading: false
    };

    function byId(id) {
        return document.getElementById(id);
    }

    function trimmed(value) {
        if (value === null || value === undefined) {
            return '';
        }
        return String(value).trim();
    }

    function toNumber(value, fallback) {
        var number = Number(value);
        return isFinite(number) ? number : fallback;
    }

    function setText(id, value) {
        var element = byId(id);
        if (element) {
            element.textContent = value;
        }
    }

    function createStateBox(title, text, extraClass) {
        var box = document.createElement('div');
        box.className = 'record-state' + (extraClass ? ' ' + extraClass : '');
        if (title) {
            var strong = document.createElement('strong');
            strong.textContent = title;
            box.appendChild(strong);
        }
        if (text) {
            var paragraph = document.createElement('p');
            paragraph.textContent = text;
            box.appendChild(paragraph);
        }
        return box;
    }

    function ruleLabel(code) {
        var value = trimmed(code);
        if (!value) {
            return '';
        }
        return RULE_LABELS[value]
            ? RULE_LABELS[value] + '（' + value + '）'
            : value;
    }

    function addMeta(meta, label, value) {
        var text = trimmed(value);
        if (!text) {
            return;
        }
        var item = document.createElement('span');
        var labelElement = document.createElement('span');
        labelElement.className = 'credit-log-item__meta-label';
        labelElement.textContent = label + '：';
        var valueElement = document.createElement('span');
        valueElement.textContent = text;
        item.appendChild(labelElement);
        item.appendChild(valueElement);
        meta.appendChild(item);
    }

    function buildLogItem(rawItem) {
        var item = rawItem || {};
        var row = document.createElement('div');
        row.className = 'credit-log-item';

        var main = document.createElement('div');
        main.className = 'credit-log-item__main';

        var title = document.createElement('p');
        title.className = 'credit-log-item__title';
        var remark = trimmed(item.remark);
        title.textContent = remark || trimmed(item.ruleCode) || '信用分变动';
        main.appendChild(title);

        var meta = document.createElement('p');
        meta.className = 'credit-log-item__meta';
        addMeta(meta, '规则', ruleLabel(item.ruleCode));
        addMeta(meta, '关联单号', item.bizNo);
        addMeta(meta, '时间', item.createdAt);
        if (meta.childNodes.length > 0) {
            main.appendChild(meta);
        }

        var side = document.createElement('div');
        side.className = 'credit-log-item__side';

        var change = toNumber(item.changeValue, 0);
        var changeElement = document.createElement('span');
        changeElement.className = 'credit-log-item__change '
            + (change > 0 ? 'is-plus' : (change < 0 ? 'is-minus' : 'is-zero'));
        changeElement.textContent = (change > 0 ? '+' : '') + change;
        side.appendChild(changeElement);

        if (item.afterValue !== null && item.afterValue !== undefined && item.afterValue !== '') {
            var afterElement = document.createElement('span');
            afterElement.className = 'credit-log-item__after';
            afterElement.textContent = '结余 ' + item.afterValue + ' 分';
            side.appendChild(afterElement);
        }

        row.appendChild(main);
        row.appendChild(side);
        return row;
    }

    function disablePager() {
        var previous = byId('creditLogPrev');
        var next = byId('creditLogNext');
        if (previous) {
            previous.disabled = true;
        }
        if (next) {
            next.disabled = true;
        }
    }

    function updatePager(pageNum, totalPages) {
        var previous = byId('creditLogPrev');
        var next = byId('creditLogNext');
        var info = byId('creditLogPageInfo');
        if (previous) {
            previous.disabled = pageNum <= 1;
        }
        if (next) {
            next.disabled = totalPages === 0 || pageNum >= totalPages;
        }
        if (info) {
            info.textContent = totalPages === 0
                ? '暂无记录'
                : '第 ' + pageNum + ' / ' + totalPages + ' 页';
        }
    }

    function renderLogPage(data) {
        var host = byId('creditLogList');
        if (!host) {
            return;
        }
        var list = data && Array.isArray(data.list) ? data.list : [];
        var total = Math.max(0, toNumber(data && data.total, 0));
        var totalPages = Math.max(0, toNumber(data && data.totalPages,
            total > 0 ? Math.ceil(total / PAGE_SIZE) : 0));
        if (total > 0 && totalPages === 0) {
            totalPages = Math.ceil(total / PAGE_SIZE);
        }
        var pageNum = Math.max(1, toNumber(data && data.pageNum, state.pageNum));

        if (totalPages > 0 && pageNum > totalPages) {
            state.pageNum = totalPages;
            loadLogs();
            return;
        }
        if (totalPages === 0) {
            pageNum = 1;
        }

        state.pageNum = pageNum;
        state.totalPages = totalPages;
        host.setAttribute('aria-busy', 'false');
        host.textContent = '';

        if (list.length === 0) {
            host.appendChild(createStateBox(
                '暂无信用分流水',
                '完成流转、获得好评等信用行为后，流水会出现在这里。'
            ));
        } else {
            var i;
            for (i = 0; i < list.length; i++) {
                host.appendChild(buildLogItem(list[i]));
            }
        }

        setText('creditLogTotal', '共 ' + total + ' 条');
        updatePager(pageNum, totalPages);
    }

    function renderLogError(failure) {
        var host = byId('creditLogList');
        if (!host) {
            return;
        }
        host.setAttribute('aria-busy', 'false');
        host.textContent = '';
        var message = failure && failure.message
            ? failure.message
            : '信用分流水加载失败，请稍后重试。';
        var box = createStateBox('流水加载失败', message, 'record-state--error');
        var retry = document.createElement('button');
        retry.type = 'button';
        retry.className = 'btn-app btn-app--ghost btn-app--sm';
        retry.textContent = '重新加载';
        retry.addEventListener('click', function () {
            loadLogs();
        });
        box.appendChild(retry);
        host.appendChild(box);
        setText('creditLogTotal', '加载失败');
        var info = byId('creditLogPageInfo');
        if (info) {
            info.textContent = '—';
        }
        disablePager();
    }

    function loadLogs() {
        var host = byId('creditLogList');
        if (!host) {
            return;
        }
        var sequence = ++state.sequence;
        state.loading = true;
        host.setAttribute('aria-busy', 'true');
        host.textContent = '';
        host.appendChild(createStateBox('', '正在加载信用分流水…'));
        disablePager();

        App.get(App.url('api/credits/logs'), {
            pageNum: state.pageNum,
            pageSize: PAGE_SIZE
        }, {silent: true}).then(function (data) {
            if (sequence !== state.sequence) {
                return;
            }
            state.loading = false;
            renderLogPage(data || {});
        }).catch(function (failure) {
            if (sequence !== state.sequence) {
                return;
            }
            state.loading = false;
            renderLogError(failure);
        });
    }

    function bindPager() {
        var previous = byId('creditLogPrev');
        var next = byId('creditLogNext');
        if (previous) {
            previous.addEventListener('click', function () {
                if (state.loading || state.pageNum <= 1) {
                    return;
                }
                state.pageNum -= 1;
                loadLogs();
            });
        }
        if (next) {
            next.addEventListener('click', function () {
                if (state.loading || state.pageNum >= state.totalPages) {
                    return;
                }
                state.pageNum += 1;
                loadLogs();
            });
        }
    }

    function init() {
        if (!byId('creditLogList')) {
            return;
        }
        bindPager();
        loadLogs();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})(window, document);
