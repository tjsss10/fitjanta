package com.fitjanta.repository;

import com.fitjanta.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    // Active members only: deactivated accounts are hidden from rankings, the map and suggestions
    @org.springframework.data.jpa.repository.Query(
            "select u from User u where u.deactivated is null or u.deactivated = false order by u.xp desc")
    List<User> findAllByOrderByXpDesc();

    @org.springframework.data.jpa.repository.Query("select u.id from User u where u.deactivated = true")
    List<Long> deactivatedIds();
}
