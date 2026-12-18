package com.xingnang.controller;

import com.xingnang.common.Result;
import com.xingnang.service.OmissionService;
import com.xingnang.vo.OmissionRuleVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 高风险遗漏规则查询：仅管理员可读（普通用户 403）；规则由预置 SQL 维护，不开放普通用户修改。
 */
@RestController
@RequestMapping("/api/omission-rules")
public class OmissionRuleController {

    @Autowired
    private OmissionService omissionService;

    @GetMapping
    public Result<List<OmissionRuleVO>> list() {
        return Result.success(omissionService.listRules());
    }
}
