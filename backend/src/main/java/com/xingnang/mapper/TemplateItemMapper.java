package com.xingnang.mapper;

import com.xingnang.entity.TemplateItem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TemplateItemMapper {

    List<TemplateItem> selectByTemplateId(@Param("templateId") Long templateId);

    int insert(TemplateItem item);

    int deleteByTemplateId(@Param("templateId") Long templateId);

    int countByItemId(@Param("itemId") Long itemId);
}
