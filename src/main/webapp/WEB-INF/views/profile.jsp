<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="个人中心"/>
<c:set var="activeNav" value="profile"/>
<c:set var="bodyClass" value="page-profile"/>
<c:set var="pageStyle" value="profile.css"/>
<c:set var="pageScript" value="profile.js"/>
<%@ include file="common/header.jsp" %>

<section class="profile-page">
    <div class="container-app">
        <c:choose>
            <c:when test="${guest}">
                <div class="profile-guest">
                    <div class="profile-guest__icon" aria-hidden="true">
                        <svg width="34" height="34" viewBox="0 0 24 24" fill="none">
                            <circle cx="12" cy="8" r="3.6" stroke="currentColor" stroke-width="1.8"/>
                            <path d="M4.8 20c.7-3.5 3.6-5.6 7.2-5.6s6.5 2.1 7.2 5.6"
                                  stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
                        </svg>
                    </div>
                    <p class="profile-eyebrow">个人中心</p>
                    <h1>登录后管理你的校园身份</h1>
                    <p>登录后即可查看信用分与等级、维护联系方式与校区，并集中翻看你的闲置、流转单、捐赠与技能记录。</p>
                    <div class="profile-guest__actions">
                        <a class="btn-app btn-app--primary" href="${ctx}/login">去登录</a>
                        <a class="btn-app btn-app--ghost" href="${ctx}/">返回首页</a>
                    </div>
                </div>
            </c:when>
            <c:otherwise>
                <div class="profile-shell" id="profileApp">
                    <header class="profile-hero">
                        <div class="profile-identity">
                            <div class="profile-avatar" id="profileAvatar" aria-hidden="true">我</div>
                            <div class="profile-identity__copy">
                                <p class="profile-eyebrow">个人中心</p>
                                <h1 id="profileNickname"><c:out value="${profile.nickname}" default="未设置昵称"/></h1>
                                <p class="profile-meta">
                                    <span id="profileAccount"><c:out value="${profile.account}"/></span>
                                    <span aria-hidden="true">·</span>
                                    <span id="profileCollege"><c:out value="${profile.college}" default="未填写学院"/></span>
                                    <span aria-hidden="true">·</span>
                                    <span id="profileRoleLabel"><c:out value="${profile.roleLabel}"/></span>
                                </p>
                            </div>
                        </div>
                        <div class="profile-hero__credit">
                            <div class="profile-credit">
                                <span class="profile-credit__label">信用分</span>
                                <strong id="profileCreditScore"><c:out value="${profile.creditScore}"/></strong>
                            </div>
                            <div class="profile-credit__meta">
                                <span class="profile-level" id="profileLevel"><c:out value="${profile.level}"/></span>
                                <a class="profile-credit__link" href="${ctx}/credit">信用档案 <span aria-hidden="true">→</span></a>
                            </div>
                        </div>
                    </header>

                    <div class="profile-main">
                        <section class="profile-card profile-card--identity" aria-labelledby="identityTitle">
                            <div class="profile-card__head">
                                <p class="profile-eyebrow">校园身份</p>
                                <h2 id="identityTitle">学生认证</h2>
                                <p class="profile-card__desc">学号与认证状态由认证审核结果决定，仅支持查看。</p>
                            </div>

                            <div class="identity-status">
                                <span class="profile-badge ${profile.authStatus == 1 ? 'is-approved' : (profile.authStatus == 2 ? 'is-rejected' : 'is-pending')}" id="authBadge">
                                    <c:out value="${profile.authStatusText}" default="未认证"/>
                                </span>
                                <span class="identity-status__no">学号
                                    <strong id="profileStudentNo"><c:out value="${profile.studentNo}" default="未填写"/></strong>
                                </span>
                            </div>

                            <p class="identity-note" id="authVerifiedNote" ${profile.authStatus == 1 ? '' : 'hidden'}>
                                已完成学生认证，校园身份标识已点亮。
                            </p>

                            <div class="auth-guide" id="authGuide" ${profile.authStatus == 1 ? 'hidden' : ''}>
                                <div class="auth-guide__top">
                                    <div>
                                        <h3 id="authGuideTitle">完成学生认证</h3>
                                        <p id="authGuideText">完成认证后将点亮校园身份标识，并解锁更多流转权益。</p>
                                    </div>
                                    <button type="button" class="btn-app btn-app--primary btn-app--sm auth-guide__btn"
                                            id="authGuideBtn" aria-expanded="false" aria-controls="authGuideDetail">去认证</button>
                                </div>
                                <div class="auth-guide__detail" id="authGuideDetail" hidden>
                                    <ol class="auth-steps">
                                        <li>
                                            <strong>准备材料</strong>
                                            <span>本人学生证或校园卡，确认姓名、学号清晰可辨。</span>
                                        </li>
                                        <li>
                                            <strong>提交认证</strong>
                                            <span>核对本页学号与学院信息，并按学院通知的方式提交认证材料。</span>
                                        </li>
                                        <li>
                                            <strong>等待审核</strong>
                                            <span>审核通过后认证状态会更新为「已认证」，本页信息会自动同步。</span>
                                        </li>
                                    </ol>
                                    <p class="auth-guide__tip">学号或认证状态有误？请联系学院教务老师或平台运营人员更正。</p>
                                </div>
                            </div>
                        </section>

                        <section class="profile-card profile-card--edit" aria-labelledby="editTitle">
                            <div class="profile-card__head">
                                <p class="profile-eyebrow">资料维护</p>
                                <h2 id="editTitle">编辑个人资料</h2>
                                <p class="profile-card__desc">可修改昵称、头像、校区与联系方式；学号和认证状态不可修改。</p>
                            </div>

                            <form id="profileForm" class="profile-form" novalidate>
                                <div class="form-row">
                                    <div class="form-field">
                                        <label for="editNickname">昵称 <span class="form-required" aria-hidden="true">*</span></label>
                                        <input id="editNickname" name="nickname" type="text" maxlength="50" required
                                               autocomplete="nickname" value="${fn:escapeXml(profile.nickname)}"
                                               aria-describedby="editNicknameError">
                                        <p class="form-error" id="editNicknameError" role="alert"></p>
                                    </div>
                                    <div class="form-field">
                                        <label for="editCampus">校区 <span class="form-required" aria-hidden="true">*</span></label>
                                        <input id="editCampus" name="campus" type="text" maxlength="30" required
                                               autocomplete="address-level2" placeholder="如：南校区"
                                               value="${fn:escapeXml(profile.campus)}" aria-describedby="editCampusError">
                                        <p class="form-error" id="editCampusError" role="alert"></p>
                                    </div>
                                </div>

                                <div class="form-row">
                                    <div class="form-field">
                                        <label for="editAvatar">头像地址</label>
                                        <input id="editAvatar" name="avatar" type="url" maxlength="255"
                                               placeholder="https://… 或 /static/img/avatar.svg"
                                               value="${fn:escapeXml(profile.avatar)}"
                                               aria-describedby="editAvatarHint editAvatarError">
                                        <p class="form-hint" id="editAvatarHint">支持 http(s) 链接或以 / 开头的站内路径；留空则使用昵称首字作为头像。</p>
                                        <p class="form-error" id="editAvatarError" role="alert"></p>
                                    </div>
                                    <div class="form-field">
                                        <label for="editPhone">联系方式</label>
                                        <input id="editPhone" name="phone" type="tel" maxlength="20" autocomplete="tel"
                                               placeholder="手机号或其它联系方式" value="${fn:escapeXml(profile.phone)}"
                                               aria-describedby="editPhoneError">
                                        <p class="form-error" id="editPhoneError" role="alert"></p>
                                    </div>
                                </div>

                                <div class="form-row form-row--readonly">
                                    <div class="form-field">
                                        <label for="readonlyStudentNo">学号</label>
                                        <input id="readonlyStudentNo" type="text" readonly tabindex="-1"
                                               aria-readonly="true" class="is-readonly"
                                               value="${fn:escapeXml(profile.studentNo)}">
                                    </div>
                                    <div class="form-field">
                                        <label for="readonlyAuthStatus">认证状态</label>
                                        <input id="readonlyAuthStatus" type="text" readonly tabindex="-1"
                                               aria-readonly="true" class="is-readonly"
                                               value="${fn:escapeXml(profile.authStatusText)}">
                                    </div>
                                </div>
                                <p class="form-hint form-hint--readonly">学号与认证状态为只读字段，如需更正请联系学院教务老师或平台运营人员。</p>

                                <div class="form-actions">
                                    <span class="form-status" id="profileSaveStatus" role="status" aria-live="polite"></span>
                                    <button type="button" class="btn-app btn-app--ghost" id="profileResetBtn">重置</button>
                                    <button type="submit" class="btn-app btn-app--primary" id="profileSaveBtn">保存修改</button>
                                </div>
                            </form>
                        </section>
                    </div>

                    <section class="profile-card profile-records" aria-labelledby="recordsTitle">
                        <div class="profile-card__head profile-records__head">
                            <div>
                                <p class="profile-eyebrow">我的记录</p>
                                <h2 id="recordsTitle">四类业务记录</h2>
                                <p class="profile-card__desc">只展示当前登录账号名下的记录，切换分类即可分页查看。</p>
                            </div>
                            <span class="records-total" id="recordTotal" aria-live="polite">共 0 条</span>
                        </div>

                        <div class="record-tabs" role="tablist" aria-label="记录类型">
                            <button type="button" class="record-tab is-active" role="tab" id="recordTab-item"
                                    aria-selected="true" aria-controls="recordPanel" data-record-type="item">
                                <span class="record-tab__icon" aria-hidden="true">物</span><span>闲置物品</span>
                            </button>
                            <button type="button" class="record-tab" role="tab" id="recordTab-order"
                                    aria-selected="false" aria-controls="recordPanel" data-record-type="order" tabindex="-1">
                                <span class="record-tab__icon" aria-hidden="true">单</span><span>流转单</span>
                            </button>
                            <button type="button" class="record-tab" role="tab" id="recordTab-donation"
                                    aria-selected="false" aria-controls="recordPanel" data-record-type="donation" tabindex="-1">
                                <span class="record-tab__icon" aria-hidden="true">捐</span><span>公益捐赠</span>
                            </button>
                            <button type="button" class="record-tab" role="tab" id="recordTab-skill"
                                    aria-selected="false" aria-controls="recordPanel" data-record-type="skill" tabindex="-1">
                                <span class="record-tab__icon" aria-hidden="true">技</span><span>技能</span>
                            </button>
                        </div>

                        <div id="recordPanel" role="tabpanel" aria-labelledby="recordTab-item">
                            <div class="record-list" id="recordList" role="list" aria-live="polite" aria-busy="true">
                                <div class="record-state">正在加载记录…</div>
                            </div>
                            <nav class="record-pager" aria-label="记录分页">
                                <button type="button" class="btn-app btn-app--ghost btn-app--sm" id="recordPrev" disabled>上一页</button>
                                <span class="record-pager__info" id="recordPageInfo">第 0 / 0 页</span>
                                <button type="button" class="btn-app btn-app--ghost btn-app--sm" id="recordNext" disabled>下一页</button>
                            </nav>
                        </div>
                    </section>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</section>

<%@ include file="common/footer.jsp" %>
