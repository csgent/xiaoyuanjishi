<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="登录"/>
<c:set var="activeNav" value=""/>
<c:set var="pageStyle" value="pages.css"/>
<c:set var="pageScript" value="login.js"/>
<c:set var="bodyClass" value="page-auth"/>
<%@ include file="common/header.jsp" %>

<div class="container-app page-main">
    <div class="auth-wrap">
        <section class="panel auth-card" aria-labelledby="loginTitle">
            <h1 id="loginTitle">欢迎回到 CampusLoop</h1>
            <p class="muted">登录后可以发布闲置、发起交换或寄售，并接收面交提醒与站内通知。</p>

            <c:choose>
                <c:when test="${not empty currentUser}">
                    <div class="form-alert form-alert--ok" role="status">
                        你已登录为 <strong>${currentUser.nickname}</strong>，可以继续逛逛。
                    </div>
                    <div class="form-actions">
                        <a class="btn-app btn-app--primary" href="${ctx}/">返回首页</a>
                        <a class="btn-app btn-app--ghost" href="${ctx}/items">逛逛集市</a>
                    </div>
                </c:when>
                <c:otherwise>
                    <form id="loginForm" novalidate data-next="${fn:escapeXml(next)}">
                        <div class="form-alert hidden" id="loginError" role="alert"></div>
                        <div class="field">
                            <label for="account">账号</label>
                            <input class="control" id="account" name="account" type="text"
                                   autocomplete="username" maxlength="30" required
                                   placeholder="请输入学号或账号">
                        </div>
                        <div class="field">
                            <label for="password">密码</label>
                            <input class="control" id="password" name="password" type="password"
                                   autocomplete="current-password" maxlength="64" required
                                   placeholder="请输入密码">
                        </div>
                        <div class="form-actions">
                            <button type="submit" class="btn-app btn-app--primary" id="loginSubmit">登录</button>
                        </div>
                    </form>
                    <p class="auth-hint">
                        还没有账号？平台目前使用管理员统一开通的校内账号，请联系所在学院或社团负责人。
                    </p>
                </c:otherwise>
            </c:choose>
        </section>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
