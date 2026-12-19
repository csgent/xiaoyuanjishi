package com.csu.loop.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * API-36 消息分页结果。
 *
 * <p>list 始终按时间倒序；isRead=0/1 时只返回对应分组的当前页，不传时返回全部。
 * unreadCount、readCount 始终是当前用户全量分组的数量，供消息中心切换分组。</p>
 */
public class MessageListVO {

    private long total;
    private int pageNum;
    private int pageSize;
    private int totalPages;
    private boolean hasPrevious;
    private boolean hasNext;
    private Integer isRead;
    private long unreadCount;
    private long readCount;
    private List<MessageVO> list = new ArrayList<>();

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public int getPageNum() {
        return pageNum;
    }

    public void setPageNum(int pageNum) {
        this.pageNum = pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(int totalPages) {
        this.totalPages = totalPages;
    }

    public boolean isHasPrevious() {
        return hasPrevious;
    }

    public void setHasPrevious(boolean hasPrevious) {
        this.hasPrevious = hasPrevious;
    }

    public boolean isHasNext() {
        return hasNext;
    }

    public void setHasNext(boolean hasNext) {
        this.hasNext = hasNext;
    }

    public Integer getIsRead() {
        return isRead;
    }

    public void setIsRead(Integer isRead) {
        this.isRead = isRead;
    }

    public long getUnreadCount() {
        return unreadCount;
    }

    public void setUnreadCount(long unreadCount) {
        this.unreadCount = unreadCount;
    }

    public long getReadCount() {
        return readCount;
    }

    public void setReadCount(long readCount) {
        this.readCount = readCount;
    }

    public List<MessageVO> getList() {
        return list;
    }

    public void setList(List<MessageVO> list) {
        this.list = list == null ? new ArrayList<>() : list;
    }
}
