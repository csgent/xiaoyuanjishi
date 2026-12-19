package com.csu.loop.mapper;

import com.csu.loop.po.Message;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * t_message 数据访问（站内消息与模板）。
 *
 * <p>模板行为 user_id=0、biz_no='TEMPLATE' 的种子数据，只读；业务通知由
 * insert 写入接收人。</p>
 */
public interface MessageMapper {

    /**
     * 写入站内消息并回填自增主键：命中 (user_id, template_code, biz_no) 唯一键时
     * 静默跳过并返回 0，重复调用不会产生重复消息。
     */
    int insert(Message message);

    /**
     * 按模板编码查询消息模板（user_id=0 且 biz_no='TEMPLATE'）。
     *
     * @return 模板行，未配置时返回 null
     */
    Message selectTemplateByCode(@Param("templateCode") String templateCode);

    /**
     * 统计当前用户的消息数，isRead 为空时统计全部。
     */
    long countByUserId(@Param("userId") Integer userId,
                       @Param("isRead") Integer isRead);

    /**
     * 当前用户的消息分页，按创建时间与主键倒序；isRead 为空时不过滤已读状态。
     */
    List<Message> selectPageByUserId(@Param("userId") Integer userId,
                                     @Param("isRead") Integer isRead,
                                     @Param("offset") long offset,
                                     @Param("pageSize") int pageSize);

    /**
     * 批量标记已读：只更新属于当前用户的消息，返回实际更新的未读行数。
     */
    int markReadByIds(@Param("userId") Integer userId,
                      @Param("ids") List<Integer> ids);
}
