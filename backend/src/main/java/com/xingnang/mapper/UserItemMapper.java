package com.xingnang.mapper;

import com.xingnang.entity.UserItem;
import com.xingnang.vo.UserItemListVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface UserItemMapper {

    List<UserItem> selectByUser(@Param("userId") Long userId,
                                @Param("category") String category,
                                @Param("enabled") Integer enabled);

    /** 生成清单预览时读取：启用中且设为默认带入的个人必带物品 */
    List<UserItem> selectAutoInclude(@Param("userId") Long userId);

    UserItem findById(@Param("id") Long id);

    UserItem findByUserAndNameCategory(@Param("userId") Long userId,
                                       @Param("name") String name,
                                       @Param("category") String category);

    UserItemListVO selectSummary(@Param("userId") Long userId);

    int insert(UserItem item);

    int update(UserItem item);

    int updateEnabled(@Param("id") Long id, @Param("enabled") Integer enabled);

    int deleteById(@Param("id") Long id);
}
