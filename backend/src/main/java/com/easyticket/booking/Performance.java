package com.easyticket.booking;

import jakarta.persistence.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;

@Entity
@Table(name = "shows")
class Performance {

  @Id
  Long id;

  @ManyToOne
  @JoinColumn(name = "venue")
  Hall hall;

  String status;

  @OneToMany(mappedBy = "performance")
  List<Inventory> inventory;
}

@Entity
@Table(name = "venues")
class Hall {

  @Id
  Long id;

  String name;
}

@Entity
@Table(name = "show_seats")
class Inventory {

  @Id
  Long id;

  @ManyToOne
  @JoinColumn(name = "show_id")
  Performance performance;

  @Enumerated(EnumType.STRING)
  State status;

  enum State {
    AVAILABLE,
    LOCKED,
    BOOKED,
    DISABLED,
  }
}

interface Performances extends JpaRepository<Performance, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @org.springframework.data.jpa.repository.Query(
    "select p from Performance p where p.id = :id"
  )
  Optional<Performance> lock(long id);
}
