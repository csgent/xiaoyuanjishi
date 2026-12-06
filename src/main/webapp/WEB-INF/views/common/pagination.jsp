<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:if test="${not empty page and page.totalPages > 0}">
    <c:set var="totalPages" value="${page.totalPages}"/>
    <c:set var="startPage" value="${page.pageNum - 2}"/>
    <c:if test="${startPage < 1}"><c:set var="startPage" value="1"/></c:if>
    <c:set var="endPage" value="${startPage + 4}"/>
    <c:if test="${endPage > totalPages}"><c:set var="endPage" value="${totalPages}"/></c:if>
    <c:if test="${endPage - startPage < 4}"><c:set var="startPage" value="${endPage - 4}"/></c:if>
    <c:if test="${startPage < 1}"><c:set var="startPage" value="1"/></c:if>

    <nav class="pager" data-pager aria-label="列表分页">
        <c:choose>
            <c:when test="${page.hasPrevious}">
                <a class="pager__btn" href="?pageNum=${page.pageNum - 1}"
                   data-page="${page.pageNum - 1}" rel="prev">
                    <svg width="15" height="15" viewBox="0 0 16 16" fill="none" aria-hidden="true">
                        <path d="m9.5 3.5-4 4.5 4 4.5" stroke="currentColor" stroke-width="1.6"
                              stroke-linecap="round" stroke-linejoin="round"/>
                    </svg>
                    上一页
                </a>
            </c:when>
            <c:otherwise>
                <span class="pager__btn is-disabled" aria-disabled="true">上一页</span>
            </c:otherwise>
        </c:choose>

        <div class="pager__pages">
            <c:if test="${startPage > 1}">
                <a class="pager__page" href="?pageNum=1" data-page="1">1</a>
                <c:if test="${startPage > 2}"><span class="pager__ellipsis">…</span></c:if>
            </c:if>

            <c:forEach var="p" begin="${startPage}" end="${endPage}">
                <c:choose>
                    <c:when test="${p == page.pageNum}">
                        <span class="pager__page is-active" aria-current="page">${p}</span>
                    </c:when>
                    <c:otherwise>
                        <a class="pager__page" href="?pageNum=${p}" data-page="${p}">${p}</a>
                    </c:otherwise>
                </c:choose>
            </c:forEach>

            <c:if test="${endPage < totalPages}">
                <c:if test="${endPage < totalPages - 1}"><span class="pager__ellipsis">…</span></c:if>
                <a class="pager__page" href="?pageNum=${totalPages}" data-page="${totalPages}">${totalPages}</a>
            </c:if>
        </div>

        <c:choose>
            <c:when test="${page.hasNext}">
                <a class="pager__btn" href="?pageNum=${page.pageNum + 1}"
                   data-page="${page.pageNum + 1}" rel="next">
                    下一页
                    <svg width="15" height="15" viewBox="0 0 16 16" fill="none" aria-hidden="true">
                        <path d="m6.5 3.5 4 4.5-4 4.5" stroke="currentColor" stroke-width="1.6"
                              stroke-linecap="round" stroke-linejoin="round"/>
                    </svg>
                </a>
            </c:when>
            <c:otherwise>
                <span class="pager__btn is-disabled" aria-disabled="true">下一页</span>
            </c:otherwise>
        </c:choose>

        <span class="pager__meta">共 ${page.total} 件</span>
    </nav>
</c:if>