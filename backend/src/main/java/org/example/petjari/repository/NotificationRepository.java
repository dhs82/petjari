package org.example.petjari.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** 알림 저장소. petjari DataSource(batchNamedParameterJdbcTemplate). */
@Repository
public class NotificationRepository {

  private final NamedParameterJdbcTemplate jdbcTemplate;

  public NotificationRepository(NamedParameterJdbcTemplate batchNamedParameterJdbcTemplate) {
    this.jdbcTemplate = batchNamedParameterJdbcTemplate;
  }

  /** 알림 1건 저장 후 새 id 반환. */
  public long insert(long userId, String type, String title, String body, String link) {
    KeyHolder keyHolder = new GeneratedKeyHolder();
    jdbcTemplate.update(
        "INSERT INTO notifications (user_id, type, title, body, link)"
            + " VALUES (:uid, :type, :title, :body, :link)",
        new MapSqlParameterSource()
            .addValue("uid", userId)
            .addValue("type", type)
            .addValue("title", title)
            .addValue("body", body)
            .addValue("link", link),
        keyHolder,
        new String[] {"id"});
    return keyHolder.getKey().longValue();
  }

  /** 단일 알림(실시간 push 페이로드용). */
  public Optional<Map<String, Object>> findById(long id) {
    return jdbcTemplate
        .queryForList(
            "SELECT id, user_id, type, title, body, link, read_at, created_at"
                + " FROM notifications WHERE id = :id",
            new MapSqlParameterSource("id", id))
        .stream()
        .findFirst();
  }

  /** 내 최근 알림(최신순, limit건). */
  public List<Map<String, Object>> recent(long userId, int limit) {
    return jdbcTemplate.queryForList(
        "SELECT id, type, title, body, link, read_at, created_at"
            + " FROM notifications WHERE user_id = :uid ORDER BY id DESC LIMIT :limit",
        new MapSqlParameterSource().addValue("uid", userId).addValue("limit", limit));
  }

  /** 내 안읽음 개수. */
  public long unreadCount(long userId) {
    Long count =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notifications WHERE user_id = :uid AND read_at IS NULL",
            new MapSqlParameterSource("uid", userId),
            Long.class);
    return count == null ? 0 : count;
  }

  /** 내 알림 1건 읽음 처리. 영향 행 수 반환(0이면 내 알림 아님/없음). */
  public int markRead(long userId, long id) {
    return jdbcTemplate.update(
        "UPDATE notifications SET read_at = CURRENT_TIMESTAMP(6)"
            + " WHERE id = :id AND user_id = :uid AND read_at IS NULL",
        new MapSqlParameterSource().addValue("id", id).addValue("uid", userId));
  }

  /** 내 안읽음 알림 전체 읽음 처리. */
  public int markAllRead(long userId) {
    return jdbcTemplate.update(
        "UPDATE notifications SET read_at = CURRENT_TIMESTAMP(6)"
            + " WHERE user_id = :uid AND read_at IS NULL",
        new MapSqlParameterSource("uid", userId));
  }
}
