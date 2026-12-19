<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="editing" value="${not empty itemId}"/>
<c:set var="pageTitle" value="${editing ? '编辑物品' : '发布闲置'}"/>
<c:set var="activeNav" value="my-items"/>
<c:set var="pageStyle" value="pages.css"/>
<c:set var="pageScript" value="item-form.js"/>
<c:set var="bodyClass" value="page-item-form"/>
<%@ include file="common/header.jsp" %>

<div class="container-app page-main">
    <div class="page-head">
        <div>
            <h1 id="itemFormTitle">${editing ? '编辑闲置物品' : '发布闲置物品'}</h1>
            <p>${editing ? '修改后的物品信息将立即生效；已锁定的物品需等待流转结束后才能编辑。' : '填写物品信息并提交，管理员审核通过后会在集市中展示。'}</p>
        </div>
        <div class="page-head__actions">
            <a class="btn-app btn-app--ghost" href="${ctx}/my-items">我的闲置</a>
        </div>
    </div>

    <div class="form-layout">
        <form id="itemForm" class="panel" novalidate
              data-item-id="${empty itemId ? '' : itemId}">
            <div class="form-alert hidden" id="itemFormError" role="alert"></div>

            <div class="form-grid">
                <div class="field field--full">
                    <label for="title">标题 <span class="req">*</span></label>
                    <input class="control" id="title" name="title" type="text" maxlength="60" required
                           placeholder="例如：九成新高数教材（含习题册）">
                    <span class="field__hint">4–60 个字，写清楚物品名称和关键特征。</span>
                </div>

                <div class="field">
                    <label for="categoryId">分类 <span class="req">*</span></label>
                    <select class="control" id="categoryId" name="categoryId" required>
                        <option value="">正在加载分类…</option>
                    </select>
                </div>

                <div class="field">
                    <label for="conditionLevel">成色 <span class="req">*</span></label>
                    <select class="control" id="conditionLevel" name="conditionLevel" required>
                        <option value="">请选择成色</option>
                    </select>
                </div>

                <div class="field field--full">
                    <span class="field__label">流转方式 <span class="req">*</span></span>
                    <div class="mode-choice" role="radiogroup" aria-label="流转方式">
                        <label class="mode-option">
                            <input type="radio" name="tradeMode" value="exchange" checked>
                            <span><strong>交换</strong><small>用我的闲置换对方的物品</small></span>
                        </label>
                        <label class="mode-option">
                            <input type="radio" name="tradeMode" value="consign">
                            <span><strong>寄售</strong><small>标价出售，由同校同学下单</small></span>
                        </label>
                        <label class="mode-option">
                            <input type="radio" name="tradeMode" value="charity">
                            <span><strong>公益</strong><small>免费捐给有需要的同学</small></span>
                        </label>
                    </div>
                </div>

                <div class="field" id="expectRow">
                    <label for="expectItem">期望换取的物品 <span class="req" id="expectReq">*</span></label>
                    <input class="control" id="expectItem" name="expectItem" type="text" maxlength="100"
                           placeholder="例如：英语四级真题集">
                    <span class="field__hint">交换模式必填；其他模式可不填。</span>
                </div>

                <div class="field" id="priceRow" hidden>
                    <label for="price">价格（元） <span class="req">*</span></label>
                    <input class="control" id="price" name="price" type="number" min="0.01" step="0.01"
                           placeholder="例如：25.00">
                    <span class="field__hint" id="priceHint">最多两位小数；交换模式无需填写。</span>
                </div>

                <div class="field">
                    <label for="campus">校区 <span class="req">*</span></label>
                    <select class="control" id="campus" name="campus" required>
                        <option value="">请选择校区</option>
                    </select>
                </div>

                <div class="field">
                    <label for="tradePlace">建议面交地点</label>
                    <input class="control" id="tradePlace" name="tradePlace" type="text" maxlength="50"
                           placeholder="例如：南校区图书馆门口">
                </div>

                <div class="field field--full">
                    <label for="description">物品描述</label>
                    <textarea class="control" id="description" name="description" rows="5" maxlength="1000"
                              placeholder="描述使用情况、瑕疵、附件、购买时间等，帮助对方快速判断。"></textarea>
                    <span class="field__hint">最多 1000 个字。</span>
                </div>

                <div class="field field--full">
                    <span class="field__label">物品图片（最多 6 张）</span>
                    <div class="image-url-row">
                        <input class="control" id="imageUrlInput" type="url"
                               placeholder="粘贴图片地址，例如 https://… 或上传图片">
                        <button type="button" class="btn-app btn-app--ghost btn-app--sm" id="addImageBtn">添加图片地址</button>
                        <label class="btn-app btn-app--primary btn-app--sm upload-btn" for="imageFiles">
                            上传图片
                            <input type="file" id="imageFiles" accept="image/jpeg,image/png,image/webp" multiple hidden>
                        </label>
                    </div>
                    <span class="field__hint">支持 JPG、PNG、WebP，单张不超过 5MB；第一张图片作为封面。</span>
                    <div class="image-preview-grid" id="imageList"></div>
                    <p class="muted hidden" id="imageEmpty">还没有添加图片。</p>
                </div>
            </div>

            <div class="form-actions">
                <button type="submit" class="btn-app btn-app--primary" id="submitItemBtn">
                    ${editing ? '保存修改' : '提交审核'}
                </button>
                <a class="btn-app btn-app--ghost" href="${ctx}/my-items">取消</a>
            </div>
        </form>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
