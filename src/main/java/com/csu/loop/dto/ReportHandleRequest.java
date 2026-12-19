package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 管理员举报处置请求。
 */
public class ReportHandleRequest {

    @NotNull(message = "处置结论不能为空")
    @JsonAlias({"approved"})
    private Boolean accepted;

    @NotBlank(message = "处置理由不能为空")
    @Size(max = 255, message = "处置理由不能超过255字")
    @JsonAlias({"remark"})
    private String reason;

    public Boolean getAccepted() {
        return accepted;
    }

    public void setAccepted(Boolean accepted) {
        this.accepted = accepted;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
