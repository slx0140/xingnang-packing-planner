package com.xingnang.controller;

import com.xingnang.common.Result;
import com.xingnang.common.UserContext;
import com.xingnang.dto.TripItemUpdateRequest;
import com.xingnang.dto.UsedFlagRequest;
import com.xingnang.service.TripItemService;
import com.xingnang.vo.TripItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

@RestController
@RequestMapping("/api/trip-items")
public class TripItemController {

    @Autowired
    private TripItemService tripItemService;

    @PutMapping("/{id}")
    public Result<TripItemVO> update(@PathVariable Long id, @Valid @RequestBody TripItemUpdateRequest request) {
        return Result.success(tripItemService.update(id, UserContext.userId(), request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        tripItemService.delete(id, UserContext.userId());
        return Result.success();
    }

    @PutMapping("/{id}/used")
    public Result<TripItemVO> used(@PathVariable Long id, @Valid @RequestBody UsedFlagRequest request) {
        return Result.success(tripItemService.markUsed(id, UserContext.userId(), request.getUsed()));
    }
}
