<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
</main>

<footer class="site-footer">
    <div class="container-app">
        <div class="footer-grid">
            <div class="footer-brand">
                <a class="brand brand--footer" href="${ctx}/">
                    <span class="brand__mark" aria-hidden="true">
                        <svg width="32" height="32" viewBox="0 0 40 40" fill="none">
                            <rect width="40" height="40" rx="12" fill="#16A37D"/>
                            <path d="M13 22.5c0-5.2 4.2-9.5 9.4-9.5 2.3 0 4.4.8 6 2.2"
                                  stroke="#D9F3E9" stroke-width="3" stroke-linecap="round"/>
                            <path d="M27 17.5c0 5.2-4.2 9.5-9.4 9.5-2.3 0-4.4-.8-6-2.2"
                                  stroke="#FFE7A8" stroke-width="3" stroke-linecap="round"/>
                        </svg>
                    </span>
                    <span class="brand__text">Campus<span>Loop</span></span>
                </a>
                <p>让每一件闲置，都在校园里找到下一位主人。</p>
                <div class="footer-badges">
                    <span>实名认证</span>
                    <span>面交优先</span>
                    <span>低碳循环</span>
                </div>
            </div>
            <div class="footer-col">
                <h2>逛一逛</h2>
                <a href="${ctx}/items" data-nav="market">闲置集市</a>
                <a href="${ctx}/items/new" data-nav="publish">发布闲置</a>
                <a href="${ctx}/my-items" data-nav="my-items">我的闲置</a>
                <a href="${ctx}/orders" data-nav="orders">我的流转单</a>
                <a href="${ctx}/appointments" data-nav="appointments">面交预约</a>
            </div>
            <div class="footer-col">
                <h2>关于平台</h2>
                <a href="${ctx}/profile" data-nav="profile">个人主页</a>
                <a href="${ctx}/credit" data-nav="credit">信用与积分</a>
                <a href="${ctx}/messages" data-nav="messages">消息通知</a>
                <a href="${ctx}/login" data-nav="login">登录</a>
            </div>
            <div class="footer-col">
                <h2>联系与帮助</h2>
                <a href="mailto:hello@campusloop.cn">hello@campusloop.cn</a>
                <span class="footer-note">工作日 9:00–18:00</span>
                <span class="footer-note">面交请选择校内公共场所</span>
            </div>
        </div>
        <div class="footer-bottom">
            <span>© 2026 CampusLoop · 校园闲置互助流转平台</span>
            <span>长沙 · 让资源流动起来</span>
        </div>
    </div>
</footer>

<div class="toast-stack" id="toastStack" aria-live="polite" aria-atomic="false"></div>

<div class="modal fade" id="confirmModal" tabindex="-1" aria-labelledby="confirmTitle"
     aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content app-modal">
            <div class="app-modal__icon" id="confirmIcon" aria-hidden="true">!</div>
            <h2 class="app-modal__title" id="confirmTitle">确认操作</h2>
            <p class="app-modal__text" id="confirmText"></p>
            <div class="app-modal__actions">
                <button type="button" class="btn-app btn-app--ghost" data-bs-dismiss="modal">取消</button>
                <button type="button" class="btn-app btn-app--danger" id="confirmOk">确认</button>
            </div>
        </div>
    </div>
</div>

<script src="${ctx}/static/vendor/jquery.min.js"></script>
<script src="${ctx}/static/vendor/bootstrap.bundle.min.js"></script>
<script src="${ctx}/static/js/app.js"></script>
<c:if test="${not empty pageScript}">
    <script src="${ctx}/static/js/${pageScript}"></script>
</c:if>
</body>
</html>
