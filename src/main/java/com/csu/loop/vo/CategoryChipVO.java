package com.csu.loop.vo;

/**
 * 首页分类筛选胶囊。
 */
public class CategoryChipVO {

    private Integer id;
    private String name;
    private String icon;
    private int count;

    public CategoryChipVO() {
    }

    public CategoryChipVO(Integer id, String name, String icon, int count) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.count = count;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }
}