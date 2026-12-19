package com.csu.loop.dto;

import com.csu.loop.common.PageQuery;
import java.time.LocalDateTime;

/**
 * 操作日志查询条件。pageNum/pageSize 沿用通用分页；导出忽略分页取全部匹配记录。
 *
 * <p>开始、结束时间既支持 ISO 格式也支持 {@code yyyy-MM-dd HH:mm:ss}；只传日期时，
 * 开始时间取当日 00:00:00，结束时间取当日 23:59:59。实际范围由 Service 统一补全校验。</p>
 */
public class OperLogQuery extends PageQuery {

    private Integer userId;
    private String userName;
    private String operType;
    private String role;
    private String startTime;
    private String endTime;

    /** Service 解析后的实际时间边界，不作为外部筛选参数使用。 */
    private LocalDateTime startAt;
    private LocalDateTime endAt;

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getOperType() {
        return operType;
    }

    public void setOperType(String operType) {
        this.operType = operType;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStartTime() {
        return startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public void setEndAt(LocalDateTime endAt) {
        this.endAt = endAt;
    }

    /* 以下是常见参数别名，方便前端按不同命名传参。 */

    public void setOperator(String operator) {
        this.userName = operator;
    }

    public void setOperatorName(String operatorName) {
        this.userName = operatorName;
    }

    public void setType(String type) {
        this.operType = type;
    }

    public void setStart(String start) {
        this.startTime = start;
    }

    public void setEnd(String end) {
        this.endTime = end;
    }

    public void setBeginTime(String beginTime) {
        this.startTime = beginTime;
    }
}
