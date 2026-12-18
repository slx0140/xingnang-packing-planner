package com.xingnang.service;

import com.xingnang.dto.PreviewBatchRequest;
import com.xingnang.dto.TripItemAddRequest;
import com.xingnang.dto.TripItemUpdateRequest;
import com.xingnang.entity.Category;
import com.xingnang.entity.Item;
import com.xingnang.entity.Template;
import com.xingnang.entity.TemplateItem;
import com.xingnang.entity.Trip;
import com.xingnang.entity.TripItem;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.CategoryMapper;
import com.xingnang.mapper.ItemMapper;
import com.xingnang.mapper.TemplateItemMapper;
import com.xingnang.mapper.TemplateMapper;
import com.xingnang.mapper.TripItemMapper;
import com.xingnang.mapper.TripMapper;
import com.xingnang.util.WeightUtil;
import com.xingnang.vo.BatchResultVO;
import com.xingnang.vo.CategoryWeightVO;
import com.xingnang.vo.TripItemVO;
import com.xingnang.vo.TripSummaryVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class TripItemService {

    @Autowired
    private TripGuard guard;

    @Autowired
    private TripItemMapper tripItemMapper;

    @Autowired
    private TripMapper tripMapper;

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    @Autowired
    private TemplateMapper templateMapper;

    @Autowired
    private TemplateItemMapper templateItemMapper;

    public List<TripItemVO> list(Long tripId, Long userId, String category, Boolean packed,
                                 Boolean essential, String keyword) {
        guard.requireTrip(tripId, userId);
        return tripItemMapper.selectVOByTrip(tripId, trimToNull(category), packed, essential, trimToNull(keyword));
    }

    @Transactional
    public TripItemVO add(Long tripId, Long userId, TripItemAddRequest request) {
        Trip trip = guard.requireTrip(tripId, userId);
        guard.requireEditable(trip);
        int quantity = request.getQuantity() == null ? 1 : request.getQuantity();
        if (quantity < 1 || quantity > 99) {
            throw new BizException(400, "数量需在 1 到 99 之间");
        }
        String note = request.getNote() == null ? "" : request.getNote().trim();

        Long itemId = request.getItemId();
        String name;
        String category;
        BigDecimal weight;
        TripItem existing;
        if (itemId != null) {
            Item lib = requirePublicItem(itemId);
            name = lib.getName();
            category = lib.getCategoryName();
            weight = lib.getDefaultWeight();
            existing = tripItemMapper.findByTripAndItemId(tripId, itemId);
        } else {
            name = trimToNull(request.getName());
            category = trimToNull(request.getCategory());
            if (name == null) {
                throw new BizException(400, "请填写物品名称");
            }
            if (name.length() > 30) {
                throw new BizException(400, "物品名称不能超过 30 个字");
            }
            if (category == null) {
                throw new BizException(400, "请选择物品分类");
            }
            requireCategory(category);
            if (request.getWeight() == null) {
                throw new BizException(400, "自定义物品必须填写单件重量");
            }
            weight = request.getWeight().setScale(2, RoundingMode.HALF_UP);
            if (weight.compareTo(new BigDecimal("0.01")) < 0 || weight.compareTo(new BigDecimal("20")) > 0) {
                throw new BizException(400, "单件重量需在 0.01kg 到 20kg 之间");
            }
            existing = tripItemMapper.findByTripAndNameAndCategory(tripId, name, category);
        }

        if (existing != null) {
            if (!Boolean.TRUE.equals(request.getMerge())) {
                TripItemVO existingVO = tripItemMapper.selectVOById(existing.getId());
                throw new BizException(409, "清单中已有「" + existing.getName() + "」", existingVO);
            }
            int mergedQuantity = existing.getQuantity() + quantity;
            if (mergedQuantity > 99) {
                throw new BizException(400, "合并后数量不能超过 99 件");
            }
            TripItem patch = new TripItem();
            patch.setId(existing.getId());
            patch.setQuantity(mergedQuantity);
            if (note.length() > 0 && (existing.getNote() == null || existing.getNote().trim().length() == 0)) {
                patch.setNote(note);
            }
            tripItemMapper.update(patch);
            return tripItemMapper.selectVOById(existing.getId());
        }

        TripItem entity = new TripItem();
        entity.setTripId(tripId);
        entity.setItemId(itemId);
        entity.setName(name);
        entity.setCategory(category);
        entity.setQuantity(quantity);
        entity.setWeight(weight);
        entity.setPacked(0);
        entity.setSource("MANUAL");
        entity.setParentItemId(null);
        entity.setParentName("");
        entity.setUsedFlag(1);
        entity.setNote(note);
        tripItemMapper.insert(entity);
        return tripItemMapper.selectVOById(entity.getId());
    }

    @Transactional
    public TripItemVO update(Long itemId, Long userId, TripItemUpdateRequest request) {
        TripItem item = guard.requireItem(itemId, userId);
        Trip trip = guard.requireTrip(item.getTripId(), userId);
        guard.requireEditable(trip);

        if (request.getQuantity() == null && request.getWeight() == null
                && request.getPacked() == null && request.getNote() == null) {
            return tripItemMapper.selectVOById(itemId);
        }
        TripItem patch = new TripItem();
        patch.setId(itemId);
        if (request.getQuantity() != null) {
            if (request.getQuantity() < 1 || request.getQuantity() > 99) {
                throw new BizException(400, "数量需在 1 到 99 之间");
            }
            patch.setQuantity(request.getQuantity());
        }
        if (request.getWeight() != null) {
            BigDecimal weight = request.getWeight().setScale(2, RoundingMode.HALF_UP);
            if (weight.compareTo(new BigDecimal("0.01")) < 0 || weight.compareTo(new BigDecimal("20")) > 0) {
                throw new BizException(400, "单件重量需在 0.01kg 到 20kg 之间");
            }
            patch.setWeight(weight);
        }
        if (request.getPacked() != null) {
            patch.setPacked(request.getPacked() ? 1 : 0);
        }
        if (request.getNote() != null) {
            patch.setNote(request.getNote().trim());
        }
        tripItemMapper.update(patch);

        // 首次勾选打包时，规划中的旅行自动进入打包中
        if (Boolean.TRUE.equals(request.getPacked()) && "PLANNING".equals(trip.getStatus())) {
            tripMapper.updateStatus(trip.getId(), "PACKING");
        }
        return tripItemMapper.selectVOById(itemId);
    }

    @Transactional
    public void delete(Long itemId, Long userId) {
        TripItem item = guard.requireItem(itemId, userId);
        Trip trip = guard.requireTrip(item.getTripId(), userId);
        guard.requireEditable(trip);
        tripItemMapper.deleteById(itemId);
    }

    @Transactional
    public BatchResultVO batchAdd(Long tripId, Long userId, List<PreviewBatchRequest.BatchItem> items) {
        Trip trip = guard.requireTrip(tripId, userId);
        guard.requireEditable(trip);
        if (items == null || items.isEmpty()) {
            throw new BizException(400, "请至少选择一项要加入清单的物品");
        }
        int created = 0;
        int merged = 0;
        for (PreviewBatchRequest.BatchItem req : items) {
            if (req.getQuantity() == null || req.getQuantity() < 1 || req.getQuantity() > 99) {
                throw new BizException(400, "物品数量需在 1 到 99 之间");
            }
            String source = normalizeSource(req.getSource());
            Long itemId = req.getItemId();
            String name;
            String category;
            BigDecimal weight;
            if (itemId != null) {
                Item lib = requirePublicItem(itemId);
                name = lib.getName();
                category = lib.getCategoryName();
                if ("USER_DEFAULT".equals(source)) {
                    // 个人必带关联了公共物品库时，仍保留用户在“我的必带物品”里设置的重量
                    weight = parseWeight(req.getWeight(), "请填写单件重量");
                } else {
                    weight = lib.getDefaultWeight();
                }
            } else {
                name = trimToNull(req.getName());
                category = trimToNull(req.getCategory());
                if (name == null) {
                    throw new BizException(400, "请填写物品名称");
                }
                if (name.length() > 30) {
                    throw new BizException(400, "物品名称不能超过 30 个字");
                }
                if (category == null) {
                    throw new BizException(400, "请选择物品分类");
                }
                requireCategory(category);
                weight = parseWeight(req.getWeight(), "自定义物品必须填写单件重量");
            }
            String note = req.getNote() == null ? "" : req.getNote().trim();
            if (note.length() > 120) {
                note = note.substring(0, 120);
            }
            TripItem existing = itemId != null
                    ? tripItemMapper.findByTripAndItemId(tripId, itemId)
                    : tripItemMapper.findByTripAndNameAndCategory(tripId, name, category);
            if (existing != null) {
                int mergedQuantity = existing.getQuantity() + req.getQuantity();
                if (mergedQuantity > 99) {
                    throw new BizException(400, "「" + name + "」合并后数量将超过 99 件，请调整数量");
                }
                TripItem patch = new TripItem();
                patch.setId(existing.getId());
                patch.setQuantity(mergedQuantity);
                if (note.length() > 0 && (existing.getNote() == null || existing.getNote().trim().length() == 0)) {
                    patch.setNote(note);
                }
                tripItemMapper.update(patch);
                merged++;
            } else {
                TripItem entity = new TripItem();
                entity.setTripId(tripId);
                entity.setItemId(itemId);
                entity.setName(name);
                entity.setCategory(category);
                entity.setQuantity(req.getQuantity());
                entity.setWeight(weight);
                entity.setPacked(0);
                entity.setSource(source);
                if ("DEPENDENCY".equals(source)) {
                    entity.setParentItemId(req.getParentItemId());
                    String parentName = req.getParentName() == null ? "" : req.getParentName().trim();
                    entity.setParentName(parentName.length() > 60 ? parentName.substring(0, 60) : parentName);
                } else {
                    entity.setParentItemId(null);
                    entity.setParentName("");
                }
                // 批量保存按约定写入 packed=0、used_flag=0；行程结束进入复盘时统一重置为全部已使用
                entity.setUsedFlag(0);
                entity.setNote(note);
                tripItemMapper.insert(entity);
                created++;
            }
        }
        BatchResultVO result = new BatchResultVO();
        result.setCreatedCount(created);
        result.setMergedCount(merged);
        result.setTotalChanged(created + merged);
        return result;
    }

    @Transactional
    public BatchResultVO applyTemplate(Long tripId, Long userId, Long templateId) {
        Trip trip = guard.requireTrip(tripId, userId);
        guard.requireEditable(trip);
        Template template = templateMapper.findById(templateId);
        if (template == null) {
            throw new BizException(404, "模板不存在或已被删除");
        }
        if (!template.getUserId().equals(userId) && !Integer.valueOf(1).equals(template.getIsPublic())) {
            throw new BizException(403, "无权使用该模板");
        }
        List<TemplateItem> templateItems = templateItemMapper.selectByTemplateId(templateId);
        if (templateItems.isEmpty()) {
            throw new BizException(400, "该模板里还没有物品");
        }
        int created = 0;
        int merged = 0;
        for (TemplateItem tplItem : templateItems) {
            int qty = tplItem.getQuantity() == null ? 1 : tplItem.getQuantity();
            if (qty < 1 || qty > 99) {
                qty = 1;
            }
            TripItem existing = tplItem.getItemId() != null
                    ? tripItemMapper.findByTripAndItemId(tripId, tplItem.getItemId())
                    : tripItemMapper.findByTripAndNameAndCategory(tripId, tplItem.getName(), tplItem.getCategory());
            if (existing != null) {
                int mergedQuantity = existing.getQuantity() + qty;
                if (mergedQuantity > 99) {
                    throw new BizException(400, "「" + tplItem.getName() + "」合并后数量将超过 99 件，请调整模板数量");
                }
                TripItem patch = new TripItem();
                patch.setId(existing.getId());
                patch.setQuantity(mergedQuantity);
                tripItemMapper.update(patch);
                merged++;
            } else {
                TripItem entity = new TripItem();
                entity.setTripId(tripId);
                entity.setItemId(tplItem.getItemId());
                entity.setName(tplItem.getName());
                entity.setCategory(tplItem.getCategory());
                entity.setQuantity(qty);
                entity.setWeight(tplItem.getWeight());
                entity.setPacked(0);
                entity.setSource("TEMPLATE");
                entity.setParentItemId(null);
                entity.setParentName("");
                // 与批量保存 / 复制旅行统一：新加入清单项 used_flag=0，行程结束进入复盘时统一重置
                entity.setUsedFlag(0);
                entity.setNote("");
                tripItemMapper.insert(entity);
                created++;
            }
        }
        BatchResultVO result = new BatchResultVO();
        result.setCreatedCount(created);
        result.setMergedCount(merged);
        result.setTotalChanged(created + merged);
        return result;
    }

    @Transactional
    public TripItemVO markUsed(Long itemId, Long userId, boolean used) {
        TripItem item = guard.requireItem(itemId, userId);
        Trip trip = guard.requireTrip(item.getTripId(), userId);
        if (!"COMPLETED".equals(trip.getStatus())) {
            throw new BizException(400, "请先结束行程，再进行复盘标记");
        }
        tripItemMapper.updateUsedFlag(itemId, used ? 1 : 0);
        return tripItemMapper.selectVOById(itemId);
    }

    public TripSummaryVO getSummary(Long tripId, Long userId) {
        Trip trip = guard.requireTrip(tripId, userId);
        return buildSummary(trip);
    }

    public TripSummaryVO buildSummary(Trip trip) {
        TripSummaryVO summary = tripItemMapper.selectSummary(trip.getId());
        if (summary == null) {
            summary = new TripSummaryVO();
        }
        int totalCount = summary.getTotalCount() == null ? 0 : summary.getTotalCount();
        int packedCount = summary.getPackedCount() == null ? 0 : summary.getPackedCount();
        int essentialCount = summary.getEssentialCount() == null ? 0 : summary.getEssentialCount();
        int essentialUnpacked = summary.getEssentialUnpackedCount() == null ? 0 : summary.getEssentialUnpackedCount();
        BigDecimal totalWeight = WeightUtil.scale2(summary.getTotalWeight());
        BigDecimal budget = WeightUtil.scale2(trip.getBudgetWeight());
        BigDecimal remaining = budget.subtract(totalWeight);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal overAmount = totalWeight.subtract(budget);
        boolean overweight = overAmount.compareTo(BigDecimal.ZERO) > 0;
        if (!overweight) {
            overAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            overAmount = overAmount.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal weightPercent = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        if (budget.compareTo(BigDecimal.ZERO) > 0) {
            weightPercent = totalWeight.multiply(BigDecimal.valueOf(100))
                    .divide(budget, 1, RoundingMode.HALF_UP);
        }
        int progress = totalCount == 0 ? 0 : (int) Math.round(packedCount * 100.0 / totalCount);

        summary.setTripId(trip.getId());
        summary.setTotalCount(totalCount);
        summary.setPackedCount(packedCount);
        summary.setUnpackedCount(Math.max(totalCount - packedCount, 0));
        summary.setEssentialCount(essentialCount);
        summary.setEssentialUnpackedCount(essentialUnpacked);
        summary.setEssentialUnpackedNames(tripItemMapper.selectEssentialUnpackedNames(trip.getId()));
        summary.setTotalWeight(totalWeight);
        summary.setBudgetWeight(budget);
        summary.setRemainingWeight(remaining);
        summary.setOverweight(overweight);
        summary.setOverweightAmount(overweight ? overAmount : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        summary.setWeightPercent(weightPercent);
        summary.setProgress(progress);

        // 分类重量列表：后端统一按 weight × quantity 汇总，前端只展示
        List<CategoryWeightVO> categoryWeights = tripItemMapper.selectCategoryWeights(trip.getId());
        String heaviestCategory = null;
        BigDecimal heaviestWeight = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal heaviestPercent = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        for (int i = 0; i < categoryWeights.size(); i++) {
            CategoryWeightVO cw = categoryWeights.get(i);
            BigDecimal weight = WeightUtil.scale2(cw.getWeight());
            cw.setWeight(weight);
            cw.setItemCount(cw.getItemCount() == null ? 0 : cw.getItemCount());
            cw.setQuantity(cw.getQuantity() == null ? 0 : cw.getQuantity());
            BigDecimal percent = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
            if (totalWeight.compareTo(BigDecimal.ZERO) > 0) {
                percent = weight.multiply(BigDecimal.valueOf(100)).divide(totalWeight, 1, RoundingMode.HALF_UP);
            }
            cw.setPercent(percent);
            boolean heaviest = i == 0 && weight.compareTo(BigDecimal.ZERO) > 0;
            cw.setHeaviest(heaviest);
            if (heaviest) {
                heaviestCategory = cw.getCategory();
                heaviestWeight = weight;
                heaviestPercent = percent;
            }
        }
        summary.setCategoryWeights(categoryWeights);
        summary.setHeaviestCategory(heaviestCategory);
        summary.setHeaviestCategoryWeight(heaviestWeight);
        summary.setHeaviestCategoryPercent(heaviestPercent);

        boolean completed = "COMPLETED".equals(trip.getStatus());
        summary.setUnusedCount(completed && summary.getUnusedCount() != null ? summary.getUnusedCount() : 0);
        summary.setUnusedWeight(completed ? WeightUtil.scale2(summary.getUnusedWeight())
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        return summary;
    }

    private Item requirePublicItem(Long itemId) {
        Item lib = itemMapper.findById(itemId);
        if (lib == null || !Integer.valueOf(1).equals(lib.getIsPublic())) {
            throw new BizException(404, "物品不存在或已下架");
        }
        return lib;
    }

    private void requireCategory(String categoryName) {
        for (Category category : categoryMapper.findAll()) {
            if (category.getName().equals(categoryName)) {
                return;
            }
        }
        throw new BizException(400, "所选物品分类不存在");
    }

    private String normalizeSource(String source) {
        if (source == null) {
            return "RULE";
        }
        String value = source.trim().toUpperCase();
        if ("RULE".equals(value) || "TEMPLATE".equals(value) || "MANUAL".equals(value)
                || "USER_DEFAULT".equals(value) || "DEPENDENCY".equals(value) || "OMISSION".equals(value)) {
            return value;
        }
        return "RULE";
    }

    private BigDecimal parseWeight(BigDecimal raw, String missingMessage) {
        if (raw == null) {
            throw new BizException(400, missingMessage);
        }
        BigDecimal weight = raw.setScale(2, RoundingMode.HALF_UP);
        if (weight.compareTo(new BigDecimal("0.01")) < 0 || weight.compareTo(new BigDecimal("20")) > 0) {
            throw new BizException(400, "单件重量需在 0.01kg 到 20kg 之间");
        }
        return weight;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}
