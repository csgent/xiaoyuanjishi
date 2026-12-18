package com.csu.loop.dto;

import jakarta.validation.constraints.Size;

/**
 * API-18 发起技能互换邀约请求体。
 *
 * <p>message 为可选附言，最长 200 字，不允许包含敏感词。</p>
 */
public class SkillInviteRequest {

    @Size(max = 200, message = "附言不能超过200字")
    private String message;

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
