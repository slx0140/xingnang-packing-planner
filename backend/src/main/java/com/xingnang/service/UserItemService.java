package com.xingnang.service;

import com.xingnang.dto.UserItemSaveRequest;
import com.xingnang.entity.Category;
import com.xingnang.entity.UserItem;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.CategoryMapper;
import com.xingnang.mapper.UserItemMapper;
import com.xingnang.util.WeightUtil;
import com.xingnang.vo.UserItemListVO;
import com.xingnang.vo.UserItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 我的必带物品：userId 一律由调用方从 JWT 传入；修改 / 删除前必须校验记录归属。
 * 同一用户下按 name(去首尾空格、忽略大小写) + category 查重。
 */
@Service
public class UserItemService {

    @Autowired
    private UserItemMapper userItemMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    public UserItemListVO list(Long userId, String category, Boolean enabled) {
        String cat = trimToNull(category);
        Integer enabledFlag = enabled == null ? null : (enabled ? 1 : 0);
        List<UserItem> rows = userItemMapper.selectByUser(userId, cat, enabledFlag);
        List<UserItemVO> items = new ArrayList<UserItemVO>();
        for (UserItem row : rows) {
            items.add(toVO(row));
        }
        UserItemListVO result = userItemMapper.selectSummary(userId);
        if (result == null) {
            result = new UserItemListVO();
        }
        result.setItems(items);
        result.setTotal(items.size());
        result.setTotalCount(result.getTotalCount() == null ? 0 : result.getTotalCount());
        result.setEnabledCount(result.getEnabledCount() == null ? 0 : result.getEnabledCount());
        result.setDisabledCount(result.getDisabledCount() == null ? 0 : result.getDisabledCount());
        result.setAutoIncludeCount(result.getAutoIncludeCount() == null ? 0 : result.getAutoIncludeCount());
        result.setAutoIncludeWeight(WeightUtil.scale2(result.getAutoIncludeWeight()));
        return result;
    }

    @Transactional
    public UserItemVO create(Long userId, UserItemSaveRequest request) {
        String name = requireName(request.getName());
        String category = requireCategory(request.getCategory());
        int quantity = requireQuantity(request.getDefaultQuantity());
        BigDecimal weight = requireWeight(request.getDefaultWeight());
        String note = normalizeNote(request.getNote());

        UserItem duplicate = userItemMapper.findByUserAndNameCategory(userId, name, category);
        if (duplicate != null) {
            throw duplicateError(duplicate);
        }

        UserItem entity = new UserItem();
        entity.setUserId(userId);
        entity.setName(name);
        entity.setCategory(category);
        entity.setDefaultQuantity(quantity);
        entity.setDefaultWeight(weight);
        entity.setAlwaysInclude(Boolean.TRUE.equals(request.getAlwaysInclude()) ? 1 : 0);
        entity.setEnabled(request.getEnabled() == null || request.getEnabled() ? 1 : 0);
        entity.setNote(note);
        entity.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        try {
            userItemMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            UserItem same = userItemMapper.findByUserAndNameCategory(userId, name, category);
            throw duplicateError(same == null ? entity : same);
        }
        return toVO(userItemMapper.findById(entity.getId()));
    }

    @Transactional
    public UserItemVO update(Long id, Long userId, UserItemSaveRequest request) {
        UserItem existing = requireOwned(id, userId);
        String name = requireName(request.getName());
        String category = requireCategory(request.getCategory());
        int quantity = requireQuantity(request.getDefaultQuantity());
        BigDecimal weight = requireWeight(request.getDefaultWeight());
        String note = normalizeNote(request.getNote());

        UserItem same = userItemMapper.findByUserAndNameCategory(userId, name, category);
        if (same != null && !same.getId().equals(existing.getId())) {
            throw duplicateError(same);
        }

        existing.setName(name);
        existing.setCategory(category);
        existing.setDefaultQuantity(quantity);
        existing.setDefaultWeight(weight);
        if (request.getAlwaysInclude() != null) {
            existing.setAlwaysInclude(request.getAlwaysInclude() ? 1 : 0);
        }
        if (request.getEnabled() != null) {
            existing.setEnabled(request.getEnabled() ? 1 : 0);
        }
        if (request.getSortOrder() != null) {
            existing.setSortOrder(request.getSortOrder());
        }
        existing.setNote(note);
        try {
            userItemMapper.update(existing);
        } catch (DuplicateKeyException e) {
            UserItem sameAfter = userItemMapper.findByUserAndNameCategory(userId, name, category);
            throw duplicateError(sameAfter == null ? existing : sameAfter);
        }
        return toVO(userItemMapper.findById(id));
    }

    /** 启停切换：enabled 为空时翻转当前状态；停用只改标记，不删除记录，也不影响历史 trip_item */
    @Transactional
    public UserItemVO toggle(Long id, Long userId, Boolean enabled) {
        UserItem existing = requireOwned(id, userId);
        int target = enabled == null
                ? (Integer.valueOf(1).equals(existing.getEnabled()) ? 0 : 1)
                : (enabled ? 1 : 0);
        userItemMapper.updateEnabled(id, target);
        return toVO(userItemMapper.findById(id));
    }

    @Transactional
    public void delete(Long id, Long userId) {
        requireOwned(id, userId);
        userItemMapper.deleteById(id);
    }

    /** 归属校验：记录不存在 404；记录属于其他用户 403 */
    private UserItem requireOwned(Long id, Long userId) {
        UserItem item = id == null ? null : userItemMapper.findById(id);
        if (item == null) {
            throw new BizException(404, "必带物品不存在或已被删除");
        }
        if (userId == null || !userId.equals(item.getUserId())) {
            throw new BizException(403, "无权操作该必带物品");
        }
        return item;
    }

    private BizException duplicateError(UserItem existing) {
        return new BizException(409, "「" + existing.getName() + "」已存在，是否编辑数量？", toVO(existing));
    }

    private String requireName(String raw) {
        String name = trimToNull(raw);
        if (name == null) {
            throw new BizException(400, "请填写物品名称");
        }
        if (name.length() > 30) {
            throw new BizException(400, "物品名称不能超过 30 个字");
        }
        return name;
    }

    private String requireCategory(String raw) {
        String category = trimToNull(raw);
        if (category == null) {
            throw new BizException(400, "请选择物品分类");
        }
        for (Category item : categoryMapper.findAll()) {
            if (item.getName().equals(category)) {
                return category;
            }
        }
        throw new BizException(400, "所选物品分类不存在");
    }

    private int requireQuantity(Integer quantity) {
        if (quantity == null) {
            throw new BizException(400, "请填写默认数量");
        }
        if (quantity < 1 || quantity > 99) {
            throw new BizException(400, "默认数量需在 1 到 99 之间");
        }
        return quantity;
    }

    private BigDecimal requireWeight(BigDecimal weight) {
        if (weight == null) {
            throw new BizException(400, "请填写单件重量");
        }
        BigDecimal scaled = weight.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(new BigDecimal("0.01")) < 0) {
            throw new BizException(400, "单件重量不能低于 0.01kg");
        }
        if (scaled.compareTo(new BigDecimal("20")) > 0) {
            throw new BizException(400, "单件重量不能超过 20kg");
        }
        return scaled;
    }

    private String normalizeNote(String raw) {
        String note = raw == null ? "" : raw.trim();
        if (note.length() > 120) {
            throw new BizException(400, "备注不能超过 120 个字");
        }
        return note;
    }

    /** 查重键：name 去首尾空格并转小写 + "|" + category */
    public static String dedupeKey(String name, String category) {
        return (name == null ? "" : name.trim().toLowerCase(Locale.ROOT)) + "|"
                + (category == null ? "" : category.trim());
    }

    public UserItemVO toVO(UserItem item) {
        UserItemVO vo = new UserItemVO();
        vo.setId(item.getId());
        vo.setName(item.getName());
        vo.setCategory(item.getCategory());
        vo.setDefaultQuantity(item.getDefaultQuantity());
        vo.setDefaultWeight(WeightUtil.scale2(item.getDefaultWeight()));
        vo.setAlwaysInclude(Integer.valueOf(1).equals(item.getAlwaysInclude()));
        vo.setEnabled(Integer.valueOf(1).equals(item.getEnabled()));
        vo.setNote(item.getNote() == null ? "" : item.getNote());
        vo.setSortOrder(item.getSortOrder());
        vo.setCreatedAt(item.getCreatedAt());
        vo.setUpdatedAt(item.getUpdatedAt());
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
