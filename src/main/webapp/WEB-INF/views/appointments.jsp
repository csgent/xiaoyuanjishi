<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="面交预约"/>
<c:set var="activeNav" value="appointments"/>
<c:set var="pageStyle" value="pages.css"/>
<c:set var="pageScript" value="appointments.js"/>
<c:set var="bodyClass" value="page-appointments"/>
<%@ include file="common/header.jsp" %>

<div class="container-app page-main" id="appointmentsPage">
    <div class="page-head">
        <div>
            <h1>面交预约</h1>
            <p>按约定时间到校内的公共场所完成面交。到场后请对方出示核销码，在这里完成核销。</p>
        </div>
        <div class="page-head__actions">
            <a class="btn-app btn-app--ghost btn-app--sm" href="${ctx}/orders">查看我的流转单</a>
        </div>
    </div>

    <div class="panel">
        <div class="panel__head">
            <h2 class="panel__title">当面核销</h2>
            <span class="panel__hint">仅待面交且未过期的预约可以核销，核销码只能使用一次。</span>
        </div>
        <form id="verifyForm" class="toolbar-row" style="margin-bottom:0" novalidate>
            <div class="field" style="margin:0;min-width:240px">
                <label class="field__label" for="verifyCode">核销码<span class="req">*</span></label>
                <input type="text" class="control" id="verifyCode" name="verifyCode" maxlength="32"
                       autocomplete="off" placeholder="输入对方提供的核销码">
            </div>
            <button type="submit" class="btn-app btn-app--primary" id="verifyBtn" style="align-self:flex-end">确认核销</button>
            <span class="field__hint" style="align-self:flex-end">请线下确认物品无误后再核销，核销后流转单将直接完成。</span>
        </form>
        <div id="verifyError" class="form-alert hidden" role="alert" style="margin-top:12px"></div>
    </div>

    <div class="panel">
        <div class="toolbar-row">
            <div class="filter-pills" id="appointmentFilters" role="group" aria-label="按状态筛选">
                <button type="button" class="filter-pill is-active" data-status="">全部</button>
                <button type="button" class="filter-pill" data-status="0">待核销</button>
                <button type="button" class="filter-pill" data-status="1">已核销</button>
                <button type="button" class="filter-pill" data-status="2">已取消</button>
            </div>
            <span class="search-summary" id="appointmentsSummary" style="margin-left:auto"></span>
        </div>

        <div id="appointmentsError" class="form-alert hidden" role="alert"></div>

        <div id="appointmentsLoading" class="state-box">
            <span class="spinner" aria-hidden="true"></span>
            正在加载面交预约…
        </div>

        <div id="appointmentsList" class="list-stack" hidden></div>

        <div id="appointmentsEmpty" class="state-box" hidden>
            <strong id="appointmentsEmptyTitle">还没有面交预约</strong>
            <p id="appointmentsEmptyText">流转单被对方确认后，可以在流转单里预约面交时间与地点。</p>
            <a class="btn-app btn-app--primary btn-app--sm" href="${ctx}/orders">去我的流转单</a>
        </div>

        <div id="appointmentsPager" class="toolbar-row" style="justify-content:center;margin:18px 0 0" hidden></div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
