package com.xingnang.service;

import com.xingnang.entity.Item;
import com.xingnang.entity.Trip;
import com.xingnang.entity.TripItem;
import com.xingnang.entity.UserItem;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.ItemMapper;
import com.xingnang.mapper.TripItemMapper;
import com.xingnang.mapper.TripMapper;
import com.xingnang.mapper.UserItemMapper;
import com.xingnang.util.TagUtil;
import com.xingnang.util.WeightUtil;
import com.xingnang.vo.GeneratePreviewVO;
import com.xingnang.vo.ItemDependencyVO;
import com.xingnang.vo.TripItemVO;
import com.xingnang.vo.WeatherVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 规则引擎：只生成“预览”，不直接保存清单项。
 * 规则顺序：我的必带物品（个人设置优先）→ 公共物品库匹配（必需品 + 季节 ∩ 活动 + 天数数量）
 * → 按 name+category 去重（用户必带优先）→ 天气调整（实时或降级）→ 复盘降权。
 */
@Service
public class RuleEngineService {

    private static final Set<String> WEATHER_SENSITIVE = new HashSet<String>(
            Arrays.asList("保暖外套", "保暖内衣"));
    /** 套装依赖最大展开深度（根物品本身为 0 层，最多再展开 5 层） */
    private static final int MAX_DEPENDENCY_DEPTH = 5;

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private TripItemMapper tripItemMapper;

    @Autowired
    private TripMapper tripMapper;

    @Autowired
    private UserItemMapper userItemMapper;

    @Autowired
    private WeatherService weatherService;

    @Autowired
    private DependencyService dependencyService;

    @Autowired
    private OmissionService omissionService;

    public GeneratePreviewVO generate(Trip trip, Long userId) {
        if (trip.getStartDate() == null || trip.getEndDate() == null) {
            throw new BizException(400, "请先补充出发和返程日期，再生成清单");
        }
        int days = (int) ChronoUnit.DAYS.between(trip.getStartDate(), trip.getEndDate()) + 1;
        if (days < 1) {
            days = 1;
        }
        List<String> seasons = TagUtil.seasonsOf(trip.getStartDate(), trip.getEndDate());
        List<String> activities = TagUtil.split(trip.getActivities());

        WeatherVO weather = weatherService.resolve(trip);
        boolean live = Boolean.TRUE.equals(weather.getLive());
        String storedTemp = live ? weather.getTempMin() + "~" + weather.getTempMax() + "℃" : null;
        tripMapper.updateWeather(trip.getId(), live ? weather.getText() : null, storedTemp);

        List<TripItemVO> existingItems = tripItemMapper.selectVOByTrip(trip.getId(), null, null, null, null);
        Map<Long, TripItemVO> existingByItemId = new HashMap<Long, TripItemVO>();
        Map<String, TripItemVO> existingByName = new HashMap<String, TripItemVO>();
        BigDecimal existingWeight = BigDecimal.ZERO;
        for (TripItemVO item : existingItems) {
            if (item.getItemId() != null) {
                existingByItemId.put(item.getItemId(), item);
            }
            existingByName.put(nameKey(item.getName(), item.getCategory()), item);
            existingWeight = existingWeight.add(WeightUtil.multiply(item.getWeight(), item.getQuantity()));
        }
        existingWeight = WeightUtil.scale2(existingWeight);

        Map<String, HistoryStat> history = loadHistory(userId, activities);

        List<Item> library = itemMapper.selectAllPublic();
        Map<String, Item> libraryByName = new LinkedHashMap<String, Item>();
        Map<String, Item> libraryByKey = new HashMap<String, Item>();
        Map<String, Integer> categoryOrder = new HashMap<String, Integer>();
        for (Item item : library) {
            libraryByName.put(item.getName(), item);
            libraryByKey.put(UserItemService.dedupeKey(item.getName(), item.getCategoryName()), item);
            if (item.getCategorySort() != null) {
                categoryOrder.put(item.getCategoryName(), item.getCategorySort());
            }
        }

        List<Candidate> candidates = new ArrayList<Candidate>();

        // 0. 我的必带物品：当前用户 启用中 且 设为“默认带入”的记录优先进入预览
        List<UserItem> personalItems = userItemMapper.selectAutoInclude(userId);
        Set<String> userKeys = new HashSet<String>();
        // 已停用的个人必带：记录保留，但新清单不再自动带入（同名同分类公共规则也不再推荐）
        Set<String> disabledUserKeys = new HashSet<String>();
        for (UserItem own : userItemMapper.selectByUser(userId, null, null)) {
            if (Integer.valueOf(1).equals(own.getEnabled())) {
                continue;
            }
            String ownName = own.getName() == null ? "" : own.getName().trim();
            String ownCategory = own.getCategory() == null ? "" : own.getCategory().trim();
            if (!ownName.isEmpty() && !ownCategory.isEmpty()) {
                disabledUserKeys.add(UserItemService.dedupeKey(ownName, ownCategory));
            }
        }
        int userDefaultCount = 0;
        int userOverriddenCount = 0;
        int userDisabledSkipped = 0;
        for (UserItem personal : personalItems) {
            String personalName = personal.getName() == null ? "" : personal.getName().trim();
            String personalCategory = personal.getCategory() == null ? "" : personal.getCategory().trim();
            if (personalName.isEmpty() || personalCategory.isEmpty()) {
                continue;
            }
            String personalKey = UserItemService.dedupeKey(personalName, personalCategory);
            if (!userKeys.add(personalKey)) {
                continue;
            }
            // 同名同分类可关联公共物品库的 item_id；自定义物品保持 itemId 为空
            Item matched = libraryByKey.get(personalKey);
            Candidate c = new Candidate();
            c.itemId = matched == null ? null : matched.getId();
            c.name = personalName;
            c.category = personalCategory;
            Integer categorySort = categoryOrder.get(personalCategory);
            c.categorySort = categorySort == null ? 99 : categorySort;
            int personalQty = personal.getDefaultQuantity() == null ? 1 : personal.getDefaultQuantity();
            c.quantity = Math.max(1, Math.min(99, personalQty));
            c.weight = WeightUtil.scale2(personal.getDefaultWeight());
            c.essential = true;
            c.reason = "我的必带物品，生成清单时默认带入";
            c.source = "USER_DEFAULT";
            c.note = personal.getNote() == null ? "" : personal.getNote().trim();
            candidates.add(c);
            userDefaultCount++;
        }

        // 1. 公共物品库匹配：必需品始终纳入；非必需品要求季节与活动同时匹配；同名同分类已被个人必带覆盖则跳过
        for (Item item : library) {
            boolean essential = Integer.valueOf(1).equals(item.getEssential());
            boolean seasonMatch = TagUtil.matches(item.getSeasonTags(), seasons);
            boolean activityMatch = TagUtil.matches(item.getActivityTags(), activities);
            if (!essential && !(seasonMatch && activityMatch)) {
                continue;
            }
            // 实时天气可用时，温度类衣物不再只按月份判断，交给天气规则决定
            if (live && WEATHER_SENSITIVE.contains(item.getName())) {
                if ("保暖外套".equals(item.getName()) && weather.getTempMax() != null && weather.getTempMax() > 15) {
                    continue;
                }
                if ("保暖内衣".equals(item.getName()) && weather.getTempMin() != null && weather.getTempMin() > 10) {
                    continue;
                }
            }
            String publicKey = UserItemService.dedupeKey(item.getName(), item.getCategoryName());
            if (disabledUserKeys.contains(publicKey)) {
                // 用户主动停用了这件个人必带，公共规则也不再把它带回新清单
                userDisabledSkipped++;
                continue;
            }
            if (userKeys.contains(publicKey)) {
                userOverriddenCount++;
                continue;
            }
            int quantity = quantityFor(item.getName(), days);
            Candidate c = new Candidate();
            c.itemId = item.getId();
            c.name = item.getName();
            c.category = item.getCategoryName();
            c.categorySort = item.getCategorySort() == null ? 99 : item.getCategorySort();
            c.quantity = quantity;
            c.weight = WeightUtil.scale2(item.getDefaultWeight());
            c.essential = essential;
            c.reason = buildReason(item, essential, seasons, activities, days, quantity);
            c.source = "RULE";
            candidates.add(c);
        }

        // 2. 天气驱动调整（仅实时天气可用时；失败时完全按季节规则）
        if (live) {
            applyWeatherRules(candidates, libraryByName, categoryOrder, weather, activities);
        }
        // 天气追加项同样遵守“已停用的个人必带不带入新清单”
        if (!disabledUserKeys.isEmpty()) {
            java.util.Iterator<Candidate> it = candidates.iterator();
            while (it.hasNext()) {
                Candidate c = it.next();
                if (disabledUserKeys.contains(UserItemService.dedupeKey(c.name, c.category))) {
                    it.remove();
                    userDisabledSkipped++;
                }
            }
        }

        // 2.5 套装依赖：在 USER_DEFAULT + RULE（含天气调整）去重完成后，递归展开 enabled 的依赖
        expandDependencies(candidates, trip, activities);

        // 3. 与现有清单比对，并应用复盘降权
        for (Candidate c : candidates) {
            TripItemVO existing = c.itemId != null
                    ? existingByItemId.get(c.itemId)
                    : existingByName.get(nameKey(c.name, c.category));
            if (existing != null) {
                c.exists = true;
                c.existingQuantity = existing.getQuantity();
            }
            if (!c.essential && !"DEPENDENCY".equals(c.source)) {
                HistoryStat stat = history.get(historyKey(c.itemId, c.name, c.category));
                if (stat != null && stat.unused > 0) {
                    double total = stat.used + stat.unused;
                    double unusedRate = total > 0 ? stat.unused / total : 0;
                    if (unusedRate >= 0.5) {
                        c.downweighted = true;
                        double score = 1.0 - 0.5 * unusedRate - 0.1 * (stat.unused - 1);
                        score = Math.max(0.2, Math.min(0.9, score));
                        c.recommendScore = BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP).doubleValue();
                        c.historyTotal = (int) total;
                        c.historyUnused = stat.unused;
                    }
                }
            }
            if (c.recommendScore == null) {
                c.recommendScore = 1.0;
            }
            // 已存在或已降权的物品默认不勾选；必需品与套装依赖不参与降权
            // 套装依赖默认勾选状态跟随父物品：父物品被降权不勾选时，依赖项也不默认勾选
            if ("DEPENDENCY".equals(c.source)) {
                boolean parentOn = c.parentRef == null || c.parentRef.selected;
                c.selected = parentOn && !c.exists;
            } else {
                c.selected = !c.exists && !c.downweighted;
            }
        }

        Collections.sort(candidates, new Comparator<Candidate>() {
            @Override
            public int compare(Candidate a, Candidate b) {
                if (a.categorySort != b.categorySort) {
                    return Integer.compare(a.categorySort, b.categorySort);
                }
                if (a.downweighted != b.downweighted) {
                    return a.downweighted ? 1 : -1;
                }
                if (a.exists != b.exists) {
                    return a.exists ? 1 : -1;
                }
                return 0;
            }
        });

        List<GeneratePreviewVO.PreviewItemVO> items = new ArrayList<GeneratePreviewVO.PreviewItemVO>();
        int selectedCount = 0;
        int essentialCount = 0;
        int downweightedCount = 0;
        int existsCount = 0;
        int weatherDrivenCount = 0;
        int dependencyCount = 0;
        BigDecimal selectedWeight = BigDecimal.ZERO;
        int index = 0;
        for (Candidate c : candidates) {
            GeneratePreviewVO.PreviewItemVO vo = new GeneratePreviewVO.PreviewItemVO();
            vo.setKey((c.itemId != null ? "i" : "d") + index);
            vo.setItemId(c.itemId);
            vo.setName(c.name);
            vo.setCategory(c.category);
            vo.setQuantity(c.quantity);
            vo.setWeight(c.weight);
            vo.setEssential(c.essential);
            vo.setSelected(c.selected);
            vo.setReason(c.buildDisplayReason());
            vo.setDownweighted(c.downweighted);
            vo.setExists(c.exists);
            vo.setExistingQuantity(c.existingQuantity);
            vo.setRecommendScore(BigDecimal.valueOf(c.recommendScore));
            vo.setSource(c.source);
            vo.setNote(c.note == null ? "" : c.note);
            vo.setParentItemId(c.parentItemId);
            vo.setParentName(c.parentName == null ? "" : c.parentName);
            items.add(vo);
            index++;
            if ("DEPENDENCY".equals(c.source)) {
                dependencyCount++;
            }
            if (c.selected) {
                selectedCount++;
                selectedWeight = selectedWeight.add(WeightUtil.multiply(c.weight, c.quantity));
            }
            if (c.essential) {
                essentialCount++;
            }
            if (c.downweighted) {
                downweightedCount++;
            }
            if (c.exists) {
                existsCount++;
            }
            if (c.weatherDriven && c.selected) {
                weatherDrivenCount++;
            }
        }
        selectedWeight = WeightUtil.scale2(selectedWeight);

        // 2.6 高风险遗漏检测：以“已勾选的预览项 + 清单已有项”为已带集合，命中规则但未带时只提示
        Set<String> hasKeys = new HashSet<String>(existingByName.keySet());
        for (GeneratePreviewVO.PreviewItemVO vo : items) {
            if (Boolean.TRUE.equals(vo.getSelected())) {
                hasKeys.add(UserItemService.dedupeKey(vo.getName(), vo.getCategory()));
            }
        }
        List<GeneratePreviewVO.RiskItemVO> riskItems = omissionService.evaluate(trip, days, activities, hasKeys);

        BigDecimal budget = WeightUtil.scale2(trip.getBudgetWeight());
        BigDecimal projectedWeight = WeightUtil.scale2(existingWeight.add(selectedWeight));

        GeneratePreviewVO preview = new GeneratePreviewVO();
        preview.setTripId(trip.getId());
        preview.setTripTitle(trip.getTitle());
        preview.setDays(days);
        preview.setSeasons(seasons);
        preview.setActivities(activities);
        preview.setItems(items);
        preview.setTotalCount(items.size());
        preview.setSelectedCount(selectedCount);
        preview.setSelectedWeight(selectedWeight);
        preview.setExistingWeight(existingWeight);
        preview.setProjectedWeight(projectedWeight);
        preview.setBudgetWeight(budget);
        preview.setProjectedOverweight(projectedWeight.compareTo(budget) > 0);
        preview.setEssentialCount(essentialCount);
        preview.setDownweightedCount(downweightedCount);
        preview.setExistsCount(existsCount);
        preview.setUserDefaultCount(userDefaultCount);
        preview.setUserOverriddenCount(userOverriddenCount);
        preview.setDependencyCount(dependencyCount);
        preview.setRiskItems(riskItems);
        preview.setRiskCount(riskItems.size());
        preview.setWeatherSource(weather.getSource());
        preview.setWeatherMessage(weather.getMessage());
        preview.setWeatherText(live ? weather.getText() : null);
        preview.setWeatherTemp(storedTemp);
        preview.setTempMin(weather.getTempMin());
        preview.setTempMax(weather.getTempMax());
        preview.setRainy(weather.getRainy());

        List<String> notes = new ArrayList<String>();
        notes.add(days + " 天行程：上衣 " + days + " 件、下装 " + ((days + 1) / 2) + " 条、内衣 " + days
                + " 件、袜子 " + days + " 双，薄外套 1 件");
        notes.add("必需品与个人必带共 " + essentialCount + " 项始终推荐，不参与复盘降权");
        if (userDefaultCount > 0) {
            notes.add("已合并我的必带物品 " + userDefaultCount + " 件，个人设置优先"
                    + (userOverriddenCount > 0 ? "，替代 " + userOverriddenCount + " 条同名同分类的公共规则" : "")
                    + "；停用或关闭「默认带入」后不再自动带入新清单");
        }
        if (userDisabledSkipped > 0) {
            notes.add("「我的必带物品」中有 " + userDisabledSkipped
                    + " 项处于停用状态，本次未自动带入新清单（历史清单与停用记录仍保留）");
        }
        if (dependencyCount > 0) {
            notes.add("已按套装依赖带入 " + dependencyCount + " 项：由主物品的依赖配置递归展开（同名同分类不重复），"
                    + "可单独取消或移除；取消主物品不会强制删除依赖项");
        }
        if (!riskItems.isEmpty()) {
            notes.add("检测到 " + riskItems.size() + " 条高风险遗漏（仅提示，未自动加入清单）：可在预览上方查看原因并一键补充");
        }
        if (live) {
            notes.add("已结合目的地天气调整衣物与雨具" + (weatherDrivenCount > 0 ? "，其中 " + weatherDrivenCount + " 件由天气触发" : ""));
        } else {
            notes.add("未获取到天气，按 " + String.join("、", seasons) + " 季与活动「" + String.join("、", activities)
                    + "」匹配公共物品库");
        }
        if (downweightedCount > 0) {
            notes.add("参考过往复盘，" + downweightedCount + " 件上次未使用的物品已降低推荐权重并默认不勾选，可手动勾选");
        }
        if (existsCount > 0) {
            notes.add(existsCount + " 件物品已在清单中，默认不重复勾选；手动勾选会合并数量");
        }
        preview.setRuleNotes(notes);
        return preview;
    }

    /**
     * 套装依赖递归展开：
     * - 只取 enabled=1 且 condition_tag 为空或命中当前旅行活动/交通的依赖
     * - 最大深度 MAX_DEPENDENCY_DEPTH，expanded 集合防环（同一 name+category 只展开一次）
     * - 去重键统一为 name.trim().toLowerCase() + "|" + category（UserItemService.dedupeKey）
     * - 已存在（预览候选或清单已有）不重复加入，只补充 note；新项取依赖配置数量与公共物品默认重量
     */
    private void expandDependencies(List<Candidate> candidates, Trip trip, List<String> activities) {
        if (candidates.isEmpty()) {
            return;
        }
        Map<String, Candidate> byKey = new HashMap<String, Candidate>();
        for (Candidate c : candidates) {
            byKey.put(nameKey(c.name, c.category), c);
        }
        ArrayDeque<Candidate> queue = new ArrayDeque<Candidate>();
        Set<String> queued = new HashSet<String>();
        for (Candidate c : candidates) {
            if (c.itemId == null) {
                continue;
            }
            String key = nameKey(c.name, c.category);
            if (queued.add(key)) {
                c.depth = 0;
                queue.add(c);
            }
        }
        Set<String> expanded = new HashSet<String>();
        while (!queue.isEmpty()) {
            Candidate parent = queue.poll();
            String parentKey = nameKey(parent.name, parent.category);
            if (!expanded.add(parentKey) || parent.depth >= MAX_DEPENDENCY_DEPTH || parent.itemId == null) {
                continue;
            }
            List<ItemDependencyVO> deps = dependencyService.enabledDependencies(parent.itemId);
            for (ItemDependencyVO dep : deps) {
                if (!DependencyService.conditionMatches(dep.getConditionTag(), trip, activities)) {
                    continue;
                }
                String depName = dep.getDependItemName() == null ? "" : dep.getDependItemName().trim();
                String depCategory = dep.getDependCategory() == null ? "" : dep.getDependCategory().trim();
                if (depName.isEmpty() || depCategory.isEmpty()) {
                    continue;
                }
                String refText = "「" + parent.name + "」";
                String key = nameKey(depName, depCategory);
                Candidate existing = byKey.get(key);
                if (existing != null) {
                    appendDependencyNote(existing, refText);
                    continue;
                }
                Candidate c = new Candidate();
                c.itemId = dep.getDependItemId();
                c.name = depName;
                c.category = depCategory;
                c.categorySort = dep.getDependCategorySort() == null ? 99 : dep.getDependCategorySort();
                int qty = dep.getQuantity() == null ? 1 : dep.getQuantity();
                c.quantity = Math.max(1, Math.min(99, qty));
                c.weight = WeightUtil.scale2(dep.getDependWeight());
                c.essential = Boolean.TRUE.equals(dep.getDependEssential());
                c.parentItemId = parent.itemId;
                c.parentName = parent.name;
                c.parentRef = parent;
                c.depth = parent.depth + 1;
                c.reason = "随「" + parent.name + "」的套装依赖带入，可按需取消或移除";
                c.source = "DEPENDENCY";
                c.note = refText + "套装带入";
                c.selected = true;
                candidates.add(c);
                byKey.put(key, c);
                if (c.depth < MAX_DEPENDENCY_DEPTH && queued.add(key)) {
                    queue.add(c);
                }
            }
        }
    }

    /** 依赖项已存在于预览或清单时，不重复加入，只补充来源说明 */
    private void appendDependencyNote(Candidate c, String refText) {
        if (c.note == null) {
            c.note = "";
        }
        if (c.note.contains(refText + "套装依赖")) {
            return;
        }
        String addition = refText + "套装依赖已带入，不重复加入";
        c.note = c.note.isEmpty() ? addition : c.note + "；" + addition;
    }

    private int quantityFor(String name, int days) {
        if ("上衣".equals(name) || "内衣".equals(name) || "袜子".equals(name)) {
            return days;
        }
        if ("下装".equals(name)) {
            return (days + 1) / 2;
        }
        return 1;
    }

    private String buildReason(Item item, boolean essential, List<String> seasons, List<String> activities,
                               int days, int quantity) {
        if (essential) {
            return "出行必需，出发前重点检查";
        }
        String name = item.getName();
        if ("上衣".equals(name)) {
            return days + " 天行程，每天 1 件";
        }
        if ("下装".equals(name)) {
            return days + " 天行程，每 2 天 1 条（向上取整）";
        }
        if ("内衣".equals(name)) {
            return days + " 天行程，每天 1 件";
        }
        if ("袜子".equals(name)) {
            return days + " 天行程，每天 1 双";
        }
        if ("睡衣".equals(name)) {
            return "每晚 1 套";
        }
        if ("薄外套".equals(name)) {
            return "旅途备用，应对空调车与早晚温差";
        }
        List<String> matchedActivities = TagUtil.intersect(item.getActivityTags(), activities);
        if (!matchedActivities.isEmpty()) {
            return "匹配活动：" + String.join("、", matchedActivities);
        }
        List<String> matchedSeasons = TagUtil.intersect(item.getSeasonTags(), seasons);
        if (!matchedSeasons.isEmpty()) {
            return "适合" + String.join("、", matchedSeasons) + "季出行";
        }
        return "行程通用";
    }

    private void applyWeatherRules(List<Candidate> candidates, Map<String, Item> libraryByName,
                                   Map<String, Integer> categoryOrder, WeatherVO weather, List<String> activities) {
        Integer tempMax = weather.getTempMax();
        Integer tempMin = weather.getTempMin();
        if (tempMax != null && tempMax <= 15 && !containsName(candidates, "保暖外套")) {
            addExtra(candidates, libraryByName, categoryOrder, "保暖外套", "衣物", 0.90,
                    "目的地气温偏低（最高 " + tempMax + "℃），加带保暖外套");
        }
        if (tempMin != null && tempMin <= 5 && !containsName(candidates, "保暖内衣")) {
            addExtra(candidates, libraryByName, categoryOrder, "保暖内衣", "衣物", 0.30,
                    "目的地最低 " + tempMin + "℃，加带保暖内衣");
        }
        if (Boolean.TRUE.equals(weather.getRainy()) && !containsRainGear(candidates)) {
            if (activities.contains("登山")) {
                addExtra(candidates, libraryByName, categoryOrder, "雨衣", "户外登山", 0.20,
                        "预报有雨，登山优先带雨衣");
            } else {
                addExtra(candidates, libraryByName, categoryOrder, "折叠雨伞", "随身杂物", 0.30,
                        "预报有雨，加带折叠雨伞");
            }
        }
        if (tempMax != null && tempMax >= 28) {
            if (!containsName(candidates, "遮阳帽")) {
                addExtra(candidates, libraryByName, categoryOrder, "遮阳帽", "鞋帽配饰", 0.10,
                        "目的地最高 " + tempMax + "℃，加带遮阳帽");
            }
            if (!containsName(candidates, "防晒霜")) {
                addExtra(candidates, libraryByName, categoryOrder, "防晒霜", "洗漱个护", 0.10,
                        "气温较高，加带防晒霜");
            }
        }
    }

    private void addExtra(List<Candidate> candidates, Map<String, Item> libraryByName,
                          Map<String, Integer> categoryOrder, String name, String fallbackCategory,
                          double fallbackWeight, String reason) {
        Item lib = libraryByName.get(name);
        String category = lib != null ? lib.getCategoryName() : fallbackCategory;
        // 天气追加项也要按 name+category 去重，避免与个人必带或公共规则重复出现
        if (containsKey(candidates, name, category)) {
            return;
        }
        Candidate c = new Candidate();
        c.name = name;
        c.note = "";
        if (lib != null) {
            c.itemId = lib.getId();
            c.category = lib.getCategoryName();
            c.categorySort = lib.getCategorySort() == null ? 99 : lib.getCategorySort();
            c.weight = WeightUtil.scale2(lib.getDefaultWeight());
            c.essential = Integer.valueOf(1).equals(lib.getEssential());
        } else {
            c.itemId = null;
            c.category = fallbackCategory;
            Integer sort = categoryOrder.get(fallbackCategory);
            c.categorySort = sort == null ? 98 : sort;
            c.weight = BigDecimal.valueOf(fallbackWeight).setScale(2, RoundingMode.HALF_UP);
            c.essential = false;
        }
        c.quantity = 1;
        c.reason = reason;
        c.weatherDriven = true;
        c.source = "RULE";
        candidates.add(c);
    }

    private boolean containsName(List<Candidate> candidates, String name) {
        for (Candidate c : candidates) {
            if (name.equals(c.name)) {
                return true;
            }
        }
        return false;
    }

    /** 按 name(去空格、忽略大小写)+category 判断候选里是否已有同一物品 */
    private boolean containsKey(List<Candidate> candidates, String name, String category) {
        String key = UserItemService.dedupeKey(name, category);
        for (Candidate c : candidates) {
            if (key.equals(UserItemService.dedupeKey(c.name, c.category))) {
                return true;
            }
        }
        return false;
    }

    private boolean containsRainGear(List<Candidate> candidates) {
        for (Candidate c : candidates) {
            if (c.name.contains("伞") || c.name.contains("雨衣")) {
                return true;
            }
        }
        return false;
    }

    private Map<String, HistoryStat> loadHistory(Long userId, List<String> currentActivities) {
        List<Map<String, Object>> rows = tripItemMapper.selectCompletedHistory(userId);
        Map<Long, List<String>> tripActivities = new HashMap<Long, List<String>>();
        for (Map<String, Object> row : rows) {
            Object tripIdObj = value(row, "tripId");
            if (tripIdObj == null) {
                continue;
            }
            Long tripId = ((Number) tripIdObj).longValue();
            if (!tripActivities.containsKey(tripId)) {
                List<String> acts = TagUtil.split(stringValue(value(row, "activities")));
                tripActivities.put(tripId, acts);
            }
        }
        Set<Long> matchedTrips = new HashSet<Long>();
        for (Map.Entry<Long, List<String>> entry : tripActivities.entrySet()) {
            for (String activity : currentActivities) {
                if (entry.getValue().contains(activity)) {
                    matchedTrips.add(entry.getKey());
                    break;
                }
            }
        }
        Map<String, HistoryStat> stats = new HashMap<String, HistoryStat>();
        for (Map<String, Object> row : rows) {
            Object tripIdObj = value(row, "tripId");
            if (tripIdObj == null) {
                continue;
            }
            Long tripId = ((Number) tripIdObj).longValue();
            if (!matchedTrips.contains(tripId)) {
                continue;
            }
            Object itemIdObj = value(row, "itemId");
            Long itemId = itemIdObj == null ? null : ((Number) itemIdObj).longValue();
            String name = stringValue(value(row, "name"));
            String category = stringValue(value(row, "category"));
            String key = historyKey(itemId, name, category);
            HistoryStat stat = stats.get(key);
            if (stat == null) {
                stat = new HistoryStat();
                stats.put(key, stat);
            }
            if (isUnused(value(row, "usedFlag"))) {
                stat.unused++;
            } else {
                stat.used++;
            }
        }
        return stats;
    }

    /** MySQL 驱动对别名大小写保留不一致，做一次忽略大小写查找 */
    private Object value(Map<String, Object> row, String key) {
        if (row == null) {
            return null;
        }
        if (row.containsKey(key)) {
            return row.get(key);
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private boolean isUnused(Object usedFlag) {
        if (usedFlag == null) {
            return false;
        }
        if (usedFlag instanceof Boolean) {
            return !((Boolean) usedFlag).booleanValue();
        }
        if (usedFlag instanceof Number) {
            return ((Number) usedFlag).intValue() == 0;
        }
        String text = String.valueOf(usedFlag);
        return "0".equals(text) || "false".equalsIgnoreCase(text);
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String historyKey(Long itemId, String name, String category) {
        if (itemId != null) {
            return "i:" + itemId;
        }
        return "n:" + nameKey(name, category);
    }

    private String nameKey(String name, String category) {
        return UserItemService.dedupeKey(name, category);
    }

    private static class HistoryStat {
        int used;
        int unused;
    }

    private static class Candidate {
        Long itemId;
        String name;
        String category;
        int categorySort;
        int quantity;
        BigDecimal weight;
        boolean essential;
        String reason;
        boolean selected;
        boolean downweighted;
        boolean exists;
        Integer existingQuantity;
        Double recommendScore;
        boolean weatherDriven;
        String source;
        String note;
        Long parentItemId;
        String parentName;
        Candidate parentRef;
        int depth;
        int historyTotal;
        int historyUnused;

        String buildDisplayReason() {
            StringBuilder sb = new StringBuilder(reason == null ? "" : reason);
            if (downweighted) {
                sb.append("；过去 ").append(historyTotal).append(" 次同类行程中 ").append(historyUnused)
                        .append(" 次未使用，已降低推荐权重");
            }
            if (exists) {
                sb.append("；清单中已有 ").append(existingQuantity).append(" 件，勾选可合并数量");
            }
            return sb.toString();
        }
    }
}
