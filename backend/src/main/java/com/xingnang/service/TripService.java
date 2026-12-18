package com.xingnang.service;

import com.xingnang.common.PageResult;
import com.xingnang.dto.PreviewBatchRequest;
import com.xingnang.dto.TripRequest;
import com.xingnang.entity.Trip;
import com.xingnang.entity.TripItem;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.TripItemMapper;
import com.xingnang.mapper.TripMapper;
import com.xingnang.util.TagUtil;
import com.xingnang.util.WeightUtil;
import com.xingnang.vo.BatchResultVO;
import com.xingnang.vo.DashboardVO;
import com.xingnang.vo.GeneratePreviewVO;
import com.xingnang.vo.ReviewVO;
import com.xingnang.vo.TemplateVO;
import com.xingnang.vo.TripCopyVO;
import com.xingnang.vo.TripItemVO;
import com.xingnang.vo.TripSummaryVO;
import com.xingnang.vo.TripVO;
import com.xingnang.vo.WeatherVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class TripService {

    private static final Set<String> VALID_STATUS = new HashSet<String>(
            Arrays.asList("PLANNING", "PACKING", "COMPLETED"));
    private static final Set<String> VALID_DESTINATION_TYPES = new HashSet<String>(
            Arrays.asList("", "海滨", "城市", "山地", "雪原"));

    @Autowired
    private TripMapper tripMapper;

    @Autowired
    private TripItemMapper tripItemMapper;

    @Autowired
    private TripGuard guard;

    @Autowired
    private TripItemService tripItemService;

    @Autowired
    private RuleEngineService ruleEngineService;

    @Autowired
    private TemplateService templateService;

    @Autowired
    private WeatherService weatherService;

    public PageResult<TripVO> list(Long userId, String status, String keyword, int page, int pageSize) {
        String st = trimToNull(status);
        if (st != null && !VALID_STATUS.contains(st)) {
            throw new BizException(400, "不支持的旅行状态");
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 20);
        String kw = trimToNull(keyword);
        int offset = (safePage - 1) * safeSize;
        List<Trip> rows = tripMapper.selectByUser(userId, st, kw, offset, safeSize);
        long total = tripMapper.countByUser(userId, st, kw);
        List<TripVO> list = new ArrayList<TripVO>();
        for (Trip trip : rows) {
            list.add(toVO(trip));
        }
        return new PageResult<TripVO>(list, total, safePage, safeSize);
    }

    public TripVO get(Long tripId, Long userId) {
        return toVO(guard.requireTrip(tripId, userId));
    }

    @Transactional
    public TripVO create(Long userId, TripRequest request) {
        validateRequest(request);
        Trip trip = new Trip();
        trip.setUserId(userId);
        applyRequest(trip, request);
        trip.setStatus("PLANNING");
        trip.setWeatherText(null);
        trip.setWeatherTemp(null);
        tripMapper.insert(trip);
        return toVO(tripMapper.findById(trip.getId()));
    }

    @Transactional
    public TripVO update(Long tripId, Long userId, TripRequest request) {
        Trip trip = guard.requireTrip(tripId, userId);
        validateRequest(request);
        String oldStatus = trip.getStatus();
        String newStatus = request.getStatus() == null ? oldStatus : request.getStatus().trim().toUpperCase();
        if (!VALID_STATUS.contains(newStatus)) {
            throw new BizException(400, "不支持的旅行状态");
        }
        boolean placeChanged = !Objects.equals(trip.getDestination(), request.getDestination().trim())
                || !Objects.equals(trip.getStartDate(), request.getStartDate())
                || !Objects.equals(trip.getEndDate(), request.getEndDate());
        applyRequest(trip, request);
        trip.setStatus(newStatus);
        if (placeChanged) {
            // 目的地或日期变化后，旧天气不再可信，清空等待下次生成时重新获取
            trip.setWeatherText(null);
            trip.setWeatherTemp(null);
        }
        tripMapper.update(trip);
        if (!"COMPLETED".equals(oldStatus) && "COMPLETED".equals(newStatus)) {
            // 进入复盘时默认全部“已使用”，由用户标出未使用物品
            tripItemMapper.resetUsedFlags(tripId);
        }
        return toVO(tripMapper.findById(tripId));
    }

    @Transactional
    public void delete(Long tripId, Long userId) {
        guard.requireTrip(tripId, userId);
        tripMapper.deleteById(tripId);
    }

    /**
     * 复制历史旅行为新旅行：保留目的地、活动标签、交通方式与预算，标题追加“（副本）”；
     * 日期置空由用户重填，清单项全部复制但 packed=0、used_flag=0，可继续编辑。
     */
    @Transactional
    public TripCopyVO copy(Long tripId, Long userId) {
        Trip source = guard.requireTrip(tripId, userId);
        Trip copy = new Trip();
        copy.setUserId(userId);
        copy.setTitle(copyTitle(source.getTitle()));
        copy.setDestination(source.getDestination());
        copy.setTransport(source.getTransport());
        copy.setActivities(source.getActivities());
        copy.setDestinationType(source.getDestinationType() == null ? "" : source.getDestinationType());
        copy.setBudgetWeight(source.getBudgetWeight());
        copy.setStatus("PLANNING");
        copy.setStartDate(null);
        copy.setEndDate(null);
        copy.setWeatherText(null);
        copy.setWeatherTemp(null);
        tripMapper.insert(copy);

        List<TripItemVO> sourceItems = tripItemMapper.selectVOByTrip(tripId, null, null, null, null);
        int copied = 0;
        for (TripItemVO old : sourceItems) {
            TripItem item = new TripItem();
            item.setTripId(copy.getId());
            item.setItemId(old.getItemId());
            item.setName(old.getName());
            item.setCategory(old.getCategory());
            item.setQuantity(old.getQuantity() == null || old.getQuantity() < 1 ? 1 : old.getQuantity());
            item.setWeight(old.getWeight());
            item.setPacked(0);
            String sourceType = old.getSource() == null || old.getSource().trim().isEmpty()
                    ? "MANUAL" : old.getSource().trim().toUpperCase();
            item.setSource(sourceType);
            if ("DEPENDENCY".equals(sourceType)) {
                item.setParentItemId(old.getParentItemId());
                item.setParentName(old.getParentName() == null ? "" : old.getParentName());
            } else {
                item.setParentItemId(null);
                item.setParentName("");
            }
            item.setUsedFlag(0);
            item.setNote(old.getNote() == null ? "" : old.getNote());
            tripItemMapper.insert(item);
            copied++;
        }

        TripCopyVO vo = new TripCopyVO();
        vo.setId(copy.getId());
        vo.setSourceTripId(source.getId());
        vo.setTitle(copy.getTitle());
        vo.setCopiedCount(copied);
        vo.setNeedsSchedule(true);
        return vo;
    }

    private String copyTitle(String sourceTitle) {
        String base = sourceTitle == null ? "旅行" : sourceTitle.trim();
        String suffix = "（副本）";
        if (base.isEmpty()) {
            base = "旅行";
        }
        int max = 60 - suffix.length();
        if (base.length() > max) {
            base = base.substring(0, max);
        }
        return base + suffix;
    }

    public TripSummaryVO summary(Long tripId, Long userId) {
        return tripItemService.getSummary(tripId, userId);
    }

    public GeneratePreviewVO generatePreview(Long tripId, Long userId) {
        Trip trip = guard.requireTrip(tripId, userId);
        if ("COMPLETED".equals(trip.getStatus())) {
            throw new BizException(400, "行程已结束，不能再生成清单；如需修改请先重新开启打包");
        }
        requireSchedule(trip);
        return ruleEngineService.generate(trip, userId);
    }

    private void requireSchedule(Trip trip) {
        if (trip.getStartDate() == null || trip.getEndDate() == null) {
            throw new BizException(400, "请先补充出发和返程日期，再生成清单或获取天气");
        }
    }

    public BatchResultVO batchSave(Long tripId, Long userId, PreviewBatchRequest request) {
        return tripItemService.batchAdd(tripId, userId, request.getItems());
    }

    public ReviewVO review(Long tripId, Long userId) {
        Trip trip = guard.requireTrip(tripId, userId);
        TripSummaryVO summary = tripItemService.buildSummary(trip);
        List<TripItemVO> items = tripItemMapper.selectVOByTrip(tripId, null, null, null, null);
        ReviewVO vo = new ReviewVO();
        vo.setTripId(trip.getId());
        vo.setTripTitle(trip.getTitle());
        vo.setDestination(trip.getDestination());
        vo.setStartDate(trip.getStartDate() == null ? null : trip.getStartDate().toString());
        vo.setEndDate(trip.getEndDate() == null ? null : trip.getEndDate().toString());
        vo.setTotalCount(summary.getTotalCount());
        vo.setUnusedCount(summary.getUnusedCount());
        vo.setUsedCount(Math.max(summary.getTotalCount() - summary.getUnusedCount(), 0));
        vo.setUnusedWeight(summary.getUnusedWeight());
        vo.setUsedWeight(WeightUtil.scale2(summary.getTotalWeight().subtract(summary.getUnusedWeight())));
        vo.setItems(items);
        return vo;
    }

    public WeatherVO weather(Long tripId, Long userId) {
        Trip trip = guard.requireTrip(tripId, userId);
        requireSchedule(trip);
        WeatherVO weather = weatherService.resolve(trip);
        boolean live = Boolean.TRUE.equals(weather.getLive());
        tripMapper.updateWeather(tripId, live ? weather.getText() : null,
                live ? weather.getTempMin() + "~" + weather.getTempMax() + "℃" : null);
        return weather;
    }

    public DashboardVO dashboard(Long userId) {
        List<Trip> trips = tripMapper.selectByUser(userId, null, null, null, null);
        List<TripVO> all = new ArrayList<TripVO>();
        int planning = 0;
        int packing = 0;
        int completed = 0;
        for (Trip trip : trips) {
            TripVO vo = toVO(trip);
            all.add(vo);
            if ("PLANNING".equals(trip.getStatus())) {
                planning++;
            } else if ("PACKING".equals(trip.getStatus())) {
                packing++;
            } else if ("COMPLETED".equals(trip.getStatus())) {
                completed++;
            }
        }
        TripVO active = null;
        List<TripVO> upcoming = new ArrayList<TripVO>();
        List<DashboardVO.AlertVO> alerts = new ArrayList<DashboardVO.AlertVO>();
        for (TripVO vo : all) {
            if (active == null && "PACKING".equals(vo.getStatus())) {
                active = vo;
            }
            if ("PLANNING".equals(vo.getStatus()) && upcoming.size() < 3) {
                upcoming.add(vo);
            }
            if (!"COMPLETED".equals(vo.getStatus()) && vo.getEssentialUnpackedCount() != null
                    && vo.getEssentialUnpackedCount() > 0 && alerts.size() < 4) {
                DashboardVO.AlertVO alert = new DashboardVO.AlertVO();
                alert.setTripId(vo.getId());
                alert.setTripTitle(vo.getTitle());
                alert.setEssentialUnpackedCount(vo.getEssentialUnpackedCount());
                alert.setNames(vo.getEssentialUnpackedNames());
                alerts.add(alert);
            }
        }
        if (active == null && !upcoming.isEmpty()) {
            active = upcoming.get(0);
        }
        List<TemplateVO> templates = templateService.list(userId, null);
        List<TemplateVO> recentTemplates = new ArrayList<TemplateVO>();
        for (int i = 0; i < templates.size() && i < 3; i++) {
            recentTemplates.add(templates.get(i));
        }
        DashboardVO dashboard = new DashboardVO();
        dashboard.setPlanningCount(planning);
        dashboard.setPackingCount(packing);
        dashboard.setCompletedCount(completed);
        dashboard.setActiveTrip(active);
        dashboard.setUpcomingTrips(upcoming);
        dashboard.setRecentTemplates(recentTemplates);
        dashboard.setAlerts(alerts);
        return dashboard;
    }

    public TripVO toVO(Trip trip) {
        TripSummaryVO summary = tripItemService.buildSummary(trip);
        TripVO vo = new TripVO();
        vo.setId(trip.getId());
        vo.setUserId(trip.getUserId());
        vo.setTitle(trip.getTitle());
        vo.setDestination(trip.getDestination());
        vo.setStartDate(trip.getStartDate());
        vo.setEndDate(trip.getEndDate());
        vo.setDays(daysOf(trip));
        vo.setTransport(trip.getTransport());
        vo.setActivities(TagUtil.split(trip.getActivities()));
        vo.setDestinationType(trip.getDestinationType() == null ? "" : trip.getDestinationType());
        vo.setBudgetWeight(WeightUtil.scale2(trip.getBudgetWeight()));
        vo.setStatus(trip.getStatus());
        vo.setWeatherText(trip.getWeatherText());
        vo.setWeatherTemp(trip.getWeatherTemp());
        vo.setCreatedAt(trip.getCreatedAt());
        vo.setDaysUntilStart(daysUntilStart(trip));
        vo.setItemCount(summary.getTotalCount());
        vo.setPackedCount(summary.getPackedCount());
        vo.setTotalWeight(summary.getTotalWeight());
        vo.setProgress(summary.getProgress());
        vo.setOverweight(summary.getOverweight());
        vo.setOverweightAmount(summary.getOverweightAmount());
        vo.setEssentialUnpackedCount(summary.getEssentialUnpackedCount());
        vo.setEssentialUnpackedNames(summary.getEssentialUnpackedNames());
        vo.setUnusedCount(summary.getUnusedCount());
        vo.setUnusedWeight(summary.getUnusedWeight());
        return vo;
    }

    private Integer daysOf(Trip trip) {
        if (trip.getStartDate() == null || trip.getEndDate() == null) {
            return null;
        }
        long days = ChronoUnit.DAYS.between(trip.getStartDate(), trip.getEndDate()) + 1;
        return (int) Math.max(days, 1);
    }

    /**
     * 出发倒计时（天）：无日期或已完成返回 null；行程进行中为负数，由前端结合结束日期展示“第几天”。
     */
    private Integer daysUntilStart(Trip trip) {
        if (trip.getStartDate() == null || "COMPLETED".equals(trip.getStatus())) {
            return null;
        }
        return (int) ChronoUnit.DAYS.between(LocalDate.now(), trip.getStartDate());
    }

    private void validateRequest(TripRequest request) {
        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new BizException(400, "请选择出发和返程日期");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BizException(400, "返程日期不能早于出发日期");
        }
        long days = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate()) + 1;
        if (days > 30) {
            throw new BizException(400, "单次旅行最长支持 30 天");
        }
        String transport = request.getTransport() == null ? "" : request.getTransport().trim();
        if (!TagUtil.TRANSPORTS.contains(transport)) {
            throw new BizException(400, "请选择正确的交通方式");
        }
        if (request.getActivities() == null || normalizeActivities(request.getActivities()).isEmpty()) {
            throw new BizException(400, "请至少选择一项行程活动");
        }
        String destinationType = request.getDestinationType() == null ? "" : request.getDestinationType().trim();
        if (!VALID_DESTINATION_TYPES.contains(destinationType)) {
            throw new BizException(400, "不支持的目的地类型");
        }
    }

    private void applyRequest(Trip trip, TripRequest request) {
        trip.setTitle(request.getTitle().trim());
        trip.setDestination(request.getDestination().trim());
        trip.setStartDate(request.getStartDate());
        trip.setEndDate(request.getEndDate());
        trip.setTransport(request.getTransport().trim());
        trip.setActivities(TagUtil.join(normalizeActivities(request.getActivities())));
        trip.setDestinationType(request.getDestinationType() == null ? "" : request.getDestinationType().trim());
        BigDecimal budget = request.getBudgetWeight() == null ? BigDecimal.valueOf(8)
                : request.getBudgetWeight().setScale(2, RoundingMode.HALF_UP);
        trip.setBudgetWeight(budget);
    }

    private List<String> normalizeActivities(List<String> rawActivities) {
        List<String> result = new ArrayList<String>();
        if (rawActivities == null) {
            return result;
        }
        for (String raw : rawActivities) {
            if (raw == null) {
                continue;
            }
            String tag = raw.trim();
            if (tag.length() == 0) {
                continue;
            }
            if (tag.contains(",") || tag.contains("，")) {
                throw new BizException(400, "活动标签不能包含逗号");
            }
            if (tag.length() > 16) {
                throw new BizException(400, "活动标签不能超过 16 个字");
            }
            if (!result.contains(tag)) {
                result.add(tag);
            }
        }
        if (result.size() > 6) {
            throw new BizException(400, "活动标签最多选择 6 项");
        }
        return result;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}
