package com.csu.loop.service.impl;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.service.ItemFeedService;
import com.csu.loop.vo.CategoryChipVO;
import com.csu.loop.vo.ItemCardVO;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 演示数据源：保持服务端渲染与 AJAX 分页使用同一份数据，后续可整体替换为数据库查询。
 */
@Service
public class ItemFeedServiceImpl implements ItemFeedService {

    private static final String MODE_CONSIGN = "consign";
    private static final String MODE_CHARITY = "charity";
    private static final String MODE_SWAP = "swap";

    private final List<ItemCardVO> items = buildItems();

    @Override
    public PageResult<ItemCardVO> list(PageQuery query, String mode, Integer categoryId, boolean empty) {
        if (empty) {
            return new PageResult<>(0, query.getPageNum(), query.getPageSize(), Collections.emptyList());
        }

        List<ItemCardVO> filtered = new ArrayList<>();
        for (ItemCardVO item : items) {
            if (!matchesMode(item, mode) || !matchesCategory(item, categoryId)) {
                continue;
            }
            filtered.add(item);
        }

        int from = (int) Math.min(query.getOffset(), filtered.size());
        int to = Math.min(from + query.getPageSize(), filtered.size());
        List<ItemCardVO> pageItems = new ArrayList<>(filtered.subList(from, to));
        return new PageResult<>(filtered.size(), query.getPageNum(), query.getPageSize(), pageItems);
    }

    @Override
    public List<CategoryChipVO> categories() {
        List<CategoryChipVO> categories = new ArrayList<>();
        categories.add(new CategoryChipVO(0, "全部", "✨", 18));
        categories.add(new CategoryChipVO(1, "教材书籍", "📚", 3));
        categories.add(new CategoryChipVO(2, "数码电子", "💻", 4));
        categories.add(new CategoryChipVO(3, "生活用品", "🧺", 2));
        categories.add(new CategoryChipVO(4, "服饰鞋包", "👕", 2));
        categories.add(new CategoryChipVO(5, "运动户外", "🏸", 2));
        categories.add(new CategoryChipVO(7, "乐器文娱", "🎸", 1));
        categories.add(new CategoryChipVO(8, "宿舍家具", "🪑", 3));
        categories.add(new CategoryChipVO(9, "自行车", "🚲", 1));
        return categories;
    }

    private boolean matchesMode(ItemCardVO item, String mode) {
        if (mode == null || mode.isBlank() || "all".equals(mode)) {
            return true;
        }
        return mode.equals(item.getModeKey());
    }

    private boolean matchesCategory(ItemCardVO item, Integer categoryId) {
        return categoryId == null || categoryId <= 0 || categoryId.equals(item.getCategoryId());
    }

    private List<ItemCardVO> buildItems() {
        List<ItemCardVO> result = new ArrayList<>();
        result.add(item(1, "《数据结构》教材 + 习题册", 1, "教材书籍", "/static/img/cover-book.svg",
                MODE_CONSIGN, 18, "95新", "南校区", "林同学", "林", "2 小时前"));
        result.add(item(2, "捷安特 ATX 山地车", 9, "自行车", "/static/img/cover-bike.svg",
                MODE_CONSIGN, 420, "9成新", "本部", "陈同学", "陈", "4 小时前"));
        result.add(item(3, "米家台灯 Pro", 8, "宿舍家具", "/static/img/cover-lamp.svg",
                MODE_CHARITY, 0, "99新", "北校区", "爱心社", "爱", "6 小时前"));
        result.add(item(4, "富士 X-T30 微单相机", 2, "数码电子", "/static/img/cover-camera.svg",
                MODE_CONSIGN, 3200, "95新", "本部", "周同学", "周", "昨天"));
        result.add(item(5, "雅马哈 F310 民谣吉他", 7, "乐器文娱", "/static/img/cover-guitar.svg",
                MODE_SWAP, 0, "8成新", "南校区", "王同学", "王", "昨天"));
        result.add(item(6, "膳魔师保温杯", 3, "生活用品", "/static/img/cover-cup.svg",
                MODE_CHARITY, 0, "全新", "北校区", "绿源环保社", "绿", "2 天前"));
        result.add(item(7, "考研英语真题套装", 1, "教材书籍", "/static/img/cover-book.svg",
                MODE_CONSIGN, 25, "9成新", "本部", "赵同学", "赵", "2 天前"));
        result.add(item(8, "iPad Air 4 64G", 2, "数码电子", "/static/img/cover-camera.svg",
                MODE_CONSIGN, 1850, "95新", "南校区", "许同学", "许", "3 天前"));
        result.add(item(9, "宿舍折叠桌", 8, "宿舍家具", "/static/img/cover-lamp.svg",
                MODE_CONSIGN, 35, "8成新", "北校区", "孙同学", "孙", "3 天前"));
        result.add(item(10, "优衣库摇粒绒外套", 4, "服饰鞋包", "/static/img/cover-jacket.svg",
                MODE_CHARITY, 0, "9成新", "本部", "爱心社", "爱", "4 天前"));
        result.add(item(11, "尤尼克斯羽毛球拍", 5, "运动户外", "/static/img/cover-sports.svg",
                MODE_CONSIGN, 120, "9成新", "南校区", "李同学", "李", "4 天前"));
        result.add(item(12, "拍立得 mini 11", 2, "数码电子", "/static/img/cover-camera.svg",
                MODE_CONSIGN, 280, "95新", "本部", "吴同学", "吴", "5 天前"));
        result.add(item(13, "高等数学 同济第七版", 1, "教材书籍", "/static/img/cover-book.svg",
                MODE_CONSIGN, 12, "8成新", "南校区", "郑同学", "郑", "5 天前"));
        result.add(item(14, "机械键盘 87 键", 2, "数码电子", "/static/img/cover-keyboard.svg",
                MODE_CONSIGN, 160, "9成新", "北校区", "冯同学", "冯", "6 天前"));
        result.add(item(15, "宜家落地灯", 8, "宿舍家具", "/static/img/cover-lamp.svg",
                MODE_CHARITY, 0, "9成新", "本部", "绿源环保社", "绿", "6 天前"));
        result.add(item(16, "斯伯丁 7 号篮球", 5, "运动户外", "/static/img/cover-sports.svg",
                MODE_CONSIGN, 60, "8成新", "南校区", "何同学", "何", "1 周前"));
        result.add(item(17, "汉服齐胸襦裙", 4, "服饰鞋包", "/static/img/cover-jacket.svg",
                MODE_SWAP, 0, "95新", "本部", "秦同学", "秦", "1 周前"));
        result.add(item(18, "手冲咖啡套装", 3, "生活用品", "/static/img/cover-cup.svg",
                MODE_CONSIGN, 75, "99新", "北校区", "唐同学", "唐", "1 周前"));
        return result;
    }

    private ItemCardVO item(int id, String title, int categoryId, String categoryName, String coverUrl,
                            String mode, int price, String conditionLevel, String campus,
                            String ownerName, String ownerInitial, String timeLabel) {
        ItemCardVO item = new ItemCardVO();
        item.setId(id);
        item.setTitle(title);
        item.setCategoryId(categoryId);
        item.setCategoryName(categoryName);
        item.setCoverUrl(coverUrl);
        item.setConditionLevel(conditionLevel);
        item.setCampus(campus);
        item.setOwnerName(ownerName);
        item.setOwnerInitial(ownerInitial);
        item.setTimeLabel(timeLabel);
        item.setModeKey(mode);
        if (MODE_CHARITY.equals(mode)) {
            item.setModeLabel("公益");
            item.setPriceLabel("免费");
            item.setPriceNote("公益捐赠");
            item.setPriceClass("price--free");
        } else if (MODE_SWAP.equals(mode)) {
            item.setModeLabel("交换");
            item.setPriceLabel("交换");
            item.setPriceNote("以物换物");
            item.setPriceClass("price--swap");
        } else {
            item.setModeLabel("寄售");
            item.setPriceLabel("¥ " + String.format("%,d", price));
            item.setPriceNote(price > 0 ? "可小刀" : "面议");
            item.setPriceClass("");
        }
        return item;
    }
}