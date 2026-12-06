package com.csu.loop.mapper;

import com.csu.loop.po.Message;
import org.apache.ibatis.annotations.Param;

/**
 * t_message 数据访问（站内消息与模板）。
 *
 * <p>模板行为 user_id=0、biz_no='TEMPLATE' 的种子数据，只读；业务通知由
 * insert 写入接收人。</p>
 */
public interface MessageMapper {

    /**
     * 新增站内消息，回填自增主键。
     */
    int insert(Message message);

    /**
     * 按模板编码查询消息模板（user_id=0 且 biz_no='TEMPLATE'）。
     *
     * @return 模板行，未配置时返回 null
     */
    Message selectTemplateByCode(@Param("templateCode") String templateCode);
}
