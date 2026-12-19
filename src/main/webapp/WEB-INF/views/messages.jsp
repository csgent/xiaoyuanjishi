<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="消息通知"/>
<c:set var="activeNav" value="messages"/>
<c:set var="pageStyle" value="pages.css"/>
<c:set var="pageScript" value="messages.js"/>
<c:set var="bodyClass" value="page-messages"/>
<%@ include file="common/header.jsp" %>

<div class="container-app page-main" id="messagesPage">
    <div class="page-head">
        <div>
            <h1>消息通知</h1>
            <p>流转进度、审核结果、信用变动和面交提醒都会出现在这里。</p>
        </div>
        <div class="page-head__actions">
            <a class="btn-app btn-app--ghost btn-app--sm" href="${ctx}/orders">我的流转单</a>
            <a class="btn-app btn-app--ghost btn-app--sm" href="${ctx}/appointments">面交预约</a>
        </div>
    </div>

    <div class="panel">
        <div class="toolbar-row">
            <div class="filter-pills" id="messageFilters" role="group" aria-label="按已读状态筛选">
                <button type="button" class="filter-pill is-active" data-read="">全部</button>
                <button type="button" class="filter-pill" data-read="0">未读</button>
                <button type="button" class="filter-pill" data-read="1">已读</button>
            </div>
            <span class="search-summary" id="messageCounts"></span>
            <button type="button" class="btn-app btn-app--ghost btn-app--sm" id="markAllReadBtn" style="margin-left:auto">全部标为已读</button>
        </div>

        <div id="messagesError" class="form-alert hidden" role="alert"></div>

        <div id="messagesLoading" class="state-box">
            <span class="spinner" aria-hidden="true"></span>
            正在加载消息…
        </div>

        <div id="messageList" class="list-stack" hidden></div>

        <div id="messagesEmpty" class="state-box" hidden>
            <strong id="messagesEmptyTitle">暂时没有消息</strong>
            <p id="messagesEmptyText">有新的流转进度或审核结果时，我们会在这里通知你。</p>
            <a class="btn-app btn-app--ghost btn-app--sm" href="${ctx}/items">去闲置集市逛逛</a>
        </div>

        <div id="messagesPager" class="toolbar-row" style="justify-content:center;margin:18px 0 0" hidden></div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
