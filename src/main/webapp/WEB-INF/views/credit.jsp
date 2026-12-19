<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="信用档案"/>
<c:set var="activeNav" value="credit"/>
<c:set var="bodyClass" value="page-credit"/>
<c:set var="pageStyle" value="profile.css"/>
<c:set var="pageScript" value="credit.js"/>
<%@ include file="common/header.jsp" %>

<section class="credit-page">
    <div class="container-app">
        <c:choose>
            <c:when test="${guest}">
                <div class="profile-guest">
                    <div class="profile-guest__icon" aria-hidden="true">
                        <svg width="34" height="34" viewBox="0 0 24 24" fill="none">
                            <path d="M12 3.2 14.7 8.7l6.1.9-4.4 4.3 1 6.1L12 17.1 6.6 20l1-6.1-4.4-4.3 6.1-.9L12 3.2Z"
                                  stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"/>
                        </svg>
                    </div>
                    <p class="profile-eyebrow">信用档案</p>
                    <h1>登录后查看你的信用档案</h1>
                    <p>登录后即可查看当前信用分、信用等级、发布权益以及每一笔信用分变动流水。</p>
                    <div class="profile-guest__actions">
                        <a class="btn-app btn-app--primary" href="${ctx}/login">去登录</a>
                        <a class="btn-app btn-app--ghost" href="${ctx}/">返回首页</a>
                    </div>
                </div>
            </c:when>
            <c:otherwise>
                <div class="credit-hero">
                    <div class="credit-hero__copy">
                        <p class="profile-eyebrow">信用档案</p>
                        <h1>你的每一次守约，都在积累信用。</h1>
                        <p class="credit-hero__desc">信用分由履约、捐赠与校园互助行为综合计算。保持良好的流转习惯，解锁更多校园权益。</p>
                    </div>
                    <div class="credit-hero__score">
                        <span class="credit-hero__label">当前信用分</span>
                        <strong id="creditScore"><c:out value="${profile.creditScore}"/></strong>
                        <span class="credit-level-badge" id="creditLevel"><c:out value="${profile.level}"/></span>
                        <a class="credit-back-link" href="${ctx}/profile">← 返回个人中心</a>
                    </div>
                </div>

                <div class="credit-grid">
                    <section class="profile-card credit-overview" aria-labelledby="creditOverviewTitle">
                        <div class="profile-card__head">
                            <p class="profile-eyebrow">信用概览</p>
                            <h2 id="creditOverviewTitle">等级与权益</h2>
                            <p class="profile-card__desc">信用分越高，等级越高，可享受的校园流转权益也越多。</p>
                        </div>

                        <c:choose>
                            <c:when test="${profile.publishAllowed}">
                                <p class="credit-status credit-status--ok">当前已解锁发布权限，可正常发布闲置与求助。</p>
                            </c:when>
                            <c:otherwise>
                                <p class="credit-status credit-status--warn">
                                    信用分达到 ${profile.publishThreshold} 分即可解锁发布权限，当前还差
                                    <strong>${profile.publishThreshold - profile.creditScore}</strong> 分。
                                </p>
                            </c:otherwise>
                        </c:choose>

                        <div class="credit-progress" role="progressbar" aria-label="信用分进度"
                             aria-valuemin="0" aria-valuemax="100" aria-valuenow="${profile.creditScore}">
                            <span class="credit-progress__bar"
                                  style="width: ${profile.creditScore >= 100 ? 100 : (profile.creditScore <= 0 ? 0 : profile.creditScore)}%;"></span>
                        </div>
                        <div class="credit-progress__scale" aria-hidden="true">
                            <span>0</span><span>发布线 ${profile.publishThreshold}</span><span>100</span>
                        </div>

                        <div class="credit-rules">
                            <div class="credit-rule ${profile.creditScore >= 90 ? 'is-current' : ''}">
                                <c:if test="${profile.creditScore >= 90}"><span class="credit-rule__current">当前等级</span></c:if>
                                <span class="credit-rule__score">90 – 100</span>
                                <strong>优秀</strong>
                                <p>信用状况出色，发布、求助与公益参与权益全面开放。</p>
                            </div>
                            <div class="credit-rule ${profile.creditScore >= 70 && profile.creditScore < 90 ? 'is-current' : ''}">
                                <c:if test="${profile.creditScore >= 70 && profile.creditScore < 90}"><span class="credit-rule__current">当前等级</span></c:if>
                                <span class="credit-rule__score">70 – 89</span>
                                <strong>良好</strong>
                                <p>信用状况稳定，可正常发布并参与流转与公益捐赠。</p>
                            </div>
                            <div class="credit-rule ${profile.creditScore >= 60 && profile.creditScore < 70 ? 'is-current' : ''}">
                                <c:if test="${profile.creditScore >= 60 && profile.creditScore < 70}"><span class="credit-rule__current">当前等级</span></c:if>
                                <span class="credit-rule__score">60 – 69</span>
                                <strong>一般</strong>
                                <p>刚达到发布门槛，按时履约有助于逐步提升信用分。</p>
                            </div>
                            <div class="credit-rule ${profile.creditScore < 60 ? 'is-current' : ''}">
                                <c:if test="${profile.creditScore < 60}"><span class="credit-rule__current">当前等级</span></c:if>
                                <span class="credit-rule__score">0 – 59</span>
                                <strong>受限</strong>
                                <p>暂未达到发布门槛，请先完成守约流转或参与校园公益。</p>
                            </div>
                        </div>

                        <div class="credit-publish-note">
                            <strong>发布门槛</strong>
                            <p>信用分不低于 ${profile.publishThreshold} 分方可发布闲置与求助。完成一次流转、获得对方好评均可提升信用分；面交爽约、超时未处理等行为会扣减信用分。</p>
                        </div>
                    </section>

                    <section class="profile-card credit-log-card" aria-labelledby="creditLogTitle">
                        <div class="profile-card__head credit-log-card__head">
                            <div>
                                <p class="profile-eyebrow">积分明细</p>
                                <h2 id="creditLogTitle">信用分流水</h2>
                                <p class="profile-card__desc">按时间倒序展示每一笔信用分变动，仅当前账号可见。</p>
                            </div>
                            <span class="records-total" id="creditLogTotal" aria-live="polite">共 0 条</span>
                        </div>

                        <div class="credit-log-list" id="creditLogList" aria-live="polite" aria-busy="true">
                            <div class="record-state">正在加载流水…</div>
                        </div>

                        <nav class="record-pager" aria-label="信用分流水分页">
                            <button type="button" class="btn-app btn-app--ghost btn-app--sm" id="creditLogPrev" disabled>上一页</button>
                            <span class="record-pager__info" id="creditLogPageInfo">第 0 / 0 页</span>
                            <button type="button" class="btn-app btn-app--ghost btn-app--sm" id="creditLogNext" disabled>下一页</button>
                        </nav>
                    </section>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</section>

<%@ include file="common/footer.jsp" %>
