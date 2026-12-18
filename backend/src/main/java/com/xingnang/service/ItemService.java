package com.xingnang.service;

import com.xingnang.common.PageResult;
import com.xingnang.common.UserContext;
import com.xingnang.dto.ItemSaveRequest;
import com.xingnang.entity.Category;
import com.xingnang.entity.Item;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.CategoryMapper;
import com.xingnang.mapper.ItemMapper;
import com.xingnang.util.TagUtil;
import com.xingnang.vo.CategoryVO;
import com.xingnang.vo.ItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class ItemService {

    private static final Set<String> SEASON_SET = new HashSet<String>(
            Arrays.asList("春", "夏", "秋", "冬", TagUtil.ALL));
    private static final Set<String> ACTIVITY_SET = new HashSet<String>(
            Arrays.asList("城市观光", "海边", "游泳", "登山", "商务", "探亲", "其他", TagUtil.ALL));

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    public List<CategoryVO> listCategories() {
        List<CategoryVO> result = new ArrayList<CategoryVO>();
        for (Category category : categoryMapper.findAll()) {
            CategoryVO vo = new CategoryVO();
            vo.setId(category.getId());
            vo.setName(category.getName());
            vo.setSortOrder(category.getSortOrder());
            result.add(vo);
        }
        return result;
    }

    public PageResult<ItemVO> list(String keyword, Long categoryId, Boolean essential, String season,
                                   String activity, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safeSize;
        boolean includePrivate = UserContext.isAdmin();
        String kw = trimToNull(keyword);
        String sea = trimToNull(season);
        String act = trimToNull(activity);
        List<Item> rows = itemMapper.selectList(kw, categoryId, essential, sea, act, includePrivate, offset, safeSize);
        long total = itemMapper.countList(kw, categoryId, essential, sea, act, includePrivate);
        List<ItemVO> list = new ArrayList<ItemVO>();
        for (Item item : rows) {
            list.add(toVO(item));
        }
        return new PageResult<ItemVO>(list, total, safePage, safeSize);
    }

    @Transactional
    public ItemVO create(ItemSaveRequest request) {
        requireAdmin();
        String name = request.getName().trim();
        Item exists = itemMapper.findByName(name);
        if (exists != null) {
            throw new BizException(409, "物品库中已有同名物品「" + name + "」");
        }
        requireCategory(request.getCategoryId());
        Item item = new Item();
        item.setName(name);
        item.setCategoryId(request.getCategoryId());
        item.setDefaultWeight(request.getDefaultWeight().setScale(2, RoundingMode.HALF_UP));
        item.setEssential(Boolean.TRUE.equals(request.getEssential()) ? 1 : 0);
        item.setSeasonTags(normalizeTags(request.getSeasonTags(), SEASON_SET, "季节"));
        item.setActivityTags(normalizeTags(request.getActivityTags(), ACTIVITY_SET, "活动"));
        item.setIsPublic(request.getIsPublic() == null || request.getIsPublic() ? 1 : 0);
        item.setCreatedBy(UserContext.userId());
        itemMapper.insert(item);
        return toVO(itemMapper.findById(item.getId()));
    }

    @Transactional
    public ItemVO update(Long id, ItemSaveRequest request) {
        requireAdmin();
        Item existing = itemMapper.findById(id);
        if (existing == null) {
            throw new BizException(404, "物品不存在或已被删除");
        }
        String name = request.getName().trim();
        Item sameName = itemMapper.findByName(name);
        if (sameName != null && !sameName.getId().equals(id)) {
            throw new BizException(409, "物品库中已有同名物品「" + name + "」");
        }
        requireCategory(request.getCategoryId());
        existing.setName(name);
        existing.setCategoryId(request.getCategoryId());
        existing.setDefaultWeight(request.getDefaultWeight().setScale(2, RoundingMode.HALF_UP));
        existing.setEssential(Boolean.TRUE.equals(request.getEssential()) ? 1 : 0);
        existing.setSeasonTags(normalizeTags(request.getSeasonTags(), SEASON_SET, "季节"));
        existing.setActivityTags(normalizeTags(request.getActivityTags(), ACTIVITY_SET, "活动"));
        existing.setIsPublic(request.getIsPublic() == null ? existing.getIsPublic() : (request.getIsPublic() ? 1 : 0));
        itemMapper.update(existing);
        return toVO(itemMapper.findById(id));
    }

    @Transactional
    public void delete(Long id) {
        requireAdmin();
        Item existing = itemMapper.findById(id);
        if (existing == null) {
            throw new BizException(404, "物品不存在或已被删除");
        }
        if (itemMapper.countTripItemRefs(id) > 0 || itemMapper.countTemplateItemRefs(id) > 0) {
            throw new BizException(400, "该物品已被旅行清单或模板使用，不能直接删除");
        }
        itemMapper.deleteById(id);
    }

    private void requireAdmin() {
        if (!UserContext.isAdmin()) {
            throw new BizException(403, "仅管理员可以维护公共物品库");
        }
    }

    private void requireCategory(Long categoryId) {
        for (Category category : categoryMapper.findAll()) {
            if (category.getId().equals(categoryId)) {
                return;
            }
        }
        throw new BizException(400, "所选物品分类不存在");
    }

    private String normalizeTags(List<String> tags, Set<String> allowed, String label) {
        if (tags == null || tags.isEmpty()) {
            throw new BizException(400, "请至少选择一个适用" + label);
        }
        LinkedHashSet<String> cleaned = new LinkedHashSet<String>();
        for (String raw : tags) {
            if (raw == null) {
                continue;
            }
            String tag = raw.trim();
            if (tag.length() == 0) {
                continue;
            }
            if (!allowed.contains(tag)) {
                throw new BizException(400, "不支持的" + label + "标签：" + tag);
            }
            cleaned.add(tag);
        }
        if (cleaned.isEmpty()) {
            throw new BizException(400, "请至少选择一个适用" + label);
        }
        if (cleaned.contains(TagUtil.ALL)) {
            return TagUtil.ALL;
        }
        List<String> ordered = new ArrayList<String>();
        List<String> canonical = "季节".equals(label) ? TagUtil.SEASONS : Arrays.asList(
                "城市观光", "海边", "游泳", "登山", "商务", "探亲", "其他");
        for (String value : canonical) {
            if (cleaned.contains(value)) {
                ordered.add(value);
            }
        }
        return TagUtil.join(ordered);
    }

    public ItemVO toVO(Item item) {
        ItemVO vo = new ItemVO();
        vo.setId(item.getId());
        vo.setName(item.getName());
        vo.setCategoryId(item.getCategoryId());
        vo.setCategoryName(item.getCategoryName());
        vo.setDefaultWeight(item.getDefaultWeight());
        vo.setEssential(Integer.valueOf(1).equals(item.getEssential()));
        vo.setSeasonTags(TagUtil.split(item.getSeasonTags()));
        vo.setActivityTags(TagUtil.split(item.getActivityTags()));
        vo.setIsPublic(Integer.valueOf(1).equals(item.getIsPublic()));
        vo.setCreatedBy(item.getCreatedBy());
        vo.setCreatedAt(item.getCreatedAt());
        return vo;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}
