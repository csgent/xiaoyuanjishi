package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 对应表 t_category 的实体。
 */
public class Category {

    /** 主键。 */
    private Integer id;
    /** 分类名称。 */
    private String categoryName;
    /** 上级分类id。 */
    private Integer parentId;
    /** 排序号。 */
    private Integer sortNo;
    /** 是否展示。 */
    private Integer isShow;
    /** 创建时间。 */
    private LocalDateTime createdAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public Integer getParentId() {
        return parentId;
    }

    public void setParentId(Integer parentId) {
        this.parentId = parentId;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public Integer getIsShow() {
        return isShow;
    }

    public void setIsShow(Integer isShow) {
        this.isShow = isShow;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
