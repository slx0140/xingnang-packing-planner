package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 物品套装依赖（查询接口返回，也用于生成预览时递归展开）。
 */
@Data
public class ItemDependencyVO {
    private Long id;
    private Long itemId;
    private String itemName;
    private Long dependItemId;
    private String dependItemName;
    private String dependCategory;
    private Integer dependCategorySort;
    private BigDecimal dependWeight;
    private Boolean dependEssential;
    private Integer quantity;
    /** 为空始终生效；否则匹配活动标签或交通方式 */
    private String conditionTag;
    private Boolean enabled;
}
