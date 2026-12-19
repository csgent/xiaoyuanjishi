<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="搜索闲置"/>
<c:set var="activeNav" value="market"/>
<c:set var="pageStyle" value="pages.css"/>
<c:set var="pageScript" value="search.js"/>
<c:set var="bodyClass" value="page-search"/>
<%@ include file="common/header.jsp" %>

<div class="container-app page-main" id="searchPage">
    <div class="page-head">
        <div>
            <h1>搜索闲置</h1>
            <p>按关键词、分类、成色、校区和价格，找到同校同学的在售物品</p>
        </div>
        <div class="page-head__actions">
            <a class="btn-app btn-app--ghost" href="${ctx}/items">返回集市</a>
        </div>
    </div>

    <div class="search-layout">
        <aside class="panel filter-panel">
            <form id="searchForm" role="search" novalidate>
                <div class="field">
                    <label for="kw">关键词</label>
                    <input id="kw" class="control" type="search" placeholder="如：教材、台灯" autocomplete="off">
                </div>
                <div class="field">
                    <label for="category">分类</label>
                    <select id="category" class="control">
                        <option value="">全部分类</option>
                    </select>
                </div>
                <div class="field">
                    <label for="condition">成色</label>
                    <select id="condition" class="control">
                        <option value="">不限</option>
                    </select>
                </div>
                <div class="field">
                    <label for="campus">校区</label>
                    <select id="campus" class="control">
                        <option value="">全部校区</option>
                    </select>
                </div>
                <div class="field">
                    <span class="field__label">寄售价格区间（元）</span>
                    <div class="price-range">
                        <input id="minPrice" class="control" type="number" min="0" step="0.01" placeholder="最低" aria-label="最低价格">
                        <span>—</span>
                        <input id="maxPrice" class="control" type="number" min="0" step="0.01" placeholder="最高" aria-label="最高价格">
                    </div>
                </div>
                <div class="form-actions">
                    <button type="submit" class="btn-app btn-app--primary" id="searchSubmit">搜索</button>
                    <a class="btn-app btn-app--ghost" href="${ctx}/search">重置</a>
                </div>
            </form>
        </aside>

        <section aria-label="搜索结果">
            <div class="search-toolbar">
                <div class="search-summary" id="searchSummary">正在准备搜索…</div>
                <label class="sort-select">
                    <span class="visually-hidden">排序方式</span>
                    <select id="searchSort" class="control" style="min-height:36px;width:auto">
                        <option value="latest">最新发布</option>
                        <option value="price_asc">价格从低到高</option>
                        <option value="credit_desc">信用优先</option>
                    </select>
                </label>
            </div>

            <div class="form-alert hidden" id="searchError" role="alert"></div>
            <div class="state-box" id="searchLoading"><span class="spinner" aria-hidden="true"></span> 正在搜索…</div>
            <div class="results-grid" id="searchResults"></div>
            <div class="state-box" id="searchEmpty" hidden>
                <strong id="searchEmptyTitle">没有找到匹配的物品</strong>
                <p id="searchEmptyText" style="margin:0 0 14px"></p>
                <a class="btn-app btn-app--primary btn-app--sm" href="${ctx}/items">看看全部闲置</a>
            </div>
            <div class="toolbar-row" id="searchPager" style="justify-content:center;margin-top:22px" hidden></div>
        </section>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
