package com.xingnang.controller;

import com.xingnang.common.Result;
import com.xingnang.common.UserContext;
import com.xingnang.dto.ChangePasswordRequest;
import com.xingnang.dto.UpdateProfileRequest;
import com.xingnang.service.AuthService;
import com.xingnang.vo.UserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 个人中心：所有接口的用户身份只从 JWT（UserContext）读取，路径与请求体中都不接受 userId。
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    @Autowired
    private AuthService authService;

    @GetMapping
    public Result<UserVO> me() {
        return Result.success(authService.currentUser(UserContext.get()));
    }

    @PutMapping
    public Result<UserVO> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return Result.success(authService.updateProfile(UserContext.userId(), request));
    }

    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(UserContext.userId(), request);
        return Result.success();
    }
}
