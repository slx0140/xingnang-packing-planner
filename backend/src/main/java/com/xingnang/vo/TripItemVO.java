package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TripItemVO {
    private Long id;
    private Long tripId;
    private Long itemId;
    private String name;
    private String category;
    private Integer quantity;
    private BigDecimal weight;
    private Boolean packed;
    private String source;
    /** 套装依赖：父物品 item.id 与名称快照 */
    private Long parentItemId;
    private String parentName;
    private Boolean usedFlag;
    private String note;
    private LocalDateTime createdAt;
    private Boolean essential;

    public BigDecimal getSubtotal() {
        if (weight == null || quantity == null) {
            return BigDecimal.ZERO;
        }
        return weight.multiply(BigDecimal.valueOf(quantity.longValue()));
    }
}
