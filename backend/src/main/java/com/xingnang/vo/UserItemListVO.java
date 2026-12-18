package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 我的必带物品列表 + 后端汇总。
 * total 为当前筛选返回的条数；totalCount / enabledCount / disabledCount / autoIncludeCount /
 * autoIncludeWeight 为该用户全部记录的统计（不受筛选影响），其中“已启用必带”指 启用中 且 默认带入 的记录。
 */
@Data
public class UserItemListVO {
    private List<UserItemVO> items = new ArrayList<UserItemVO>();
    private Integer total;
    private Integer totalCount;
    private Integer enabledCount;
    private Integer disabledCount;
    private Integer autoIncludeCount;
    private BigDecimal autoIncludeWeight;
}
