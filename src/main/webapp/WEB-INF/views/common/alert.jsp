<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:if test="${not empty alertMessage}">
    <c:set var="alertType" value="${empty alertType ? 'info' : alertType}"/>
    <div class="app-alert app-alert--${alertType}" role="status">
        <span class="app-alert__icon" aria-hidden="true">
            <c:choose>
                <c:when test="${alertType == 'success'}">
                    <svg width="17" height="17" viewBox="0 0 18 18" fill="none">
                        <path d="m4 9.2 3.1 3.1L14 5.5" stroke="currentColor" stroke-width="1.9"
                              stroke-linecap="round" stroke-linejoin="round"/>
                    </svg>
                </c:when>
                <c:when test="${alertType == 'warning' or alertType == 'danger'}">
                    <svg width="17" height="17" viewBox="0 0 18 18" fill="none">
                        <path d="M9 2.8 16 15H2L9 2.8Z" stroke="currentColor" stroke-width="1.6"
                              stroke-linejoin="round"/>
                        <path d="M9 7v3.4" stroke="currentColor" stroke-width="1.7"
                              stroke-linecap="round"/>
                        <circle cx="9" cy="12.7" r=".9" fill="currentColor"/>
                    </svg>
                </c:when>
                <c:otherwise>
                    <svg width="17" height="17" viewBox="0 0 18 18" fill="none">
                        <circle cx="9" cy="9" r="6.8" stroke="currentColor" stroke-width="1.6"/>
                        <path d="M9 8v4" stroke="currentColor" stroke-width="1.7"
                              stroke-linecap="round"/>
                        <circle cx="9" cy="5.7" r=".9" fill="currentColor"/>
                    </svg>
                </c:otherwise>
            </c:choose>
        </span>
        <div class="app-alert__body">
            <c:if test="${not empty alertTitle}">
                <strong class="app-alert__title">${alertTitle}</strong>
            </c:if>
            <span class="app-alert__message">${alertMessage}</span>
            <c:if test="${not empty alertActionText}">
                <a class="app-alert__link" href="${empty alertActionUrl ? '#' : alertActionUrl}"
                   data-nav="alert-action">${alertActionText}</a>
            </c:if>
        </div>
        <c:if test="${alertDismissible}">
            <button type="button" class="app-alert__close" data-dismiss-alert aria-label="关闭提示">
                <svg width="14" height="14" viewBox="0 0 16 16" fill="none" aria-hidden="true">
                    <path d="m4 4 8 8M12 4l-8 8" stroke="currentColor" stroke-width="1.6"
                          stroke-linecap="round"/>
                </svg>
            </button>
        </c:if>
    </div>
</c:if>