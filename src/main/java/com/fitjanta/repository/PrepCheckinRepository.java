package com.fitjanta.repository;

import com.fitjanta.model.PrepCheckin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PrepCheckinRepository extends JpaRepository<PrepCheckin, Long> {

    List<PrepCheckin> findByUserIdOrderByDayAsc(Long userId);

    Optional<PrepCheckin> findByUserIdAndDay(Long userId, java.time.LocalDate day);
}
