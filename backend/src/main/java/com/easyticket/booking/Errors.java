package com.easyticket.booking;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.*;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class Errors {

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> error(Exception ex, HttpServletRequest request) {
    int status = 500;
    String message = "Unable to complete request";
    if (ex instanceof ResponseStatusException e) {
      status = e.getStatusCode().value();
      message = e.getReason();
    } else if (
      ex instanceof DataIntegrityViolationException ||
      ex instanceof ConcurrencyFailureException
    ) {
      status = 409;
      message = "Conflicting record or duplicate entry";
    } else if (ex instanceof org.springframework.web.ErrorResponse e) {
      status = e.getStatusCode().value();
      message = "Invalid request";
    } else if (
      ex instanceof IllegalArgumentException ||
      ex instanceof
        org.springframework.http.converter.HttpMessageNotReadableException
    ) {
      status = 400;
      message = "Check the supplied fields";
    }
    if (status == 500) org.slf4j.LoggerFactory.getLogger(Errors.class).error(
      "Request failed: {}",
      ex.getClass().getSimpleName()
    );
    return ResponseEntity.status(status).body(
      Map.of(
        "timestamp",
        Instant.now(),
        "status",
        status,
        "message",
        message,
        "path",
        request.getRequestURI()
      )
    );
  }
}
