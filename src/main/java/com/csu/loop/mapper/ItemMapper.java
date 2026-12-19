package com.csu.loop.mapper;

import com.csu.loop.common.PageQuery;
import com.csu.loop.dto.ItemSearchCondition;
import com.csu.loop.po.Item;
import com.csu.loop.vo.CategoryChipVO;
import com.csu.loop.vo.ItemDetailVO;
import com.csu.loop.vo.ItemFeedRowVO;
import com.csu.loop.vo.ItemRecommendationVO;
import com.csu.loop.vo.ItemSearchItemVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * t_item 数据访问。
 */
public interface ItemMapper {

    /**
     * 按主键查询。
     */
    Item selectById(@Param("id") Integer id);

    /**
     * 按主键批量查询未删除物品。
     */
    List<Item> selectByIds(@Param("ids") List<Integer> ids);

    /**
     * 按发布人查询。
     */
    List<Item> selectByOwnerId(@Param("ownerId") Integer ownerId);

    /**
     * 条件更新状态，仅当当前状态等于 fromStatus 时更新。
     *
     * @return 影响行数，0 表示状态已变化或记录不存在
     */
    int updateStatus(@Param("id") Integer id,
                     @Param("fromStatus") Integer fromStatus,
                     @Param("toStatus") Integer toStatus);

    /**
     * 分页查询，按主键倒序。
     */
    List<Item> selectPage(@Param("query") PageQuery query);

    /**
     * 分页总数。
     */
    long countPage();

    /**
     * 新增物品，回填主键。
     */
    int insert(Item item);

    /**
     * 按主键与发布人更新可编辑字段，owner_id 与 status 不在更新范围内。
     */
    int updateByIdAndOwner(Item item);

    /**
     * 统计发布人名下在售物品数量。
     */
    int countOnSaleByOwner(@Param("ownerId") Integer ownerId);

    /**
     * 逻辑删除，仅发布人本人可删，同时把状态置为已删除。
     */
    int markDeleted(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    /**
     * 按主键、发布人与当前状态条件更新，避免并发覆盖。
     */
    int updateStatusByOwner(@Param("id") Integer id,
                            @Param("ownerId") Integer ownerId,
                            @Param("fromStatus") Integer fromStatus,
                            @Param("toStatus") Integer toStatus);

    /**
     * 我的物品分页，status 为空时查询全部未删除物品。
     */
    List<Item> selectByOwnerAndStatus(@Param("ownerId") Integer ownerId,
                                      @Param("status") Integer status,
                                      @Param("offset") long offset,
                                      @Param("pageSize") int pageSize);

    /**
     * 我的物品总数。
     */
    long countByOwnerAndStatus(@Param("ownerId") Integer ownerId,
                               @Param("status") Integer status);

    /**
     * 按状态分页查询未删除物品，供管理员审核列表使用。
     */
    List<Item> selectByStatus(@Param("status") Integer status,
                              @Param("offset") long offset,
                              @Param("pageSize") int pageSize);

    /**
     * 按状态统计未删除物品数量。
     */
    long countByStatus(@Param("status") Integer status);

    /**
     * API-31 符合条件的在售物品总数，关键词与筛选项取交集。
     */
    long countSearchItems(@Param("query") ItemSearchCondition query);

    /**
     * 只应用关键词条件的在售物品数，用于区分“无匹配”和“筛选过严”。
     */
    long countOnSaleByKeyword(@Param("query") ItemSearchCondition query);

    /**
     * API-31 检索当前页。排序字段与方向只在 XML 内从固定片段中选择。
     */
    List<ItemSearchItemVO> selectSearchItems(@Param("query") ItemSearchCondition query);

    /**
     * 筛选项字典使用的在售校区，去重且忽略空值。
     */
    List<String> selectOnSaleCampuses();

    /**
     * API-33 详情一次取物品、分类和卖家信息；已删除和状态 4 不返回。
     */
    ItemDetailVO selectDetailById(@Param("itemId") Integer itemId);

    /**
     * API-33 同分类在售推荐，最多四条。
     */
    List<ItemRecommendationVO> selectRecommendations(@Param("categoryId") Integer categoryId,
                                                     @Param("excludeItemId") Integer excludeItemId);

    /**
     * 首页/集市在售物品总数。tradeMode、categoryId 为空时不过滤。
     */
    long countFeed(@Param("tradeMode") String tradeMode,
                   @Param("categoryId") Integer categoryId);

    /**
     * 首页/集市在售物品分页，按发布时间倒序。
     */
    List<ItemFeedRowVO> selectFeed(@Param("tradeMode") String tradeMode,
                                   @Param("categoryId") Integer categoryId,
                                   @Param("offset") long offset,
                                   @Param("pageSize") int pageSize);

    /**
     * 在售物品按分类计数，用于分类筛选条。
     */
    List<CategoryChipVO> countOnSaleByCategory();

    /**
     * 全部在售物品数量。
     */
    long countOnSaleTotal();

    /**
     * 按主键锁定物品行，需在事务中调用。
     */
    Item selectByIdForUpdate(@Param("id") Integer id);
}
