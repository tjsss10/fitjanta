package com.fitjanta.repository;

import com.fitjanta.model.CoachMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoachMessageRepository extends JpaRepository<CoachMessage, Long> {

    List<CoachMessage> findTop20ByUserIdOrderByIdDesc(Long userId);

    long countByUserIdAndCreatedAtAfter(Long userId, java.time.LocalDateTime after);

    @org.springframework.transaction.annotation.Transactional
    void deleteByUserId(Long userId);
}
