package com.easyticket.booking;

import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
@RequiredArgsConstructor
public class Store {

  private final JdbcTemplate jdbc;
  private final org.springframework.context.ApplicationEventPublisher publisher;

  public List<Map<String, Object>> rows(String sql, Object... args) {
    return jdbc.queryForList(sql, args);
  }

  public Map<String, Object> one(String sql, Object... args) {
    var r = rows(sql, args);
    if (r.isEmpty()) throw new ResponseStatusException(
      HttpStatus.NOT_FOUND,
      "Record not found"
    );
    return r.getFirst();
  }

  public int run(String sql, Object... args) {
    return jdbc.update(sql, args);
  }

  // Only called inside transactions, on the same connection.
  public long insert(String sql, Object... args) {
    run(sql, args);
    return jdbc.queryForObject("select last_insert_id()", Long.class);
  }

  public long count(String sql, Object... args) {
    return jdbc.queryForObject(sql, Long.class, args);
  }

  public void audit(Long actor, String action, String resource, long id) {
    run(
      "insert into audit_logs(actor,action,resource,resource_id,description) values(?,?,?,?,?)",
      actor,
      action,
      resource,
      id,
      action + " " + resource + " #" + id
    );
  }

  public void note(Object id, String message) {
    publisher.publishEvent(new Notice(id, message));
  }

  static void require(boolean ok, String message) {
    if (!ok) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }

  static void allow(boolean ok) {
    if (!ok) throw new ResponseStatusException(
      HttpStatus.FORBIDDEN,
      "Access denied"
    );
  }

  static void check(boolean ok, String message) {
    if (!ok) throw new ResponseStatusException(HttpStatus.CONFLICT, message);
  }

  static long num(Map<String, ?> row, String key) {
    return ((Number) row.get(key)).longValue();
  }

  static BigDecimal money(Map<String, ?> row, String key) {
    return (BigDecimal) row.get(key);
  }
}
