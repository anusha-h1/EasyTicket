package com.easyticket.booking;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class PricingTest {

  @Test
  void discountCap() {
    assertEquals(
      new BigDecimal("75.00"),
      Sales.discount(
        BigDecimal.valueOf(1000),
        Map.of(
          "kind",
          "PERCENT",
          "amount",
          BigDecimal.TEN,
          "cap",
          BigDecimal.valueOf(75)
        )
      )
    );
  }

  @Test
  void duplicateSelectionRejectedBeforeLock() {
    var repo = mock(Performances.class);
    var sales = new Sales(mock(Store.class), repo, null);
    sales.limit = 8;
    assertThrows(
      org.springframework.web.server.ResponseStatusException.class,
      () -> sales.reserve(1, 1, List.of(2L, 2L))
    );
    verifyNoInteractions(repo);
  }
}
