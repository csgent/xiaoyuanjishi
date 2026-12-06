package com.csu.loop.common;

import java.util.ArrayList;
import java.util.List;

/**
 * 分页结果。
 *
 * @param <T> 列表元素类型
 */
public class PageResult<T> {

    private long total;
    private int pageNum;
    private int pageSize;
    private List<T> list = new ArrayList<>();

    public PageResult() {
    }

    public PageResult(long total, int pageNum, int pageSize, List<T> list) {
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.list = list == null ? new ArrayList<>() : list;
    }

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

    public List<T> getList() {
        return list;
    }

    public void setList(List<T> list) {
        this.list = list == null ? new ArrayList<>() : list;
    }

    /**
     * 总页数，pageSize 非法时返回 0。
     */
    public int getTotalPages() {
        if (pageSize <= 0) {
            return 0;
        }
        return (int) ((total + pageSize - 1) / pageSize);
    }

    public boolean isHasPrevious() {
        return pageNum > 1;
    }

    public boolean isHasNext() {
        return pageNum < getTotalPages();
    }
}