package com.csu.loop.vo;

/**
 * 流转单展示对象。
 */
public class OrderVO {

    private Integer id;
    private String orderNo;
    private Integer mode;
    private Integer initiatorId;
    private Integer receiverId;
    private Integer myItemId;
    private Integer targetItemId;
    private Integer orderStatus;
    private String orderStatusText;
    private String endReason;
    private String finishTime;
    private String createdAt;
    private String role;
    private Integer counterpartId;
    private String targetItemTitle;
    private String myItemTitle;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public Integer getMode() {
        return mode;
    }

    public void setMode(Integer mode) {
        this.mode = mode;
    }

    public Integer getInitiatorId() {
        return initiatorId;
    }

    public void setInitiatorId(Integer initiatorId) {
        this.initiatorId = initiatorId;
    }

    public Integer getReceiverId() {
        return receiverId;
    }

    public void setReceiverId(Integer receiverId) {
        this.receiverId = receiverId;
    }

    public Integer getMyItemId() {
        return myItemId;
    }

    public void setMyItemId(Integer myItemId) {
        this.myItemId = myItemId;
    }

    public Integer getTargetItemId() {
        return targetItemId;
    }

    public void setTargetItemId(Integer targetItemId) {
        this.targetItemId = targetItemId;
    }

    public Integer getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(Integer orderStatus) {
        this.orderStatus = orderStatus;
    }

    public String getOrderStatusText() {
        return orderStatusText;
    }

    public void setOrderStatusText(String orderStatusText) {
        this.orderStatusText = orderStatusText;
    }

    public String getEndReason() {
        return endReason;
    }

    public void setEndReason(String endReason) {
        this.endReason = endReason;
    }

    public String getFinishTime() {
        return finishTime;
    }

    public void setFinishTime(String finishTime) {
        this.finishTime = finishTime;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Integer getCounterpartId() {
        return counterpartId;
    }

    public void setCounterpartId(Integer counterpartId) {
        this.counterpartId = counterpartId;
    }

    public String getTargetItemTitle() {
        return targetItemTitle;
    }

    public void setTargetItemTitle(String targetItemTitle) {
        this.targetItemTitle = targetItemTitle;
    }

    public String getMyItemTitle() {
        return myItemTitle;
    }

    public void setMyItemTitle(String myItemTitle) {
        this.myItemTitle = myItemTitle;
    }
}