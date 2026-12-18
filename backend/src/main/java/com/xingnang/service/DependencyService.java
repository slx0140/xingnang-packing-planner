package com.xingnang.service;

import com.xingnang.entity.Item;
import com.xingnang.entity.Trip;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.ItemDependencyMapper;
import com.xingnang.mapper.ItemMapper;
import com.xingnang.util.TagUtil;
import com.xingnang.vo.ItemDependencyVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 物品套装依赖：查询与条件匹配。
 * 只读配置，不涉及用户数据；所有 userId 由 JWT 拦截器提供，这里不需要。
 */
@Service
public class DependencyService {

    @Autowired
    private ItemDependencyMapper itemDependencyMapper;

    @Autowired
    private ItemMapper itemMapper;

    /** 查询某公共物品配置的依赖（含停用项，供前端展示与调试） */
    public List<ItemDependencyVO> listByItem(Long itemId) {
        Item item = itemMapper.findById(itemId);
        if (item == null || !Integer.valueOf(1).equals(item.getIsPublic())) {
            throw new BizException(404, "物品不存在或已下架");
        }
        return itemDependencyMapper.selectVOByItemId(itemId, false);
    }

    /** 生成预览时只取启用中的依赖 */
    public List<ItemDependencyVO> enabledDependencies(Long itemId) {
        return itemDependencyMapper.selectVOByItemId(itemId, true);
    }

    /**
     * 依赖条件：condition_tag 为空始终生效；
     * 否则按逗号拆分后，命中当前旅行任一活动标签或交通方式才生效。
     */
    public static boolean conditionMatches(String conditionTag, Trip trip, List<String> activities) {
        List<String> tags = TagUtil.split(conditionTag);
        if (tags.isEmpty()) {
            return true;
        }
        String transport = trip.getTransport() == null ? "" : trip.getTransport().trim();
        for (String tag : tags) {
            if (tag.equalsIgnoreCase(transport)) {
                return true;
            }
            if (activities != null && activities.contains(tag)) {
                return true;
            }
        }
        return false;
    }
}
