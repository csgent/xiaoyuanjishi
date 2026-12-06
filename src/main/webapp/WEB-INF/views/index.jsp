<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="首页"/>
<c:set var="activeNav" value="home"/>
<c:set var="bodyClass" value="page-home"/>
<c:set var="pageScript" value="home.js"/>
<%@ include file="common/header.jsp" %>

<section class="hero">
    <div class="container-app">
        <div class="hero__panel">
            <div class="hero__copy">
                <div class="hero__eyebrow">
                    <span class="pulse-dot" aria-hidden="true"></span>
                    校园闲置流转 · 本周 128 件新上架
                </div>
                <h1>让闲置，<em>继续发光</em>。</h1>
                <p>教材、数码、宿舍好物，在同校同学之间重新流动。支持寄售、以物换物与公益捐赠，面交更安心。</p>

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

                <div class="hero__stats">
                    <div class="hero-stat"><strong>2,486</strong><span>件闲置在售</span></div>
                    <div class="hero-stat"><strong>1,320</strong><span>次成功流转</span></div>
                    <div class="hero-stat"><strong>98<small>%</small></strong><span>面交好评率</span></div>
                </div>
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
                <div class="match-chip">
                    <span class="match-chip__avatars"><span>林</span><span>周</span></span>
                    <span class="match-chip__text">
                        <strong>匹配成功</strong>
                        <small>刚刚完成一次流转</small>
                    </span>
                    <span class="match-chip__check">✓</span>
                </div>
                <span class="float-tag float-tag--top">同校面交</span>
                <span class="float-tag float-tag--bottom">低碳 +12kg</span>
            </div>
        </div>
    </div>
</section>

<div class="container-app">
    <c:set var="alertType" value="info"/>
    <c:set var="alertTitle" value="开学季 · 闲置流转周"/>
    <c:set var="alertMessage" value="发布闲置得 2 积分，完成面交再得 5 积分。公益捐赠还可获得社团认证凭证。"/>
    <c:set var="alertActionText" value="查看规则"/>
    <c:set var="alertActionUrl" value="${ctx}/rules"/>
    <c:set var="alertDismissible" value="true"/>
    <%@ include file="common/alert.jsp" %>

    <div class="category-strip" aria-label="物品分类">
        <c:forEach items="${categories}" var="category" varStatus="status">
            <button type="button" class="category-chip ${status.first ? 'is-active' : ''}"
                    data-category="${category.id}">
                <span class="category-chip__icon" aria-hidden="true">${category.icon}</span>
                <span>${category.name}</span>
                <span class="category-chip__count">${category.count}</span>
            </button>
        </c:forEach>
    </div>

    <section class="listing" aria-labelledby="listingTitle">
        <div class="section-head">
            <div>
                <h2 id="listingTitle">最新上架</h2>
                <p>来自同校同学的闲置，支持面交、寄售与公益捐赠</p>
            </div>
            <div class="listing-tools">
                <div class="trade-tabs" role="tablist" aria-label="流转方式">
                    <button type="button" class="trade-tab is-active" data-mode="all"
                            role="tab" aria-selected="true">全部</button>
                    <button type="button" class="trade-tab" data-mode="consign"
                            role="tab" aria-selected="false">寄售</button>
                    <button type="button" class="trade-tab" data-mode="charity"
                            role="tab" aria-selected="false">公益</button>
                    <button type="button" class="trade-tab" data-mode="swap"
                            role="tab" aria-selected="false">交换</button>
                </div>
                <label class="sort-select">
                    <span class="visually-hidden">排序方式</span>
                    <select id="sortSelect">
                        <option value="latest">最新发布</option>
                        <option value="priceAsc">价格从低到高</option>
                        <option value="credit">信用优先</option>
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

        <div class="item-grid" id="itemGrid" data-page="${page.pageNum}" data-mode="all"
             data-category="0" aria-live="polite">
            <c:forEach items="${page.list}" var="item">
                <article class="item-card">
                    <a class="item-card__media" href="${ctx}/items/${item.id}"
                       data-item-link="${item.id}" aria-label="查看 ${item.title}">
                        <img src="${ctx}${item.coverUrl}" alt="${item.title}" width="640" height="420"
                             loading="lazy">
                        <span class="mode-badge mode-badge--${item.modeKey}">${item.modeLabel}</span>
                    </a>
                    <button type="button" class="fav-btn" data-favorite="${item.id}"
                            aria-label="收藏 ${item.title}">
                        <svg width="16" height="16" viewBox="0 0 20 20" fill="none" aria-hidden="true">
                            <path d="M10 17s-6.2-3.7-6.2-8.2A3.4 3.4 0 0 1 10 6.4a3.4 3.4 0 0 1 6.2 2.4C16.2 13.3 10 17 10 17Z"
                                  stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>
                        </svg>
                    </button>
                    <div class="item-card__body">
                        <div class="item-card__meta">
                            <span class="condition-tag">${item.conditionLevel}</span>
                            <span class="meta-dot" aria-hidden="true"></span>
                            <span>${item.campus}</span>
                            <span class="meta-dot" aria-hidden="true"></span>
                            <span>${item.timeLabel}</span>
                        </div>
                        <h3 class="item-card__title">
                            <a href="${ctx}/items/${item.id}" data-item-link="${item.id}">${item.title}</a>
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

    <section class="state-lab" aria-labelledby="stateTitle">
        <div class="section-head">
            <div>
                <h2 id="stateTitle">状态组件</h2>
                <p>分页加载、空列表与失败重试的完整形态，与列表共用同一套样式</p>
            </div>
            <span class="state-lab__hint">交互状态示例</span>
        </div>
        <div class="state-lab__grid">
            <article class="state-preview">
                <div class="state-preview__head">
                    <span class="state-preview__label">加载中</span>
                    <span class="state-preview__meta">Skeleton</span>
                </div>
                <div class="mini-skeleton" aria-hidden="true">
                    <div class="skeleton mini-skeleton__media"></div>
                    <div class="skeleton skeleton--title"></div>
                    <div class="skeleton skeleton--line"></div>
                    <div class="mini-skeleton__row">
                        <div class="skeleton skeleton--price"></div>
                        <div class="skeleton skeleton--avatar"></div>
                    </div>
                </div>
                <p class="state-preview__note">保留列表高度，避免加载时页面跳动。</p>
            </article>

            <article class="state-preview">
                <div class="state-preview__head">
                    <span class="state-preview__label">空状态</span>
                    <span class="state-preview__meta">Empty</span>
                </div>
                <div class="mini-empty">
                    <img src="${ctx}/static/img/empty-box.svg" alt="" width="78" height="58">
                    <strong>还没有匹配的闲置</strong>
                    <p>发布一件，让循环从你开始。</p>
                    <a class="btn-app btn-app--primary btn-app--sm" href="${ctx}/items/new"
                       data-nav="publish">去发布</a>
                </div>
            </article>

            <article class="state-preview">
                <div class="state-preview__head">
                    <span class="state-preview__label">错误重试</span>
                    <span class="state-preview__meta">Error</span>
                </div>
                <div class="mini-error">
                    <span class="mini-error__icon" aria-hidden="true">!</span>
                    <strong>加载失败，点击重试</strong>
                    <p>网络连接中断，已有内容不会被清空。</p>
                    <button type="button" class="btn-app btn-app--ghost btn-app--sm"
                            data-demo-retry>重新加载</button>
                </div>
            </article>
        </div>
    </section>
</div>

<template id="itemCardTemplate">
    <article class="item-card">
        <a class="item-card__media" href="#" data-item-link="">
            <img src="" alt="" width="640" height="420" loading="lazy">
            <span class="mode-badge"></span>
        </a>
        <button type="button" class="fav-btn" aria-label="收藏">
            <svg width="16" height="16" viewBox="0 0 20 20" fill="none" aria-hidden="true">
                <path d="M10 17s-6.2-3.7-6.2-8.2A3.4 3.4 0 0 1 10 6.4a3.4 3.4 0 0 1 6.2 2.4C16.2 13.3 10 17 10 17Z"
                      stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>
            </svg>
        </button>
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