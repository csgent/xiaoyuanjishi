<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#0F8A6A">
    <title>${empty pageTitle ? 'CampusLoop' : pageTitle} · CampusLoop</title>
    <link rel="stylesheet" href="${ctx}/static/vendor/bootstrap.min.css">
    <link rel="stylesheet" href="${ctx}/static/css/app.css">
    <c:if test="${not empty pageStyle}">
        <link rel="stylesheet" href="${ctx}/static/css/${pageStyle}">
    </c:if>
</head>
<body class="${empty bodyClass ? '' : bodyClass}" data-context-path="${ctx}"
      data-user-id="${empty currentUser ? '' : currentUser.id}"
      data-user-role="${empty currentUser ? '' : currentUser.role}">
<a class="skip-link" href="#main">跳到主要内容</a>

<header class="site-header">
    <div class="container-app header-inner">
        <a class="brand" href="${ctx}/" aria-label="CampusLoop 首页">
            <span class="brand__mark" aria-hidden="true">
                <svg width="34" height="34" viewBox="0 0 40 40" fill="none">
                    <rect width="40" height="40" rx="12" fill="#0F8A6A"/>
                    <path d="M13 22.5c0-5.2 4.2-9.5 9.4-9.5 2.3 0 4.4.8 6 2.2"
                          stroke="#D9F3E9" stroke-width="3" stroke-linecap="round"/>
                    <path d="M27 17.5c0 5.2-4.2 9.5-9.4 9.5-2.3 0-4.4-.8-6-2.2"
                          stroke="#FFE7A8" stroke-width="3" stroke-linecap="round"/>
                    <circle cx="29.5" cy="11.5" r="2.5" fill="#FFE7A8"/>
                </svg>
            </span>
            <span class="brand__text">Campus<span>Loop</span></span>
        </a>

        <nav class="main-nav" aria-label="主导航">
            <a class="main-nav__link ${activeNav == 'home' ? 'is-active' : ''}"
               href="${ctx}/" data-nav="home">首页</a>
            <a class="main-nav__link ${activeNav == 'market' ? 'is-active' : ''}"
               href="${ctx}/items" data-nav="market">闲置集市</a>
            <a class="main-nav__link ${activeNav == 'my-items' ? 'is-active' : ''}"
               href="${ctx}/my-items" data-nav="my-items">我的闲置</a>
            <a class="main-nav__link ${activeNav == 'orders' ? 'is-active' : ''}"
               href="${ctx}/orders" data-nav="orders">流转单</a>
            <a class="main-nav__link ${activeNav == 'appointments' ? 'is-active' : ''}"
               href="${ctx}/appointments" data-nav="appointments">面交预约</a>
            <a class="main-nav__link ${activeNav == 'messages' ? 'is-active' : ''}"
               href="${ctx}/messages" data-nav="messages">消息</a>
        </nav>

        <div class="header-actions">
            <c:choose>
                <c:when test="${not empty currentUser}">
                    <a class="btn-app btn-app--primary btn-app--sm header-publish" href="${ctx}/items/new">发布闲置</a>
                    <a class="credit-chip" href="${ctx}/credit" data-nav="credit"
                       title="信用分 ${currentUser.creditScore}，点击查看规则">
                        <span class="credit-chip__icon" aria-hidden="true">
                            <svg width="15" height="15" viewBox="0 0 20 20" fill="none">
                                <path d="M10 2.5 12.2 7l5 .7-3.6 3.5.9 5-4.5-2.4-4.5 2.4.9-5L2.8 7.7l5-.7L10 2.5Z"
                                      stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"/>
                            </svg>
                        </span>
                        <span>信用分</span>
                        <strong>${currentUser.creditScore}</strong>
                    </a>

                    <button type="button" class="icon-btn" data-action="messages"
                            aria-label="消息通知，${currentUser.unreadCount} 条未读">
                        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                            <path d="M18 8a6 6 0 1 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9Z"
                                  stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"/>
                            <path d="M9.5 21h5" stroke="currentColor" stroke-width="1.7"
                                  stroke-linecap="round"/>
                        </svg>
                        <c:if test="${currentUser.unreadCount > 0}">
                            <span class="icon-btn__dot">${currentUser.unreadCount}</span>
                        </c:if>
                    </button>

                    <div class="dropdown">
                        <button class="avatar-btn" type="button" data-bs-toggle="dropdown"
                                aria-expanded="false" aria-label="打开个人菜单">
                            <span class="avatar avatar--header">${currentUser.avatarText}</span>
                            <span class="avatar-btn__name">${currentUser.nickname}</span>
                            <svg class="avatar-btn__chevron" width="12" height="12" viewBox="0 0 12 12"
                                 fill="none" aria-hidden="true">
                                <path d="m3 4.5 3 3 3-3" stroke="currentColor" stroke-width="1.5"
                                      stroke-linecap="round" stroke-linejoin="round"/>
                            </svg>
                        </button>
                        <ul class="dropdown-menu dropdown-menu-end profile-menu">
                            <li class="profile-menu__head">
                                <span class="avatar">${currentUser.avatarText}</span>
                                <span>
                                    <strong>${currentUser.nickname}</strong>
                                    <small>${currentUser.roleLabel}</small>
                                </span>
                            </li>
                            <li><hr class="dropdown-divider"></li>
                            <li><a class="dropdown-item" href="${ctx}/profile" data-nav="profile">个人主页</a></li>
                            <li><a class="dropdown-item" href="${ctx}/my-items" data-nav="my-items">我的闲置</a></li>
                            <li><a class="dropdown-item" href="${ctx}/orders" data-nav="orders">我的流转单</a></li>
                            <li><a class="dropdown-item" href="${ctx}/appointments" data-nav="appointments">我的面交预约</a></li>
                            <li><a class="dropdown-item" href="${ctx}/messages" data-nav="messages">消息通知</a></li>
                            <li><a class="dropdown-item" href="${ctx}/credit" data-nav="credit">信用与积分</a></li>
                            <li><hr class="dropdown-divider"></li>
                            <li>
                                <button type="button" class="dropdown-item dropdown-item--danger"
                                        data-action="logout">退出登录</button>
                            </li>
                        </ul>
                    </div>
                </c:when>
                <c:otherwise>
                    <a class="btn-app btn-app--ghost" href="${ctx}/login">登录</a>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</header>

<main id="main">
