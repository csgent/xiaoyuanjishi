package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 对应表 t_order 的实体。
 */
public class Order {

    /** 主键。 */
    private Integer id;
    /** 流转单号。 */
    private String orderNo;
    /** 流转方式。 */
    private Integer mode;
    /** 发起方id。 */
    private Integer initiatorId;
    /** 接收方id。 */
    private Integer receiverId;
    /** 发起方换出物品id。 */
    private Integer myItemId;
    /** 目标物品id。 */
    private Integer targetItemId;
    /** 状态。 */
    private Integer orderStatus;
    /** 取消或违约原因。 */
    private String endReason;
    /** 完成时间。 */
    private LocalDateTime finishTime;
    /** 创建时间。 */
    private LocalDateTime createdAt;
    /** 更新时间。 */
    private LocalDateTime updatedAt;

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

    public String getEndReason() {
        return endReason;
    }

    public void setEndReason(String endReason) {
        this.endReason = endReason;
    }

    public LocalDateTime getFinishTime() {
        return finishTime;
    }

    public void setFinishTime(LocalDateTime finishTime) {
        this.finishTime = finishTime;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
