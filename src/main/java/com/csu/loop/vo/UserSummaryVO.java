package com.csu.loop.vo;

/**
 * 顶部导航所需的当前用户摘要，避免把完整 User 暴露给页面。
 */
public class UserSummaryVO {

    private Integer id;
    private String role;
    private String nickname;
    private Integer creditScore;
    private Integer unreadCount;
    private String avatarText;
    private String roleLabel;

    public UserSummaryVO() {
    }

    public UserSummaryVO(String nickname, Integer creditScore, Integer unreadCount,
                         String avatarText, String roleLabel) {
        this.nickname = nickname;
        this.creditScore = creditScore;
        this.unreadCount = unreadCount;
        this.avatarText = avatarText;
        this.roleLabel = roleLabel;
    }

    public String getNickname() {
        return nickname;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public Integer getCreditScore() {
        return creditScore;
    }

    public void setCreditScore(Integer creditScore) {
        this.creditScore = creditScore;
    }

    public Integer getUnreadCount() {
        return unreadCount;
    }

    public void setUnreadCount(Integer unreadCount) {
        this.unreadCount = unreadCount;
    }

    public String getAvatarText() {
        return avatarText;
    }

    public void setAvatarText(String avatarText) {
        this.avatarText = avatarText;
    }

    public String getRoleLabel() {
        return roleLabel;
    }

    public void setRoleLabel(String roleLabel) {
        this.roleLabel = roleLabel;
    }
}
