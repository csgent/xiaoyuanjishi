<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="我的流转单"/>
<c:set var="activeNav" value="orders"/>
<c:set var="pageStyle" value="pages.css"/>
<c:set var="pageScript" value="orders.js"/>
<c:set var="bodyClass" value="page-orders"/>
<%@ include file="common/header.jsp" %>

<div class="container-app page-main" id="ordersPage">
    <div class="page-head">
        <div>
            <h1>我的流转单</h1>
            <p>确认对方的交换或寄售邀请，约定面交时间，完成这次校园流转。</p>
        </div>
        <div class="page-head__actions">
            <a class="btn-app btn-app--ghost btn-app--sm" href="${ctx}/items">去集市逛逛</a>
        </div>
    </div>

    <div class="panel">
        <div class="toolbar-row">
            <div class="filter-pills" id="orderFilters" role="group" aria-label="按状态筛选">
                <button type="button" class="filter-pill is-active" data-status="">全部</button>
                <button type="button" class="filter-pill" data-status="0">待确认</button>
                <button type="button" class="filter-pill" data-status="1">已确认</button>
                <button type="button" class="filter-pill" data-status="2">待面交</button>
                <button type="button" class="filter-pill" data-status="3">已完成</button>
                <button type="button" class="filter-pill" data-status="4">已取消</button>
                <button type="button" class="filter-pill" data-status="5">已违约</button>
            </div>
            <span class="search-summary" id="ordersSummary" style="margin-left:auto"></span>
        </div>

        <div id="ordersError" class="form-alert hidden" role="alert"></div>

        <div id="ordersLoading" class="state-box">
            <span class="spinner" aria-hidden="true"></span>
            正在加载流转单…
        </div>

        <div id="ordersList" class="list-stack" hidden></div>

        <div id="ordersEmpty" class="state-box" hidden>
            <strong id="ordersEmptyTitle">还没有流转单</strong>
            <p id="ordersEmptyText">在闲置集市看中合适的物品后，可以在物品详情页发起交换或寄售。</p>
            <a class="btn-app btn-app--primary btn-app--sm" href="${ctx}/items">去闲置集市</a>
        </div>

        <div id="ordersPager" class="toolbar-row" style="justify-content:center;margin:18px 0 0" hidden></div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
