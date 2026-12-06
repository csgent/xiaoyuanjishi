package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 对应表 t_item_image 的实体。
 */
public class ItemImage {

    /** 主键。 */
    private Integer id;
    /** 物品id。 */
    private Integer itemId;
    /** 图片路径。 */
    private String imgUrl;
    /** 排序号。 */
    private Integer sortNo;
    /** 上传时间。 */
    private LocalDateTime createdAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getItemId() {
        return itemId;
    }

    public void setItemId(Integer itemId) {
        this.itemId = itemId;
    }

    public String getImgUrl() {
        return imgUrl;
    }

    public void setImgUrl(String imgUrl) {
        this.imgUrl = imgUrl;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
