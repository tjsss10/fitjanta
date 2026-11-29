package com.fitjanta.repository;

import com.fitjanta.model.WorkoutSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkoutSessionRepository extends JpaRepository<WorkoutSession, Long> {

    Optional<WorkoutSession> findFirstByUserIdAndFinishedFalseOrderByIdDesc(Long userId);
}
