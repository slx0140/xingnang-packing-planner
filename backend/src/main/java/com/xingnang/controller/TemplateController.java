package com.xingnang.controller;

import com.xingnang.common.Result;
import com.xingnang.common.UserContext;
import com.xingnang.dto.TemplateUpdateRequest;
import com.xingnang.service.TemplateService;
import com.xingnang.vo.TemplateVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/templates")
public class TemplateController {

    @Autowired
    private TemplateService templateService;

    @GetMapping
    public Result<List<TemplateVO>> list(@RequestParam(required = false) String keyword) {
        return Result.success(templateService.list(UserContext.userId(), keyword));
    }

    @GetMapping("/{id}")
    public Result<TemplateVO> detail(@PathVariable Long id) {
        return Result.success(templateService.detail(id, UserContext.userId()));
    }

    @PutMapping("/{id}")
    public Result<TemplateVO> update(@PathVariable Long id, @Valid @RequestBody TemplateUpdateRequest request) {
        return Result.success(templateService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        templateService.delete(id);
        return Result.success();
    }
}
