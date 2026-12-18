package com.xingnang.controller;

import com.xingnang.common.Result;
import com.xingnang.common.UserContext;
import com.xingnang.dto.UserItemSaveRequest;
import com.xingnang.dto.UserItemToggleRequest;
import com.xingnang.service.UserItemService;
import com.xingnang.vo.UserItemListVO;
import com.xingnang.vo.UserItemVO;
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

/**
 * 我的必带物品：全部接口的 userId 只从 JWT（UserContext）读取，不接收请求体或路径中的 userId。
 */
@RestController
@RequestMapping("/api/me/items")
public class UserItemController {

    @Autowired
    private UserItemService userItemService;

    @GetMapping
    public Result<UserItemListVO> list(@RequestParam(required = false) String category,
                                       @RequestParam(required = false) Boolean enabled) {
        return Result.success(userItemService.list(UserContext.userId(), category, enabled));
    }

    @PostMapping
    public Result<UserItemVO> create(@Valid @RequestBody UserItemSaveRequest request) {
        return Result.success(userItemService.create(UserContext.userId(), request));
    }

    @PutMapping("/{id}")
    public Result<UserItemVO> update(@PathVariable Long id, @Valid @RequestBody UserItemSaveRequest request) {
        return Result.success(userItemService.update(id, UserContext.userId(), request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        userItemService.delete(id, UserContext.userId());
        return Result.success();
    }

    @PutMapping("/{id}/toggle")
    public Result<UserItemVO> toggle(@PathVariable Long id,
                                     @RequestBody(required = false) UserItemToggleRequest request) {
        Boolean enabled = request == null ? null : request.getEnabled();
        return Result.success(userItemService.toggle(id, UserContext.userId(), enabled));
    }
}
