package com.csu.loop.vo;

import com.csu.loop.common.EmptyReason;
import com.csu.loop.common.PageResult;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.util.List;

/**
 * API-31 分页结果。emptyReason 仅在查询结果为空时返回，其余字段与普通分页一致。
 */
@JsonPropertyOrder({"total", "pageNum", "pageSize", "totalPages", "hasPrevious", "hasNext",
        "list", "emptyReason", "emptyReasonLabel"})
public class ItemSearchResultVO extends PageResult<ItemSearchItemVO> {

    private EmptyReason emptyReason;

    public ItemSearchResultVO(long total, int pageNum, int pageSize, List<ItemSearchItemVO> list,
                              EmptyReason emptyReason) {
        super(total, pageNum, pageSize, list);
        this.emptyReason = emptyReason;
    }

    public EmptyReason getEmptyReason() {
        return emptyReason;
    }

    public void setEmptyReason(EmptyReason emptyReason) {
        this.emptyReason = emptyReason;
    }

    public String getEmptyReasonLabel() {
        return emptyReason == null ? null : emptyReason.getLabel();
    }
}
