package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class TemplateVO {
    private Long id;
    private Long userId;
    private String ownerName;
    private String name;
    private Boolean isPublic;
    private LocalDateTime createdAt;
    private Boolean canEdit;
    private Boolean mine;
    private Integer itemCount;
    private BigDecimal totalWeight;
    private List<String> previewNames;
    private List<TemplateItemVO> items;

    @Data
    public static class TemplateItemVO {
        private Long id;
        private Long itemId;
        private String name;
        private String category;
        private Integer quantity;
        private BigDecimal weight;
    }
}
