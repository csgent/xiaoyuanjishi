package com.csu.loop.vo;

/**
 * 登录态用户视图，只暴露接口需要的字段，不返回密码摘要。
 */
public class LoginUserVo {

    private Integer id;
    private String account;
    private String nickname;
    private String role;
    private Integer creditScore;
    private Integer clubId;

    public LoginUserVo() {
    }

    public LoginUserVo(Integer id, String account, String nickname, String role,
                       Integer creditScore, Integer clubId) {
        this.id = id;
        this.account = account;
        this.nickname = nickname;
        this.role = role;
        this.creditScore = creditScore;
        this.clubId = clubId;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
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

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Integer getCreditScore() {
        return creditScore;
    }

    public void setCreditScore(Integer creditScore) {
        this.creditScore = creditScore;
    }

    public Integer getClubId() {
        return clubId;
    }

    public void setClubId(Integer clubId) {
        this.clubId = clubId;
    }
}