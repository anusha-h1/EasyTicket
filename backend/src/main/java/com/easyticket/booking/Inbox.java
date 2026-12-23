package com.easyticket.booking;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.event.TransactionalEventListener;

record Notice(Object recipient, String message) {}

@Component
@RequiredArgsConstructor
class Inbox {

  final JdbcTemplate jdbc;

  @TransactionalEventListener(fallbackExecution = true)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void deliver(Notice n) {
    try {
      jdbc.update(
        "insert into notifications(recipient,message) values(?,?)",
        n.recipient(),
        n.message()
      );
    } catch (org.springframework.dao.DataAccessException failure) {
      org.slf4j.LoggerFactory.getLogger(Inbox.class).warn(
        "Notification could not be stored for user {}",
        n.recipient()
      );
    }
  }
}
