package com.xingnang.mapper;

import com.xingnang.entity.Trip;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TripMapper {

    List<Trip> selectByUser(@Param("userId") Long userId,
                            @Param("status") String status,
                            @Param("keyword") String keyword,
                            @Param("offset") Integer offset,
                            @Param("limit") Integer limit);

    long countByUser(@Param("userId") Long userId,
                     @Param("status") String status,
                     @Param("keyword") String keyword);

    Trip findById(@Param("id") Long id);

    int insert(Trip trip);

    int update(Trip trip);

    int deleteById(@Param("id") Long id);

    int updateStatus(@Param("id") Long id, @Param("status") String status);

    int updateWeather(@Param("id") Long id,
                      @Param("weatherText") String weatherText,
                      @Param("weatherTemp") String weatherTemp);
}
