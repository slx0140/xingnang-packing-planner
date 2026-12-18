package com.xingnang.controller;

import com.xingnang.common.PageResult;
import com.xingnang.common.Result;
import com.xingnang.dto.ItemSaveRequest;
import com.xingnang.service.DependencyService;
import com.xingnang.service.ItemService;
import com.xingnang.vo.ItemDependencyVO;
import com.xingnang.vo.ItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/items")
public class ItemController {

    @Autowired
    private ItemService itemService;

    @Autowired
    private DependencyService dependencyService;

    @GetMapping
    public Result<PageResult<ItemVO>> list(@RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) Long categoryId,
                                           @RequestParam(required = false) Boolean essential,
                                           @RequestParam(required = false) String season,
                                           @RequestParam(required = false) String activity,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(itemService.list(keyword, categoryId, essential, season, activity, page, pageSize));
    }

    @GetMapping("/{id}/dependencies")
    public Result<List<ItemDependencyVO>> dependencies(@PathVariable Long id) {
        return Result.success(dependencyService.listByItem(id));
    }

    @PostMapping
    public Result<ItemVO> create(@Valid @RequestBody ItemSaveRequest request) {
        return Result.success(itemService.create(request));
    }

    @PutMapping("/{id}")
    public Result<ItemVO> update(@PathVariable Long id, @Valid @RequestBody ItemSaveRequest request) {
        return Result.success(itemService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        itemService.delete(id);
        return Result.success();
    }
}
