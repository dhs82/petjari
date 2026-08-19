package org.example.petjari.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.example.petjari.model.Notice;

@Mapper
public interface NoticeMapper {

  List<Notice> search(@Param("keyword") String keyword);

  Notice findById(@Param("id") long id);

  int insert(Notice notice);

  int incrementViews(@Param("id") long id);

  int update(
      @Param("id") long id,
      @Param("title") String title,
      @Param("content") String content,
      @Param("category") String category);

  int softDelete(@Param("id") long id);
}
