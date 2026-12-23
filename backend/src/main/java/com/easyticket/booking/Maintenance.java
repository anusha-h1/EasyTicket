package com.easyticket.booking;

import static com.easyticket.booking.Security.*;
import static com.easyticket.booking.Store.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Service
@RequiredArgsConstructor
class Maintenance {

  final Store db;
  final Sales sales;

  @org.springframework.scheduling.annotation.Scheduled(
    fixedDelay = 15000,
    initialDelay = 15000
  )
  public void sweep() {
    for (var r : db.rows(
      "select distinct show_id from bookings where status='PENDING' and expires<=utc_timestamp()"
    ))
      sales.expire(num(r, "show_id"));
    sales.reconcile();
  }
}
