package com.csu.loop.vo;

/**
 * 分类筛选项，parentId 为 null 表示一级分类。
 */
public class ItemFilterCategoryVO {

    private Integer id;
    private Integer parentId;
    private String label;

    public ItemFilterCategoryVO() {
    }

    public ItemFilterCategoryVO(Integer id, Integer parentId, String label) {
        this.id = id;
        this.parentId = parentId;
        this.label = label;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getParentId() {
        return parentId;
    }

    public void setParentId(Integer parentId) {
        this.parentId = parentId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}
