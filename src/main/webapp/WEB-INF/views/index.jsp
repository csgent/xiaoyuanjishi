<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="${empty pageTitle ? '首页' : pageTitle}"/>
<c:set var="activeNav" value="${empty activeNav ? 'home' : activeNav}"/>
<c:set var="bodyClass" value="page-home"/>
<c:set var="pageScript" value="home.js"/>
<%@ include file="common/header.jsp" %>

<section class="hero">
    <div class="container-app">
        <div class="hero__panel">
            <div class="hero__copy">
                <div class="hero__eyebrow">
                    <span class="pulse-dot" aria-hidden="true"></span>
                    校园闲置流转 · 同校同学的闲置集市
                </div>
                <h1>让闲置，<em>继续发光</em>。</h1>
                <p>教材、数码、宿舍好物，在同校同学之间重新流动。支持寄售与以物换物，面交更安心。</p>

                <form class="hero-search" id="heroSearch" role="search">
                    <span class="hero-search__icon" aria-hidden="true">
                        <svg width="18" height="18" viewBox="0 0 20 20" fill="none">
                            <circle cx="8.8" cy="8.8" r="5.6" stroke="currentColor" stroke-width="1.7"/>
                            <path d="m13.2 13.2 3.6 3.6" stroke="currentColor" stroke-width="1.7"
                                  stroke-linecap="round"/>
                        </svg>
                    </span>
                    <label class="visually-hidden" for="heroKeyword">搜索闲置</label>
                    <input id="heroKeyword" name="keyword" type="search"
                           placeholder="搜一搜：教材、自行车、台灯……" autocomplete="off">
                    <button type="submit" class="btn-app btn-app--primary">搜索</button>
                </form>

            </div>

            <div class="hero__visual" aria-hidden="true">
                <div class="loop-orbit loop-orbit--one"></div>
                <div class="loop-orbit loop-orbit--two"></div>
                <div class="loop-card loop-card--back">
                    <img src="${ctx}/static/img/cover-book.svg" alt="" width="280" height="184">
                    <span class="loop-card__tag">教材书籍</span>
                </div>
                <div class="loop-card loop-card--front">
                    <img src="${ctx}/static/img/cover-camera.svg" alt="" width="280" height="184">
                    <span class="loop-card__tag">数码电子</span>
                </div>
                <span class="float-tag float-tag--top">同校面交</span>
                <span class="float-tag float-tag--bottom">以物换物</span>
            </div>
        </div>
    </div>
</section>

<div class="container-app">
    <div class="category-strip" aria-label="物品分类">
        <c:forEach items="${categories}" var="category" varStatus="status">
            <button type="button" class="category-chip ${(empty categoryId ? 0 : categoryId) == category.id ? 'is-active' : ''}"
                    data-category="${category.id}">
                <span class="category-chip__icon" aria-hidden="true">${category.icon}</span>
                <span>${category.name}</span>
                <span class="category-chip__count">${category.count}</span>
            </button>
        </c:forEach>
    </div>

    <c:if test="${not empty recommendations and not empty recommendations.list}">
        <section class="home-recommendation" id="homeRecommendation"
                 aria-labelledby="recommendTitle" data-strategy="${recommendations.strategy}">
            <div class="section-head">
                <div>
                    <h2 id="recommendTitle">猜你喜欢</h2>
                    <p>根据你的浏览与收藏，挑选同校好物</p>
                </div>
                <span class="recommend-strategy ${recommendations.strategy == 'hotlist' ? 'is-hotlist' : 'is-personalized'}"
                      id="recommendStrategy">
                    <span class="recommend-strategy__dot" aria-hidden="true"></span>
                    <c:out value="${recommendations.strategyLabel}"/>
                </span>
            </div>
            <div class="recommend-grid" id="recommendGrid">
                <c:forEach items="${recommendations.list}" var="item" varStatus="status">
                    <article class="recommend-card">
                        <div class="recommend-card__media-wrap">
                            <a class="recommend-card__media" href="${ctx}/items/${item.id}"
                               data-track-item="${item.id}" data-track-action="view"
                               aria-label="查看推荐物品">
                                <img src="<c:out value='${ctx}${item.coverUrl}'/>"
                                     alt="<c:out value='${item.title}'/>" width="480" height="320"
                                     loading="lazy">
                                <span class="mode-badge mode-badge--${item.tradeMode == 'exchange' ? 'swap' : 'consign'}">
                                    <c:out value="${item.tradeModeLabel}"/>
                                </span>
                            </a>
                            <span class="recommend-card__rank" aria-hidden="true">0${status.index + 1}</span>
                        </div>
                        <div class="recommend-card__body">
                            <div class="recommend-card__meta">
                                <span class="recommend-card__category">
                                    <c:out value="${item.categoryName}"/>
                                </span>
                                <span class="meta-dot" aria-hidden="true"></span>
                                <span><c:out value="${item.campus}"/></span>
                            </div>
                            <h3 class="recommend-card__title">
                                <a href="${ctx}/items/${item.id}" data-track-item="${item.id}"
                                   data-track-action="view"><c:out value="${item.title}"/></a>
                            </h3>
                            <p class="recommend-card__reason">
                                <span class="recommend-card__reason-icon" aria-hidden="true">
                                    <svg width="14" height="14" viewBox="0 0 20 20" fill="none">
                                        <path d="M10 2.8 12.1 7l4.6.6-3.4 3.2.8 4.6L10 13.2l-4.1 2.2.8-4.6L3.3 7.6 7.9 7 10 2.8Z"
                                              stroke="currentColor" stroke-width="1.5"
                                              stroke-linejoin="round"/>
                                    </svg>
                                </span>
                                <span><c:out value="${item.reason}"/></span>
                            </p>
                            <div class="recommend-card__footer">
                                <div class="item-price">
                                    <c:choose>
                                        <c:when test="${item.tradeMode == 'consign'}">
                                            <strong>¥ <c:out value="${item.price}"/></strong>
                                            <span class="item-price__note">寄售好价</span>
                                        </c:when>
                                        <c:otherwise>
                                            <strong>以物换物</strong>
                                            <span class="item-price__note">交换</span>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                                <div class="item-owner">
                                    <span class="avatar avatar--sm" aria-hidden="true">同</span>
                                    <span><c:out value="${item.ownerName}"/></span>
                                </div>
                            </div>
                        </div>
                    </article>
                </c:forEach>
            </div>
        </section>
    </c:if>

    <section class="listing" aria-labelledby="listingTitle">
        <div class="section-head">
            <div>
                <h2 id="listingTitle">最新上架</h2>
                <p>来自同校同学的闲置，支持面交、寄售与公益捐赠</p>
            </div>
            <div class="listing-tools">
                <div class="trade-tabs" role="tablist" aria-label="流转方式">
                    <button type="button" class="trade-tab ${(empty mode ? 'all' : mode) == 'all' ? 'is-active' : ''}"
                            data-mode="all" role="tab" aria-selected="${(empty mode ? 'all' : mode) == 'all'}">全部</button>
                    <button type="button" class="trade-tab ${(empty mode ? 'all' : mode) == 'consign' ? 'is-active' : ''}"
                            data-mode="consign" role="tab"
                            aria-selected="${(empty mode ? 'all' : mode) == 'consign'}">寄售</button>
                    <button type="button" class="trade-tab ${(empty mode ? 'all' : mode) == 'charity' ? 'is-active' : ''}"
                            data-mode="charity" role="tab"
                            aria-selected="${(empty mode ? 'all' : mode) == 'charity'}">公益</button>
                    <button type="button" class="trade-tab ${(empty mode ? 'all' : mode) == 'swap' ? 'is-active' : ''}"
                            data-mode="swap" role="tab"
                            aria-selected="${(empty mode ? 'all' : mode) == 'swap'}">交换</button>
                </div>
                <label class="sort-select">
                    <span class="visually-hidden">排序方式</span>
                    <select id="sortSelect">
                        <option value="latest">最新发布</option>
                        <option value="price_asc">价格从低到高</option>
                        <option value="credit_desc">信用优先</option>
                    </select>
                    <svg width="12" height="12" viewBox="0 0 12 12" fill="none" aria-hidden="true">
                        <path d="m3 4.5 3 3 3-3" stroke="currentColor" stroke-width="1.5"
                              stroke-linecap="round" stroke-linejoin="round"/>
                    </svg>
                </label>
            </div>
        </div>

        <div class="inline-error" id="listError" role="alert" hidden>
            <span class="inline-error__icon" aria-hidden="true">!</span>
            <div class="inline-error__body">
                <strong>加载失败，点击重试</strong>
                <p data-error-detail>网络连接失败，请检查网络后重试。</p>
            </div>
            <button type="button" class="btn-app btn-app--ghost btn-app--sm" id="retryLoad">重新加载</button>
        </div>

        <div class="list-loading-bar" id="listLoadingBar" hidden>
            <span class="spinner" aria-hidden="true"></span>
            正在加载更多好物…
        </div>

        <div class="skeleton-grid" id="listLoading" aria-hidden="true" hidden>
            <c:forEach begin="1" end="3">
                <div class="skeleton-card">
                    <div class="skeleton skeleton-card__media"></div>
                    <div class="skeleton-card__body">
                        <div class="skeleton skeleton--sm"></div>
                        <div class="skeleton skeleton--title"></div>
                        <div class="skeleton skeleton--line"></div>
                        <div class="skeleton-card__footer">
                            <div class="skeleton skeleton--price"></div>
                            <div class="skeleton skeleton--avatar"></div>
                        </div>
                    </div>
                </div>
            </c:forEach>
        </div>

        <div class="item-grid" id="itemGrid" data-page="${page.pageNum}"
             data-mode="${empty mode ? 'all' : mode}" data-category="${empty categoryId ? 0 : categoryId}"
             data-page-size="${page.pageSize}" data-total-pages="${page.totalPages}" aria-live="polite">
            <c:forEach items="${page.list}" var="item">
                <article class="item-card">
                    <a class="item-card__media" href="${ctx}/items/${item.id}"
                       data-item-link="${item.id}" data-track-item="${item.id}"
                       data-track-action="view" aria-label="查看 ${item.title}">
                        <img src="${ctx}${item.coverUrl}" alt="${item.title}" width="640" height="420"
                             loading="lazy">
                        <span class="mode-badge mode-badge--${item.modeKey}">${item.modeLabel}</span>
                    </a>
                    <div class="item-card__body">
                        <div class="item-card__meta">
                            <span class="condition-tag">${item.conditionLevel}</span>
                            <span class="meta-dot" aria-hidden="true"></span>
                            <span>${item.campus}</span>
                            <span class="meta-dot" aria-hidden="true"></span>
                            <span>${item.timeLabel}</span>
                        </div>
                        <h3 class="item-card__title">
                            <a href="${ctx}/items/${item.id}" data-item-link="${item.id}"
                               data-track-item="${item.id}" data-track-action="view">${item.title}</a>
                        </h3>
                        <div class="item-card__footer">
                            <div class="item-price ${item.priceClass}">
                                <strong>${item.priceLabel}</strong>
                                <span class="item-price__note">${item.priceNote}</span>
                            </div>
                            <div class="item-owner">
                                <span class="avatar avatar--sm">${item.ownerInitial}</span>
                                <span>${item.ownerName}</span>
                            </div>
                        </div>
                    </div>
                </article>
            </c:forEach>
        </div>

        <div class="empty-state" id="emptyState" hidden>
            <img src="${ctx}/static/img/empty-box.svg" alt="" width="160" height="120">
            <h3>这里还没有闲置</h3>
            <p>换个分类看看，或者成为第一个在这里发布的人。</p>
            <div class="empty-state__actions">
                <a class="btn-app btn-app--primary" href="${ctx}/items/new" data-nav="publish">去发布第一件闲置</a>
                <button type="button" class="btn-app btn-app--ghost" data-action="reset-list">看看全部闲置</button>
            </div>
        </div>

        <div id="pagerWrap">
            <%@ include file="common/pagination.jsp" %>
        </div>
    </section>

</div>

<template id="itemCardTemplate">
    <article class="item-card">
        <a class="item-card__media" href="#" data-item-link="">
            <img src="" alt="" width="640" height="420" loading="lazy">
            <span class="mode-badge"></span>
        </a>
        <div class="item-card__body">
            <div class="item-card__meta">
                <span class="condition-tag"></span>
                <span class="meta-dot" aria-hidden="true"></span>
                <span class="js-campus"></span>
                <span class="meta-dot" aria-hidden="true"></span>
                <span class="js-time"></span>
            </div>
            <h3 class="item-card__title">
                <a href="#" data-item-link=""></a>
            </h3>
            <div class="item-card__footer">
                <div class="item-price">
                    <strong></strong>
                    <span class="item-price__note"></span>
                </div>
                <div class="item-owner">
                    <span class="avatar avatar--sm"></span>
                    <span class="js-owner"></span>
                </div>
            </div>
        </div>
    </article>
</template>

<%@ include file="common/footer.jsp" %>
