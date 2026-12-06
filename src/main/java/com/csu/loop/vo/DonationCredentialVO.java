package com.csu.loop.vo;

/**
 * 捐赠凭证只读展示对象（API-26）。
 *
 * <p>用于凭证验真场景：捐赠人学号必须脱敏，不得返回完整学号。</p>
 */
public class DonationCredentialVO {

    private Integer donationId;
    private String credentialNo;
    private String donorName;
    private String donorStudentNo;
    private Integer itemId;
    private String itemTitle;
    private Integer receiverId;
    private String receiverName;
    private String purpose;
    private String issuedAt;

    public Integer getDonationId() {
        return donationId;
    }

    public void setDonationId(Integer donationId) {
        this.donationId = donationId;
    }

    public String getCredentialNo() {
        return credentialNo;
    }

    public void setCredentialNo(String credentialNo) {
        this.credentialNo = credentialNo;
    }

    public String getDonorName() {
        return donorName;
    }

    public void setDonorName(String donorName) {
        this.donorName = donorName;
    }

    public String getDonorStudentNo() {
        return donorStudentNo;
    }

    public void setDonorStudentNo(String donorStudentNo) {
        this.donorStudentNo = donorStudentNo;
    }

    public Integer getItemId() {
        return itemId;
    }

    public void setItemId(Integer itemId) {
        this.itemId = itemId;
    }

    public String getItemTitle() {
        return itemTitle;
    }

    public void setItemTitle(String itemTitle) {
        this.itemTitle = itemTitle;
    }

    public Integer getReceiverId() {
        return receiverId;
    }

    public void setReceiverId(Integer receiverId) {
        this.receiverId = receiverId;
    }

    public String getReceiverName() {
        return receiverName;
    }

    public void setReceiverName(String receiverName) {
        this.receiverName = receiverName;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(String issuedAt) {
        this.issuedAt = issuedAt;
    }
}
