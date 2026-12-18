package com.xingnang.mapper;

import com.xingnang.vo.OmissionRuleVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface OmissionRuleMapper {

    List<OmissionRuleVO> selectRules(@Param("onlyEnabled") boolean onlyEnabled);

    OmissionRuleVO findById(@Param("id") Long id);
}
