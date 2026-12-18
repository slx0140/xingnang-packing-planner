package com.xingnang.vo;

import lombok.Data;

import java.util.List;

@Data
public class DashboardVO {
    private Integer planningCount;
    private Integer packingCount;
    private Integer completedCount;
    private TripVO activeTrip;
    private List<TripVO> upcomingTrips;
    private List<TemplateVO> recentTemplates;
    private List<AlertVO> alerts;

    @Data
    public static class AlertVO {
        private Long tripId;
        private String tripTitle;
        private Integer essentialUnpackedCount;
        private List<String> names;
    }
}
