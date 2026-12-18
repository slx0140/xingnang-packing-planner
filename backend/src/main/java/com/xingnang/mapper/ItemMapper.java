package com.xingnang.mapper;

import com.xingnang.entity.Item;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ItemMapper {

    List<Item> selectList(@Param("keyword") String keyword,
                          @Param("categoryId") Long categoryId,
                          @Param("essential") Boolean essential,
                          @Param("season") String season,
                          @Param("activity") String activity,
                          @Param("includePrivate") boolean includePrivate,
                          @Param("offset") int offset,
                          @Param("limit") int limit);

    long countList(@Param("keyword") String keyword,
                   @Param("categoryId") Long categoryId,
                   @Param("essential") Boolean essential,
                   @Param("season") String season,
                   @Param("activity") String activity,
                   @Param("includePrivate") boolean includePrivate);

    Item findById(@Param("id") Long id);

    Item findByName(@Param("name") String name);

    List<Item> selectAllPublic();

    int insert(Item item);

    int update(Item item);

    int deleteById(@Param("id") Long id);

    int countTripItemRefs(@Param("itemId") Long itemId);

    int countTemplateItemRefs(@Param("itemId") Long itemId);
}
