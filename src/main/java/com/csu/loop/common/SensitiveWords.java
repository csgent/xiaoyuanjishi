package com.csu.loop.common;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 敏感词过滤工具。
 *
 * <p>维护一份静态词表，命中规则为「包含即敏感」（子串匹配，忽略大小写）。
 * 供技能标签、联系渠道、邀约附言等用户自由文本入口复用。</p>
 */
public final class SensitiveWords {

    private static final List<String> WORDS = Collections.unmodifiableList(Arrays.asList(
            "赌博", "博彩", "代考", "作弊", "枪手", "代写", "诈骗", "洗钱",
            "色情", "裸聊", "约炮", "毒品", "大麻", "冰毒", "迷药", "违禁",
            "办证", "刻章", "刷单", "传销", "贷款", "套现", "发票", "外挂",
            "私服", "翻墙", "枪支", "弹药", "管制刀具"));

    private static final Set<String> LOWER_WORDS;

    static {
        Set<String> words = new HashSet<>();
        for (String word : WORDS) {
            words.add(word.toLowerCase());
        }
        LOWER_WORDS = Collections.unmodifiableSet(words);
    }

    private SensitiveWords() {
    }

    /**
     * 判断文本是否包含任一敏感词（忽略大小写）。
     *
     * @param text 待检文本，null 视为不敏感
     * @return true 表示命中敏感词
     */
    public static boolean containsSensitive(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        String lower = text.toLowerCase();
        for (String word : LOWER_WORDS) {
            if (lower.contains(word)) {
                return true;
            }
        }
        return false;
    }
}
