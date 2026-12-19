package com.csu.loop.common;

/**
 * API-31 空结果标记：关键词本身没有命中，或关键词有命中但被其余条件筛空。
 */
public enum EmptyReason {

    NO_MATCH("无匹配"),
    FILTER_TOO_STRICT("筛选过严");

    private final String label;

    EmptyReason(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
