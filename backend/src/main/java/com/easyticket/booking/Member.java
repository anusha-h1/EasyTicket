package com.easyticket.booking;

import jakarta.persistence.*;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
@Table(name = "users")
class Member {

  @Id
  Long id;

  String name, email, city, interests;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "role")
  AccessRole role;

  @OneToOne(mappedBy = "member", fetch = FetchType.LAZY)
  OrganizerProfile organizer;

  @ManyToMany
  @JoinTable(
    name = "wishlist",
    joinColumns = @JoinColumn(name = "customer"),
    inverseJoinColumns = @JoinColumn(name = "event_id")
  )
  Set<Listing> saved;
}

@Entity
@Table(name = "roles")
class AccessRole {

  @Id
  Long id;

  String name;
}

@Entity
@Table(name = "organizers")
class OrganizerProfile {

  @Id
  Long id;

  String company;

  @OneToOne
  @JoinColumn(name = "owner")
  Member member;
}

@Entity
@Table(name = "events")
class Listing {

  @Id
  Long id;

  String title;

  @ManyToOne
  @JoinColumn(name = "owner")
  Member owner;
}

interface Members extends JpaRepository<Member, Long> {
  @EntityGraph(attributePaths = { "role", "organizer" })
  Optional<Member> findById(Long id);
}
