package com.xingnang.service;

import com.xingnang.common.UserContext;
import com.xingnang.dto.ApplyOmissionRequest;
import com.xingnang.dto.OmissionCheckRequest;
import com.xingnang.entity.Item;
import com.xingnang.entity.Trip;
import com.xingnang.entity.TripItem;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.ItemMapper;
import com.xingnang.mapper.OmissionRuleMapper;
import com.xingnang.mapper.TripItemMapper;
import com.xingnang.util.TagUtil;
import com.xingnang.util.WeightUtil;
import com.xingnang.vo.GeneratePreviewVO;
import com.xingnang.vo.OmissionApplyVO;
import com.xingnang.vo.OmissionRuleVO;
import com.xingnang.vo.TripItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 高风险遗漏检测：
 * 1. 规则为只读配置（预置 SQL 维护），按交通方式 / 天数 / 活动标签 / 目的地类型匹配；
 * 2. 生成预览时把「已勾选的预览项 + 清单已有项」视为已带，命中规则但未带时只返回 riskItems，不自动插入；
 * 3. 用户一键补充时才写入 trip_item（source=OMISSION、packed=0、used_flag=0），按 name+category 去重。
 */
@Service
public class OmissionService {

    private static final int MAX_APPLY_RULES = 20;

    @Autowired
    private OmissionRuleMapper omissionRuleMapper;

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private TripItemMapper tripItemMapper;

    @Autowired
    private TripGuard guard;

    /** 管理员查看全部遗漏规则（普通用户 403）；不提供普通用户修改入口 */
    public List<OmissionRuleVO> listRules() {
        if (!UserContext.isAdmin()) {
            throw new BizException(403, "仅管理员可以查看遗漏规则");
        }
        return omissionRuleMapper.selectRules(false);
    }

    /** 生成预览时调用：hasKeys 为“已带”物品的 name|category 去重键集合 */
    public List<GeneratePreviewVO.RiskItemVO> evaluate(Trip trip, int days, List<String> activities,
                                                       Set<String> hasKeys) {
        List<OmissionRuleVO> rules = omissionRuleMapper.selectRules(true);
        List<GeneratePreviewVO.RiskItemVO> risks = new ArrayList<GeneratePreviewVO.RiskItemVO>();
        for (OmissionRuleVO rule : rules) {
            if (!ruleMatches(rule, trip, days, activities)) {
                continue;
            }
            String name = rule.getRequiredItemName() == null ? "" : rule.getRequiredItemName().trim();
            String category = rule.getRequiredCategory() == null ? "" : rule.getRequiredCategory().trim();
            if (name.isEmpty() || category.isEmpty()) {
                continue;
            }
            String key = UserItemService.dedupeKey(name, category);
            if (hasKeys != null && hasKeys.contains(key)) {
                continue;
            }
            risks.add(toRiskItem(rule, name, category));
        }
        Collections.sort(risks, new Comparator<GeneratePreviewVO.RiskItemVO>() {
            @Override
            public int compare(GeneratePreviewVO.RiskItemVO a, GeneratePreviewVO.RiskItemVO b) {
                int sa = "HIGH".equals(a.getSeverity()) ? 0 : 1;
                int sb = "HIGH".equals(b.getSeverity()) ? 0 : 1;
                if (sa != sb) {
                    return Integer.compare(sa, sb);
                }
                long ia = a.getRuleId() == null ? Long.MAX_VALUE : a.getRuleId();
                long ib = b.getRuleId() == null ? Long.MAX_VALUE : b.getRuleId();
                return Long.compare(ia, ib);
            }
        });
        return risks;
    }

    /**
     * 勾选变化后重新检测：以清单已有项 + 请求里仍勾选的预览项作为“已带”集合。
     * 不落库、不修改任何数据。
     */
    public List<GeneratePreviewVO.RiskItemVO> check(Long tripId, Long userId, OmissionCheckRequest request) {
        Trip trip = guard.requireTrip(tripId, userId);
        int days = requireDays(trip);
        List<String> activities = TagUtil.split(trip.getActivities());
        Set<String> hasKeys = existingKeys(trip.getId());
        if (request != null && request.getItems() != null) {
            for (OmissionCheckRequest.ItemRef ref : request.getItems()) {
                if (ref == null) {
                    continue;
                }
                String name = ref.getName() == null ? "" : ref.getName().trim();
                String category = ref.getCategory() == null ? "" : ref.getCategory().trim();
                if (!name.isEmpty() && !category.isEmpty()) {
                    hasKeys.add(UserItemService.dedupeKey(name, category));
                }
            }
        }
        return evaluate(trip, days, activities, hasKeys);
    }

    /**
     * 一键补充：用户确认的 ruleIds 或 riskItems 写入 trip_item（source=OMISSION）。
     * 规则必须是启用且匹配本次行程的；物品已存在时跳过（去重），不重复写入。
     */
    @Transactional
    public OmissionApplyVO apply(Long tripId, Long userId, ApplyOmissionRequest request) {
        Trip trip = guard.requireTrip(tripId, userId);
        guard.requireEditable(trip);
        int days = requireDays(trip);
        List<String> activities = TagUtil.split(trip.getActivities());

        Set<Long> ruleIds = new LinkedHashSet<Long>();
        if (request != null && request.getRuleIds() != null) {
            for (Long id : request.getRuleIds()) {
                if (id != null) {
                    ruleIds.add(id);
                }
            }
        }
        if (request != null && request.getRiskItems() != null) {
            for (ApplyOmissionRequest.RiskRef ref : request.getRiskItems()) {
                if (ref == null) {
                    continue;
                }
                if (ref.getRuleId() == null) {
                    throw new BizException(400, "遗漏项缺少规则编号，无法补充");
                }
                ruleIds.add(ref.getRuleId());
            }
        }
        if (ruleIds.isEmpty()) {
            throw new BizException(400, "请选择要补充的遗漏项");
        }
        if (ruleIds.size() > MAX_APPLY_RULES) {
            throw new BizException(400, "一次最多补充 " + MAX_APPLY_RULES + " 项遗漏物品");
        }

        int created = 0;
        int skipped = 0;
        List<Long> appliedRuleIds = new ArrayList<Long>();
        List<OmissionApplyVO.AppliedItem> appliedItems = new ArrayList<OmissionApplyVO.AppliedItem>();
        for (Long ruleId : ruleIds) {
            OmissionRuleVO rule = omissionRuleMapper.findById(ruleId);
            if (rule == null) {
                throw new BizException(404, "遗漏规则不存在");
            }
            if (!Boolean.TRUE.equals(rule.getEnabled())) {
                throw new BizException(400, "遗漏规则已停用");
            }
            if (!ruleMatches(rule, trip, days, activities)) {
                throw new BizException(400, "该遗漏规则不适用于本次行程");
            }
            String name = rule.getRequiredItemName().trim();
            String category = rule.getRequiredCategory().trim();
            Item lib = resolveLibraryItem(name, category);
            Long itemId = lib == null ? null : lib.getId();
            BigDecimal weight = lib == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                    : WeightUtil.scale2(lib.getDefaultWeight());

            TripItem existing = tripItemMapper.findByTripAndNameAndCategory(tripId, name, category);
            if (existing == null && itemId != null) {
                existing = tripItemMapper.findByTripAndItemId(tripId, itemId);
            }
            boolean isCreated = false;
            if (existing != null) {
                skipped++;
            } else {
                TripItem entity = new TripItem();
                entity.setTripId(tripId);
                entity.setItemId(itemId);
                entity.setName(name);
                entity.setCategory(category);
                entity.setQuantity(1);
                entity.setWeight(weight);
                entity.setPacked(0);
                entity.setSource("OMISSION");
                entity.setParentItemId(null);
                entity.setParentName("");
                entity.setUsedFlag(0);
                entity.setNote("");
                tripItemMapper.insert(entity);
                created++;
                isCreated = true;
            }
            appliedRuleIds.add(ruleId);
            OmissionApplyVO.AppliedItem applied = new OmissionApplyVO.AppliedItem();
            applied.setRuleId(ruleId);
            applied.setItemName(name);
            applied.setCategory(category);
            applied.setCreated(isCreated);
            appliedItems.add(applied);
        }

        OmissionApplyVO result = new OmissionApplyVO();
        result.setCreatedCount(created);
        result.setSkippedCount(skipped);
        result.setTotalRequested(ruleIds.size());
        result.setAppliedRuleIds(appliedRuleIds);
        result.setAppliedItems(appliedItems);
        return result;
    }

    /** 匹配规则条件：未填写的条件视为不限；填写的条件需全部满足 */
    public boolean ruleMatches(OmissionRuleVO rule, Trip trip, int days, List<String> activities) {
        String transport = trim(rule.getTransport());
        if (!transport.isEmpty()) {
            String tripTransport = trip.getTransport() == null ? "" : trip.getTransport().trim();
            if (!transport.equalsIgnoreCase(tripTransport)) {
                return false;
            }
        }
        if (rule.getMinDays() != null && days < rule.getMinDays()) {
            return false;
        }
        if (rule.getMaxDays() != null && days > rule.getMaxDays()) {
            return false;
        }
        String activityTag = trim(rule.getActivityTag());
        if (!activityTag.isEmpty()) {
            List<String> tags = TagUtil.split(activityTag);
            boolean hit = false;
            if (activities != null) {
                for (String tag : tags) {
                    if (activities.contains(tag)) {
                        hit = true;
                        break;
                    }
                }
            }
            if (!hit) {
                return false;
            }
        }
        String destinationType = trim(rule.getDestinationType());
        if (!destinationType.isEmpty()) {
            String tripType = trip.getDestinationType() == null ? "" : trip.getDestinationType().trim();
            if (!destinationType.equals(tripType)) {
                return false;
            }
        }
        return true;
    }

    private GeneratePreviewVO.RiskItemVO toRiskItem(OmissionRuleVO rule, String name, String category) {
        Item lib = resolveLibraryItem(name, category);
        GeneratePreviewVO.RiskItemVO vo = new GeneratePreviewVO.RiskItemVO();
        vo.setRuleId(rule.getId());
        vo.setRuleName(rule.getName());
        vo.setItemName(name);
        vo.setCategory(category);
        String severity = rule.getSeverity() == null ? "" : rule.getSeverity().trim().toUpperCase();
        vo.setSeverity("HIGH".equals(severity) ? "HIGH" : "MEDIUM");
        vo.setMessage(rule.getMessage() == null ? "" : rule.getMessage().trim());
        vo.setMatchedText(describeConditions(rule));
        if (lib != null) {
            vo.setItemId(lib.getId());
            vo.setWeight(WeightUtil.scale2(lib.getDefaultWeight()));
        } else {
            vo.setWeight(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        return vo;
    }

    private String describeConditions(OmissionRuleVO rule) {
        List<String> parts = new ArrayList<String>();
        String transport = trim(rule.getTransport());
        if (!transport.isEmpty()) {
            parts.add("交通：" + transport);
        }
        if (rule.getMinDays() != null && rule.getMaxDays() != null) {
            parts.add("天数：" + rule.getMinDays() + "~" + rule.getMaxDays() + " 天");
        } else if (rule.getMinDays() != null) {
            parts.add("天数：" + rule.getMinDays() + " 天及以上");
        } else if (rule.getMaxDays() != null) {
            parts.add("天数：" + rule.getMaxDays() + " 天以内");
        }
        String activity = trim(rule.getActivityTag());
        if (!activity.isEmpty()) {
            parts.add("活动：" + activity);
        }
        String destinationType = trim(rule.getDestinationType());
        if (!destinationType.isEmpty()) {
            parts.add("目的地类型：" + destinationType);
        }
        return parts.isEmpty() ? "适用于所有行程" : String.join("；", parts);
    }

    private Set<String> existingKeys(Long tripId) {
        Set<String> keys = new HashSet<String>();
        List<TripItemVO> existing = tripItemMapper.selectVOByTrip(tripId, null, null, null, null);
        for (TripItemVO item : existing) {
            keys.add(UserItemService.dedupeKey(item.getName(), item.getCategory()));
        }
        return keys;
    }

    private Item resolveLibraryItem(String name, String category) {
        Item lib = itemMapper.findByName(name);
        if (lib == null || !Integer.valueOf(1).equals(lib.getIsPublic())) {
            return null;
        }
        if (lib.getCategoryName() == null || !lib.getCategoryName().trim().equals(category)) {
            return null;
        }
        return lib;
    }

    private int requireDays(Trip trip) {
        if (trip.getStartDate() == null || trip.getEndDate() == null) {
            throw new BizException(400, "请先补充出发和返程日期，再检测遗漏项或补充物品");
        }
        long days = ChronoUnit.DAYS.between(trip.getStartDate(), trip.getEndDate()) + 1;
        return (int) Math.max(days, 1);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
