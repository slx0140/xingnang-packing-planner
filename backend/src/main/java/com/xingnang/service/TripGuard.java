package com.xingnang.service;

import com.xingnang.entity.Trip;
import com.xingnang.entity.TripItem;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.TripItemMapper;
import com.xingnang.mapper.TripMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 旅行归属校验：所有按旅行/清单项操作的接口都必须经过这里，防止横向越权。
 */
@Component
public class TripGuard {

    @Autowired
    private TripMapper tripMapper;

    @Autowired
    private TripItemMapper tripItemMapper;

    public Trip requireTrip(Long tripId, Long userId) {
        Trip trip = tripMapper.findById(tripId);
        if (trip == null) {
            throw new BizException(404, "旅行不存在或已被删除");
        }
        if (!trip.getUserId().equals(userId)) {
            throw new BizException(403, "无权访问该旅行");
        }
        return trip;
    }

    /** 仅校验清单项归属，返回清单项实体 */
    public TripItem requireItem(Long itemId, Long userId) {
        TripItem item = tripItemMapper.findById(itemId);
        if (item == null) {
            throw new BizException(404, "清单项不存在或已被删除");
        }
        Trip trip = requireTrip(item.getTripId(), userId);
        item.setNote(item.getNote() == null ? "" : item.getNote());
        // 把 trip 暂存到不参与持久化的字段不可行，调用方需要时自行再取
        return item;
    }

    public void requireEditable(Trip trip) {
        if ("COMPLETED".equals(trip.getStatus())) {
            throw new BizException(400, "行程已结束，清单已锁定；如需修改请先重新开启打包");
        }
    }
}
