package com.xingnang.controller;

import com.xingnang.common.Result;
import com.xingnang.dto.LoginRequest;
import com.xingnang.dto.RegisterRequest;
import com.xingnang.service.AuthService;
import com.xingnang.vo.LoginVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 认证入口：/api/auth/** 由 JWT 拦截器整体放行（登录与注册无需 Token）。
 * 当前用户与个人中心接口在 MeController（/api/me）。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/register")
    public Result<LoginVO> register(@Valid @RequestBody RegisterRequest request) {
        return Result.success(authService.register(request));
    }

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }
}
