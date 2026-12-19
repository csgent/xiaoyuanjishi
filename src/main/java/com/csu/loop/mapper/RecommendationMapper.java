package com.csu.loop.mapper;

import com.csu.loop.po.RecommendationCandidate;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * API-34 推荐候选召回数据访问。
 */
public interface RecommendationMapper {

    /**
     * 按用户命中标签与校区召回候选，优先返回最新发布的物品。
     */
    List<RecommendationCandidate> selectCandidatesByTag(@Param("campus") String campus,
                                                        @Param("tagId") Integer tagId,
                                                        @Param("limit") int limit);

    /**
     * 校区热门候选，按浏览量倒序。
     */
    List<RecommendationCandidate> selectHotCandidates(@Param("campus") String campus,
                                                      @Param("limit") int limit);

    /**
     * 按热门榜成员主键批量读取候选，由服务层恢复榜单顺序。
     */
    List<RecommendationCandidate> selectCandidatesByIds(@Param("campus") String campus,
                                                        @Param("ids") List<Integer> ids);
}
