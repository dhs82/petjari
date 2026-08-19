package org.example.petjari.repository;

import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.mapper.NoticeMapper;
import org.example.petjari.model.Notice;
import org.springframework.stereotype.Repository;

/** 게시판(notices) 영속화 저장소. petjari DB의 notices 테이블을 MyBatis로 조회/저장한다. */
@Repository
@RequiredArgsConstructor
public class NoticeRepository {

  private final NoticeMapper mapper;

  public List<Notice> search(String keyword) {
    return mapper.search(keyword == null ? "" : keyword.trim());
  }

  public Optional<Notice> findById(long id) {
    return Optional.ofNullable(mapper.findById(id));
  }

  public Notice create(String title, String content, String category) {
    Notice notice = new Notice();
    notice.setTitle(title);
    notice.setContent(content);
    notice.setCategory(category);
    mapper.insert(notice);
    return mapper.findById(notice.getId());
  }

  public Optional<Notice> incrementViews(long id) {
    mapper.incrementViews(id);
    return Optional.ofNullable(mapper.findById(id));
  }

  public void update(long id, String title, String content, String category) {
    mapper.update(id, title, content, category);
  }

  public void delete(long id) {
    mapper.softDelete(id);
  }
}
