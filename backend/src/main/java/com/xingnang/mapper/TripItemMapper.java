package com.xingnang.mapper;

import com.xingnang.entity.TripItem;
import com.xingnang.vo.TripItemVO;
import com.xingnang.vo.TripSummaryVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface TripItemMapper {

    List<TripItemVO> selectVOByTrip(@Param("tripId") Long tripId,
                                    @Param("category") String category,
                                    @Param("packed") Boolean packed,
                                    @Param("essential") Boolean essential,
                                    @Param("keyword") String keyword);

    TripItemVO selectVOById(@Param("id") Long id);

    TripItem findById(@Param("id") Long id);

    TripItem findByTripAndItemId(@Param("tripId") Long tripId, @Param("itemId") Long itemId);

    TripItem findByTripAndNameAndCategory(@Param("tripId") Long tripId,
                                          @Param("name") String name,
                                          @Param("category") String category);

    int insert(TripItem item);

    int update(TripItem item);

    int updateUsedFlag(@Param("id") Long id, @Param("usedFlag") Integer usedFlag);

    int resetUsedFlags(@Param("tripId") Long tripId);

    int deleteById(@Param("id") Long id);

    TripSummaryVO selectSummary(@Param("tripId") Long tripId);

    List<com.xingnang.vo.CategoryWeightVO> selectCategoryWeights(@Param("tripId") Long tripId);

    List<String> selectEssentialUnpackedNames(@Param("tripId") Long tripId);

    List<Map<String, Object>> selectCompletedHistory(@Param("userId") Long userId);
}
