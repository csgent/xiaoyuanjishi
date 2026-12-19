package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Size;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 修改个人资料的请求体（API-44）。
 *
 * <p>只允许修改昵称、头像、校区与联系方式。为空表示不修改；学号与认证状态
 * 一经传入即由 Service 显式拒绝，其他未授权字段同样拒绝。</p>
 */
public class UpdateProfileRequest {

    @Size(max = 50, message = "昵称不能超过 50 个字")
    private String nickname;

    @Size(max = 255, message = "头像地址不能超过 255 个字符")
    private String avatar;

    @Size(max = 30, message = "校区不能超过 30 个字")
    private String campus;

    @Size(max = 20, message = "联系方式不能超过 20 个字符")
    private String phone;

    private String studentNo;

    private Integer authStatus;

    private final Map<String, Object> extraFields = new LinkedHashMap<>();

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getCampus() {
        return campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getStudentNo() {
        return studentNo;
    }

    public void setStudentNo(String studentNo) {
        this.studentNo = studentNo;
    }

    public Integer getAuthStatus() {
        return authStatus;
    }

    public void setAuthStatus(Integer authStatus) {
        this.authStatus = authStatus;
    }

    /**
     * 收集请求体中除白名单外的字段，供 Service 显式拒绝。
     */
    @JsonAnySetter
    public void putExtraField(String name, Object value) {
        extraFields.put(name, value);
    }

    @JsonIgnore
    public Map<String, Object> getExtraFields() {
        return extraFields;
    }
}
