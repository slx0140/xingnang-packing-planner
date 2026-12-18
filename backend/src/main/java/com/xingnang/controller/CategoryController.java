package com.xingnang.controller;

import com.xingnang.common.Result;
import com.xingnang.service.ItemService;
import com.xingnang.vo.CategoryVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    @Autowired
    private ItemService itemService;

    @GetMapping
    public Result<List<CategoryVO>> list() {
        return Result.success(itemService.listCategories());
    }
}
