package com.xingnang.dto;

import lombok.Data;

/**
 * 启用 / 停用切换：enabled 省略时在 启用 ↔ 停用 之间翻转；传入时按指定状态保存。
 */
@Data
public class UserItemToggleRequest {
    private Boolean enabled;
}
