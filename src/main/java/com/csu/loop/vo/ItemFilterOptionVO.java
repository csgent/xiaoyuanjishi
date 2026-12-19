package com.csu.loop.vo;

/**
 * 通用筛选项：value 传给 API-31，label 用于展示。
 */
public class ItemFilterOptionVO {

    private String value;
    private String label;

    public ItemFilterOptionVO() {
    }

    public ItemFilterOptionVO(String value, String label) {
        this.value = value;
        this.label = label;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}
