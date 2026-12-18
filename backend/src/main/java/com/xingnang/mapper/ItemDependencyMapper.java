package com.xingnang.mapper;

import com.xingnang.vo.ItemDependencyVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ItemDependencyMapper {

    List<ItemDependencyVO> selectVOByItemId(@Param("itemId") Long itemId,
                                            @Param("onlyEnabled") boolean onlyEnabled);
}
