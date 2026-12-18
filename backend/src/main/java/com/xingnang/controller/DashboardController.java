package com.xingnang.controller;

import com.xingnang.common.Result;
import com.xingnang.common.UserContext;
import com.xingnang.service.TripService;
import com.xingnang.vo.DashboardVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    @Autowired
    private TripService tripService;

    @GetMapping
    public Result<DashboardVO> dashboard() {
        return Result.success(tripService.dashboard(UserContext.userId()));
    }
}
