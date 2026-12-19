package com.csu.loop.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * API-34 首页推荐响应。strategy 取 personalized 或 hotlist。
 */
public class HomeRecommendationVO {

    private String strategy;
    private String strategyLabel;
    private String campus;
    private List<RecommendedItemVO> list = new ArrayList<>();

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public String getStrategyLabel() {
        return strategyLabel;
    }

    public void setStrategyLabel(String strategyLabel) {
        this.strategyLabel = strategyLabel;
    }

    public String getCampus() {
        return campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public List<RecommendedItemVO> getList() {
        return list;
    }

    public void setList(List<RecommendedItemVO> list) {
        this.list = list;
    }
}
