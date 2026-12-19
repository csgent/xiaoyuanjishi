package com.csu.loop.vo;

/**
 * 个人中心聚合视图（API-44）。
 *
 * <p>学号只返回掩码结果；认证状态、信用分、等级与发布权限均以数据库当前值为准。</p>
 */
public class ProfileVO {

    private Integer userId;
    private String account;
    private String nickname;
    private String avatar;
    private String campus;
    private String phone;
    private String college;
    private String role;
    private String roleLabel;
    private String studentNo;
    private Integer authStatus;
    private String authStatusText;
    private Integer creditScore;
    private String level;
    private boolean canPublish;
    private boolean publishAllowed;
    private Integer publishThreshold;

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getAccount() {
        return account;
    }

    public void setAccount(String account) {
        this.account = account;
    }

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

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getRoleLabel() {
        return roleLabel;
    }

    public void setRoleLabel(String roleLabel) {
        this.roleLabel = roleLabel;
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

    public String getAuthStatusText() {
        return authStatusText;
    }

    public void setAuthStatusText(String authStatusText) {
        this.authStatusText = authStatusText;
    }

    public Integer getCreditScore() {
        return creditScore;
    }

    public void setCreditScore(Integer creditScore) {
        this.creditScore = creditScore;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public boolean isCanPublish() {
        return canPublish;
    }

    public void setCanPublish(boolean canPublish) {
        this.canPublish = canPublish;
    }

    public boolean isPublishAllowed() {
        return publishAllowed;
    }

    public void setPublishAllowed(boolean publishAllowed) {
        this.publishAllowed = publishAllowed;
    }

    public Integer getPublishThreshold() {
        return publishThreshold;
    }

    public void setPublishThreshold(Integer publishThreshold) {
        this.publishThreshold = publishThreshold;
    }
}
