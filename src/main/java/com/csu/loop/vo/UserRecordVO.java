package com.csu.loop.vo;

/**
 * 个人业务记录的统一列表项（API-45）。
 *
 * <p>四类记录共用 type、id、title、subtitle、status、statusText、createdAt
 * 这组基础字段，其余字段按记录类型填充，前端可用同一套列表与分页组件渲染。</p>
 */
public class UserRecordVO {

    private String type;
    private Integer id;
    private String title;
    private String subtitle;
    private String status;
    private String statusText;
    private String createdAt;
    private String coverUrl;
    private String campus;
    private String orderNo;
    private String role;
    private String myItemTitle;
    private String targetItemTitle;
    private String clubName;
    private String credentialNo;
    private String purpose;
    private String offerTags;
    private String needTags;
    private String channels;

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public void setSubtitle(String subtitle) {
        this.subtitle = subtitle;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getStatusText() {
        return statusText;
    }

    public void setStatusText(String statusText) {
        this.statusText = statusText;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public String getCampus() {
        return campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getMyItemTitle() {
        return myItemTitle;
    }

    public void setMyItemTitle(String myItemTitle) {
        this.myItemTitle = myItemTitle;
    }

    public String getTargetItemTitle() {
        return targetItemTitle;
    }

    public void setTargetItemTitle(String targetItemTitle) {
        this.targetItemTitle = targetItemTitle;
    }

    public String getClubName() {
        return clubName;
    }

    public void setClubName(String clubName) {
        this.clubName = clubName;
    }

    public String getCredentialNo() {
        return credentialNo;
    }

    public void setCredentialNo(String credentialNo) {
        this.credentialNo = credentialNo;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getOfferTags() {
        return offerTags;
    }

    public void setOfferTags(String offerTags) {
        this.offerTags = offerTags;
    }

    public String getNeedTags() {
        return needTags;
    }

    public void setNeedTags(String needTags) {
        this.needTags = needTags;
    }

    public String getChannels() {
        return channels;
    }

    public void setChannels(String channels) {
        this.channels = channels;
    }
}
