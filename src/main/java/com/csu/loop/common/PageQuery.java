package com.csu.loop.common;

/**
 * 分页查询参数。
 *
 * <p>pageSize 默认 12，上限 50；pageNum 从 1 开始。sortField 必须由 Service 侧按
 * 白名单校验后再使用，禁止直接拼接到 SQL。</p>
 */
public class PageQuery {

    public static final int DEFAULT_PAGE_NUM = 1;
    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 50;

    private int pageNum = DEFAULT_PAGE_NUM;
    private int pageSize = DEFAULT_PAGE_SIZE;
    private String sortField;

    public PageQuery() {
    }

    public PageQuery(int pageNum, int pageSize) {
        setPageNum(pageNum);
        setPageSize(pageSize);
    }

    public int getPageNum() {
        return pageNum;
    }

    public void setPageNum(int pageNum) {
        this.pageNum = pageNum < 1 ? DEFAULT_PAGE_NUM : pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        if (pageSize < 1) {
            this.pageSize = DEFAULT_PAGE_SIZE;
        } else {
            this.pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        }
    }

    public String getSortField() {
        return sortField;
    }

    public void setSortField(String sortField) {
        this.sortField = sortField;
    }

    /**
     * MySQL LIMIT 的偏移量。
     */
    public long getOffset() {
        return (long) (pageNum - 1) * pageSize;
    }
}