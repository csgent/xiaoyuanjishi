<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="我的闲置"/>
<c:set var="activeNav" value="my-items"/>
<c:set var="pageStyle" value="pages.css"/>
<c:set var="pageScript" value="my-items.js"/>
<c:set var="bodyClass" value="page-my-items"/>
<%@ include file="common/header.jsp" %>

<div class="container-app page-main" id="myItemsPage">
    <div class="page-head">
        <div>
            <h1>我的闲置</h1>
            <p>管理你发布的物品：待审核、在售、已锁定与已下架的状态都在这里。</p>
        </div>
        <div class="page-head__actions">
            <a class="btn-app btn-app--primary" href="${ctx}/items/new">发布闲置</a>
        </div>
    </div>

    <div class="panel">
        <div class="toolbar-row">
            <div class="filter-pills" id="myItemFilters" role="group" aria-label="按状态筛选">
                <button type="button" class="filter-pill is-active" data-status="">全部</button>
                <button type="button" class="filter-pill" data-status="0">待审核</button>
                <button type="button" class="filter-pill" data-status="1">在售</button>
                <button type="button" class="filter-pill" data-status="2">已锁定</button>
                <button type="button" class="filter-pill" data-status="3">已下架</button>
                <button type="button" class="filter-pill" data-status="4">已删除</button>
            </div>
            <span class="search-summary" id="myItemsSummary" style="margin-left:auto"></span>
        </div>

        <div id="myItemsError" class="form-alert hidden" role="alert"></div>

        <div id="myItemsLoading" class="state-box">
            <span class="spinner" aria-hidden="true"></span>
            正在加载我的闲置…
        </div>

        <div id="myItemsList" class="list-stack" hidden></div>

        <div id="myItemsEmpty" class="state-box" hidden>
            <strong id="myItemsEmptyTitle">这里还没有物品</strong>
            <p id="myItemsEmptyText">发布你的第一件闲置，让它继续在校园里流动。</p>
            <a class="btn-app btn-app--primary btn-app--sm" href="${ctx}/items/new">发布闲置</a>
        </div>

        <div id="myItemsPager" class="toolbar-row" style="justify-content:center;margin:18px 0 0" hidden></div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
