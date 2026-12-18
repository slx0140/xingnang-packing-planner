package com.xingnang.dto;

import lombok.Data;

import java.util.List;

/**
 * 预览勾选变化时重新检测遗漏：items 为当前仍勾选的预览项（name + category）。
 */
@Data
public class OmissionCheckRequest {

    private List<ItemRef> items;

    @Data
    public static class ItemRef {
        private String name;
        private String category;
    }
}
