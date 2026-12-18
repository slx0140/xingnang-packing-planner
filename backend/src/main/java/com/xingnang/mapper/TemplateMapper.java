package com.xingnang.mapper;

import com.xingnang.entity.Template;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TemplateMapper {

    List<Template> selectAccessible(@Param("userId") Long userId, @Param("keyword") String keyword);

    Template findById(@Param("id") Long id);

    Template findByUserAndName(@Param("userId") Long userId, @Param("name") String name);

    int insert(Template template);

    int update(Template template);

    int deleteById(@Param("id") Long id);
}
