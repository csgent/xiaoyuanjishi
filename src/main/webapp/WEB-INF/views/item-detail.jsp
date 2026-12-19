<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="物品详情"/>
<c:set var="activeNav" value="market"/>
<c:set var="pageStyle" value="pages.css"/>
<c:set var="pageScript" value="item-detail.js"/>
<c:set var="bodyClass" value="page-detail"/>
<%@ include file="common/header.jsp" %>

<div class="container-app page-main" id="itemDetail" data-item-id="${itemId}">
    <nav aria-label="面包屑" class="muted" style="margin-bottom:14px;font-size:13px">
        <a href="${ctx}/">首页</a> / <a href="${ctx}/items">闲置集市</a> / <span>物品详情</span>
    </nav>

    <div id="detailLoading" class="state-box">
        <span class="spinner" aria-hidden="true"></span>
        正在加载物品信息…
    </div>

    <div id="detailError" class="state-box" hidden>
        <strong id="detailErrorTitle">物品暂时无法查看</strong>
        <p id="detailErrorText"></p>
        <a class="btn-app btn-app--ghost btn-app--sm" href="${ctx}/items">返回闲置集市</a>
    </div>

    <div id="detailContent" hidden>
        <article class="panel">
            <div class="detail-grid">
                <div class="detail-gallery">
                    <div class="detail-gallery__main">
                        <img id="detailMainImage" src="${ctx}/static/img/empty-box.svg" alt="物品图片">
                    </div>
                    <div class="detail-gallery__thumbs" id="detailThumbs"></div>
                </div>

                <div class="detail-info">
                    <div class="detail-info__meta">
                        <span class="mode-badge" id="detailModeBadge"></span>
                        <span class="condition-tag" id="detailCondition"></span>
                        <span class="tag tag--muted" id="detailStatus"></span>
                    </div>
                    <h1 class="detail-info__title" id="detailTitle"></h1>
                    <div class="detail-price" id="detailPrice"></div>

                    <ul class="detail-list">
                        <li><span class="k">分类</span><span id="detailCategory"></span></li>
                        <li><span class="k">校区</span><span id="detailCampus"></span></li>
                        <li><span class="k">面交地点</span><span id="detailPlace"></span></li>
                        <li><span class="k">发布时间</span><span id="detailTime"></span></li>
                        <li><span class="k">浏览量</span><span id="detailViews"></span></li>
                        <li id="detailExpectRow"><span class="k">期望交换</span><span id="detailExpect"></span></li>
                    </ul>

                    <div class="detail-block">
                        <h3>物品描述</h3>
                        <p id="detailDescription"></p>
                    </div>

                    <div class="seller-card">
                        <span class="avatar" id="detailSellerAvatar" aria-hidden="true">同</span>
                        <div>
                            <div class="seller-card__name" id="detailSellerName"></div>
                            <div class="seller-card__sub" id="detailSellerCredit"></div>
                        </div>
                    </div>

                    <div class="detail-actions" id="detailActions"></div>
                    <div class="status-panel" id="detailStatusNote" hidden style="margin-top:14px"></div>
                </div>
            </div>
        </article>

        <section id="detailRecommendationSection" hidden style="margin-top:34px">
            <div class="section-head">
                <div>
                    <h2>更多同类好物</h2>
                    <p>来自同分类的在售闲置</p>
                </div>
            </div>
            <div class="item-grid" id="detailRecommendations"></div>
        </section>
    </div>

    <div class="overlay" id="orderOverlay" hidden role="dialog" aria-modal="true"
         aria-labelledby="orderOverlayTitle">
        <div class="overlay__card">
            <h2 id="orderOverlayTitle">发起流转</h2>
            <p id="orderOverlayText"></p>
            <div id="orderOverlayBody"></div>
            <div class="overlay__actions" id="orderOverlayActions"></div>
        </div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
